package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import uz.akhu.phone.TwoPhoneServer;
import uz.akhu.phone.mod.ui.Host;

/** Two actual mod Apps connected to the actual plugin protocol and persistence. No Paper server or EULA. */
abstract class TwoPhones {
   @TempDir Path folder;
   TwoPhoneServer server;
   Phone ann, bob;

   final class Phone implements App.Game, AutoCloseable {
      final UUID id;
      final String name;
      final Path files;
      final Film film;
      final App app;
      final List<byte[]> heard = new CopyOnWriteArrayList<>();
      final List<App.Noise> noises = new CopyOnWriteArrayList<>();
      final List<String> sounds = new CopyOnWriteArrayList<>();
      volatile Host.MapView world = Host.MapView.EMPTY;
      volatile boolean home = true;
      volatile boolean mic;
      Phone(long n, String name) throws Exception {
         this.id = new UUID(n, n); this.name = name;
         files = Files.createDirectories(folder.resolve(name));
         film = new Film(data -> server.send(id, TwoPhoneServer.VIDEO, data));
         app = new App(this, files, server.address(), film, new Glass(film));
         server.join(id, name, (kind, data) -> {
            if (!home) return; // AkhuPhoneMod.receive ignores plugin packets on other servers.
            switch (kind) {
               case TwoPhoneServer.APP -> app.json(data);
               case TwoPhoneServer.PHOTO -> app.photoPart(data);
               case TwoPhoneServer.VIDEO -> film.packet(data);
               case TwoPhoneServer.VOICE -> heard.add(data);
               case TwoPhoneServer.TOKEN -> {
                  try {
                     var pair = Secret.pair();
                     app.use(new Secret(Secret.agree(pair, data)));
                     server.send(id, kind, pair.getPublic().getEncoded());
                  } catch (Exception e) { throw new AssertionError(e); }
               }
               case "akhuphone:state" -> mic = data[0] == 2;
            }
         });
      }
      <T> T get(Supplier<T> value) throws Exception {
         CompletableFuture<T> result = new CompletableFuture<>();
         app.run(() -> {
            try { result.complete(value.get()); } catch (Throwable e) { result.completeExceptionally(e); }
         });
         return result.get(2, TimeUnit.SECONDS);
      }
      void act(Consumer<App> action) throws Exception { get(() -> { action.accept(app); return true; }); }
      public boolean home() { return home; }
      public String name() { return name; }
      public void send(byte[] data) { server.send(id, TwoPhoneServer.APP, data); }
      public void sendPhoto(byte[] data) { server.send(id, TwoPhoneServer.PHOTO, data); }
      public void cam(Host.Cam cam) {}
      public void photo(Consumer<BufferedImage> to) { to.accept(image(80, 120)); }
      public void head(String id, BiConsumer<BufferedImage, Boolean> to) { to.accept(null, false); }
      public void mute(boolean on) {}
      public void voice(boolean on, float volume, String mic, String speaker) {}
      public void noise(App.Noise noise) { noises.add(noise); }
      public List<String> speakers() { return List.of(); }
      public List<String> microphones() { return List.of(); }
      public boolean hasWebcam() { return false; }
      public void sound(String name) { sounds.add(name); }
      public Host.MapView map() { return world; }
      public String diagnostics() { return "{\"mod\":\"2.1.0\",\"minecraft\":\"26.3\",\"mods\":[\"fabricloader@0.20.1\",\"sodium@0.9\"]}"; }
      public void open() {}
      public Path pictures() { return files.resolve("screenshots"); }
      public void record(boolean on) {}
      public void hear(byte[] packet) { heard.add(packet); }
      public void close() { app.quit(); }
      String who() { return id.toString(); }
   }

   /** Whether the server still has the 2.0.0 plugin. */
   boolean old() { return false; }
   @BeforeEach void start() throws Exception {
      server = new TwoPhoneServer(Files.createDirectories(folder.resolve("server")));
      if (old()) server.old();
      ann = new Phone(1, "Ann"); bob = new Phone(2, "Bob");
      until("both actual Apps handshake", () -> server.hellos(ann.id) > 0 && server.hellos(bob.id) > 0);
      until("relay keys exchanged", () -> server.tokens(ann.id) > 0 && server.tokens(bob.id) > 0);
      assertTrue(server.errors().isEmpty(), server.errors().toString());
   }
   @AfterEach void stop() {
      if (ann != null) ann.close();
      if (bob != null) bob.close();
      if (server != null) server.close();
   }
   interface Check { boolean yes() throws Exception; }
   void until(String what, Check check) throws Exception {
      long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
      do {
         server.step();
         if (check.yes()) return;
         Thread.sleep(10);
      } while (System.nanoTime() < end);
      fail(what + "; server errors: " + server.errors());
   }
   void drain() throws Exception {
      for (int i = 0; i < 15; i++) { server.step(); ann.get(() -> true); bob.get(() -> true); Thread.sleep(10); }
   }
   static BufferedImage image(int w, int h) {
      BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      Random random = new Random(12);
      for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setRGB(x, y, random.nextInt());
      return image;
   }
   List<Host.Line> lines(Phone phone, String chat) throws Exception {
      return phone.get(() -> phone.app.lines(chat));
   }
   void openBoth() throws Exception {
      ann.act(a -> a.open(bob.who())); bob.act(a -> a.open(ann.who()));
      until("opened chats", () -> lines(ann, bob.who()) != null && lines(bob, ann.who()) != null);
   }
   void text(Phone from, Phone to, String text) throws Exception {
      from.act(a -> a.send(to.who(), text));
      until("text received: " + text, () -> {
         var all = lines(to, from.who()); return all != null && all.stream().anyMatch(l -> l.text().equals(text));
      });
   }
   void connectCall(boolean video) throws Exception {
      ann.act(a -> a.call(bob.who(), video));
      until("rings", () -> bob.get(() -> bob.app.call() != null && bob.app.call().state().equals("ringing")));
      bob.act(App::answer);
      until("answered at both ends", () -> ann.get(() -> ann.app.call() != null && ann.app.call().state().equals("on"))
         && bob.get(() -> bob.app.call() != null && bob.app.call().state().equals("on")));
   }
   String media(Phone phone, boolean video, int bytes) throws Exception {
      String id = UUID.randomUUID().toString().replace("-", "");
      byte[] data;
      if (bytes > 0) {
         List<Clip.Piece> pieces = new ArrayList<>();
         int size = 0;
         byte[] picture = Pictures.jpeg(image(320, 180), .65F);
         byte[] voice = new Codec.Out().encode(new short[Codec.FRAME]);
         while (size < bytes) {
            byte[] part = video ? picture : voice;
            pieces.add(new Clip.Piece(!video, 0, part)); size += part.length + 9;
         }
         data = Clip.pack(500, pieces);
      } else data = Pictures.jpeg(image(650, 900), .8F, 320000);
      Files.write(phone.files.resolve("photos").resolve(id + (bytes > 0 ? ".clip" : ".jpg")), data);
      return id;
   }
}
