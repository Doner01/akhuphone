package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.awt.image.BufferedImage;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uz.akhu.phone.mod.ui.Host;
import uz.akhu.phone.mod.ui.Phone;

/** The phone with a pretend server on the other side. */
class AppTest {
   private static final String BOB = new UUID(2L, 2L).toString();
   private final Game game = new Game();
   private App app;

   @BeforeEach
   void start(@TempDir Path folder) {
      this.start(folder, URI.create("http://127.0.0.1:9/"));
   }

   private void start(Path folder, URI relay) {
      Film film = new Film(data -> {});
      this.app = new App(this.game, folder, relay, film, new Glass(film));
   }

   @AfterEach
   void stop() {
      this.app.quit();
   }

   private static void until(String what, BooleanSupplier yes) throws Exception {
      for (int i = 0; i < 500; i++) {
         if (yes.getAsBoolean()) {
            return;
         }

         Thread.sleep(20L);
      }

      fail(what);
   }

   private void event(String json) {
      this.app.json(json.getBytes(StandardCharsets.UTF_8));
   }

   private void message(long time, String text) {
      this.event("{\"event\":\"message\",\"chat\":\"" + BOB + "\",\"name\":\"Bob\",\"line\":{\"time\":" + time + ",\"from\":\"Bob\",\"mine\":false,\"kind\":\"t\",\"text\":\"" + text + "\"}}");
   }

   private void openChat() throws Exception {
      this.event("{\"event\":\"none\"}");
      this.message(1L, "hello");
      this.app.show(true);
      this.app.input(p -> {
         p.paint(new BufferedImage(540, 960, 3));
         p.bannerPress(10, 10);
      });
      until("the chat opens", () -> this.game.count("open") > 0);
   }

   @Test
   void settingsAreKeptAtOnceAndWhenTheGameCloses(@TempDir Path folder) throws Exception {
      this.app.quit();
      this.start(folder, URI.create("http://127.0.0.1:9/"));
      Path file = folder.resolve("phone.properties");
      for (int i = 0; i < 100; i++) {
         this.app.set("micvolume", String.valueOf(i));
      }

      until("saved", () -> java.nio.file.Files.exists(file));
      assertTrue(java.nio.file.Files.readString(file).contains("micvolume=99"));
      this.app.set("micvolume", "150");
      this.app.quit();
      assertTrue(java.nio.file.Files.readString(file).contains("micvolume=150"));
   }

   @Test
   void messageReadOnTheScreenIsNotUnread() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      this.openChat();
      Thread.sleep(400L);
      int before = this.game.count("open") + this.game.count("seen");
      this.message(2L, "read me");
      until("the server hears that the message was read", () -> this.game.count("open") + this.game.count("seen") > before);
   }

   @Test
   void refusedMessageComesBackIntoTheField() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      this.openChat();
      this.game.refuse = true;
      this.app.input(p -> {
         p.type("important");
         p.key(Phone.Key.ENTER);
      });
      until("sent once", () -> this.game.count("send") == 1);
      Thread.sleep(300L);
      this.game.refuse = false;
      this.app.input(p -> p.key(Phone.Key.ENTER));
      until("the text is still there and can be sent again", () -> this.game.count("send") == 2);
      assertEquals("important", this.game.last("send").get("text").getAsString());
   }

   @Test
   void textStopsWhereTheServerWouldCutIt() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      this.openChat();
      this.app.input(p -> {
         p.type("x".repeat(300));
         p.key(Phone.Key.ENTER);
      });
      until("sent", () -> this.game.count("send") == 1);
      assertEquals(200, this.game.last("send").get("text").getAsString().length());
   }

   private void talk() throws Exception {
      this.event("{\"event\":\"call\",\"state\":\"on\",\"id\":\"" + BOB + "\",\"name\":\"Bob\",\"video\":false,\"camera\":false,\"muted\":false,\"seconds\":0}");
      until("sounds may travel", this.app::carries);
   }

   @Test
   void gameSoundsTravelDuringACallAndStopWithMute() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      assertFalse(this.app.carries());
      this.talk();
      this.app.noise(new App.Noise("minecraft:entity.zombie.ambient", 0.4F, 1.0F));
      this.app.noise(new App.Noise("minecraft:entity.zombie.ambient", 0.9F, 1.0F));
      this.app.noise(new App.Noise("minecraft:block.chest.open", 0.5F, 1.0F));
      until("sent", () -> this.game.count("noise") == 1);
      assertEquals(2, this.game.last("noise").getAsJsonArray("s").size());
      assertEquals(0.9F, this.game.last("noise").getAsJsonArray("s").get(0).getAsJsonArray().get(1).getAsFloat());
      this.event("{\"event\":\"noise\",\"s\":[[\"minecraft:entity.creeper.primed\",0.7,1.0]]}");
      until("heard", () -> this.game.noises.size() == 1);
      this.app.run(() -> this.app.mute(true));
      until("mute stops the sounds", () -> !this.app.carries());
   }

   @Test
   void voiceMessageGoesOutAndComesBackToBeHeard() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      this.app.run(() -> this.app.record(false));
      until("the microphone opens", () -> this.game.microphone);
      for (int i = 0; i < 40; i++) {
         this.app.recordVoice(new byte[]{1, 2, 3});
         Thread.sleep(20L);
      }

      this.app.run(() -> this.app.recordEnd(id -> this.app.sendPhoto(BOB, id)));
      until("sent", () -> this.game.count("photo") == 1);
      assertFalse(this.game.microphone);
      assertEquals("a", this.game.last("photo").get("kind").getAsString());
      assertEquals(1, this.game.parts.size());

      // Somebody else sent the same thing under another name.
      byte[] part = this.game.parts.getFirst().clone();
      java.util.Arrays.fill(part, 0, 16, (byte)0x11);
      String id = "11".repeat(16);
      this.app.run(() -> this.app.play(id));
      until("asked for", () -> this.game.count("get") == 1);
      this.app.photoPart(part);
      until("heard to the end", () -> this.game.heard == 40);
      assertTrue(this.app.clipLength(id) >= 700);
   }

   @Test
   void aCallEndsTheRecording() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      this.app.run(() -> this.app.record(false));
      until("the microphone opens", () -> this.game.microphone);
      this.event("{\"event\":\"call\",\"state\":\"ringing\",\"id\":\"" + BOB + "\",\"name\":\"Bob\",\"video\":false,\"camera\":false,\"muted\":false}");
      until("the microphone closes", () -> !this.game.microphone);
      assertEquals("", this.app.recording());
   }

   @Test
   void facesAreLoadedAgainOnTheServer() throws Exception {
      until("connected", () -> this.game.count("people") == 1);
      this.app.run(() -> this.app.head(BOB));
      until("asked", () -> this.game.heads == 1);
      this.app.visit();
      this.app.run(() -> this.app.head(BOB));
      until("asked again after joining", () -> this.game.heads == 2);
   }

   @Test
   void chatAwayFromTheServerLoadsAgainAfterReopening(@TempDir Path other) throws Exception {
      this.app.quit();
      this.game.home = false;
      byte[] token = new byte[32];
      HttpServer server = relay(token);

      try {
         this.start(other, URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/"));
         this.app.use(new Secret(token));
         this.openChatAway();
         until("the chat is loaded", () -> this.app.lines(BOB) != null);
         this.app.show(false);
         Thread.sleep(200L);
         this.app.show(true);
         until("the chat is loaded again and does not stay on Loading", () -> this.app.lines(BOB) != null);
      } finally {
         server.stop(0);
      }
   }

   private void openChatAway() {
      this.app.show(true);
      this.app.input(p -> {
         p.message(BOB, "Bob", "hello");
         p.bannerPress(10, 10);
      });
   }

   private static byte[] derive(byte[] token, String use) throws Exception {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(token, "HmacSHA256"));
      return mac.doFinal(use.getBytes(StandardCharsets.UTF_8));
   }

   private static HttpServer relay(byte[] token) throws Exception {
      HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
      server.createContext("/", exchange -> {
         try (exchange) {
            byte[] in = exchange.getRequestBody().readAllBytes();
            Cipher open = Cipher.getInstance("AES/GCM/NoPadding");
            open.init(2, new SecretKeySpec(derive(token, "to server"), "AES"), new GCMParameterSpec(128, in, 16, 12));
            open.updateAAD(in, 0, 16);
            ByteBuffer plain = ByteBuffer.wrap(open.doFinal(in, 28, in.length - 28));
            long number = plain.getLong();
            JsonObject ask = JsonParser.parseString(StandardCharsets.UTF_8.decode(plain).toString()).getAsJsonObject();
            String chat = ask.has("open") ? ",\"open\":" + ask.get("open") + ",\"lines\":[{\"time\":1,\"from\":\"Bob\",\"mine\":false,\"kind\":\"t\",\"text\":\"hello\"}]" : "";
            byte[] answer = ("{\"last\":0,\"quiet\":false,\"chats\":[]" + chat + "}").getBytes(StandardCharsets.UTF_8);
            byte[] iv = new byte[12];
            new java.security.SecureRandom().nextBytes(iv);
            Cipher lock = Cipher.getInstance("AES/GCM/NoPadding");
            lock.init(1, new SecretKeySpec(derive(token, "to phone"), "AES"), new GCMParameterSpec(128, iv));
            lock.updateAAD(in, 0, 16);
            byte[] locked = lock.doFinal(ByteBuffer.allocate(8 + answer.length).putLong(number).put(answer).array());
            exchange.sendResponseHeaders(200, 12 + locked.length);
            exchange.getResponseBody().write(ByteBuffer.allocate(12 + locked.length).put(iv).put(locked).array());
         } catch (Exception e) {
            throw new java.io.IOException(e);
         }
      });
      server.start();
      return server;
   }

   /** Answers like the plugin does. */
   private final class Game implements App.Game {
      private final List<JsonObject> asked = new CopyOnWriteArrayList<>();
      private volatile boolean home = true;
      private volatile boolean refuse;
      private volatile int heads;
      private volatile boolean microphone;
      private volatile int heard;
      private final List<byte[]> parts = new CopyOnWriteArrayList<>();
      private final List<App.Noise> noises = new CopyOnWriteArrayList<>();

      int count(String what) {
         return (int)this.asked.stream().filter(o -> o.get("do").getAsString().equals(what)).count();
      }

      JsonObject last(String what) {
         return this.asked.stream().filter(o -> o.get("do").getAsString().equals(what)).reduce((a, b) -> b).orElseThrow();
      }

      @Override
      public void send(byte[] json) {
         JsonObject o = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
         this.asked.add(o);
         JsonObject answer = new JsonObject();
         switch (o.get("do").getAsString()) {
            case "hello" -> {
               answer.addProperty("me", new UUID(1L, 1L).toString());
               answer.addProperty("name", "Ann");
               answer.addProperty("quiet", false);
               answer.addProperty("seen", true);
               answer.addProperty("version", 5);
            }
            case "open" -> answer.add("lines", JsonParser.parseString("[{\"time\":1,\"from\":\"Bob\",\"mine\":false,\"kind\":\"t\",\"text\":\"hello\"}]"));
            case "send" -> {
               if (this.refuse) {
                  answer.addProperty("error", "Slow down a little.");
               }
            }
            default -> {}
         }

         answer.add("n", o.get("n"));
         AppTest.this.app.json(answer.toString().getBytes(StandardCharsets.UTF_8));
      }

      @Override
      public boolean home() {
         return this.home;
      }

      @Override
      public String name() {
         return "Ann";
      }

      @Override
      public void head(String id, BiConsumer<BufferedImage, Boolean> to) {
         this.heads++;
      }

      @Override
      public List<String> microphones() {
         return List.of();
      }

      @Override
      public void sendPhoto(byte[] part) {
         this.parts.add(part);
      }

      @Override
      public void record(boolean on) {
         this.microphone = on;
      }

      @Override
      public void hear(byte[] packet) {
         this.heard++;
      }

      @Override
      public void cam(Host.Cam to) {}

      @Override
      public void photo(Consumer<BufferedImage> to) {}

      @Override
      public void mute(boolean on) {}

      @Override
      public void voice(boolean on, float loud, String microphone, String speaker) {}

      @Override
      public void noise(App.Noise noise) {
         this.noises.add(noise);
      }

      @Override
      public List<String> speakers() {
         return List.of();
      }

      @Override
      public boolean hasWebcam() {
         return false;
      }

      @Override
      public void sound(String name) {}

      @Override
      public void open() {}

      @Override
      public Path pictures() {
         return Path.of("screenshots");
      }
   }
}
