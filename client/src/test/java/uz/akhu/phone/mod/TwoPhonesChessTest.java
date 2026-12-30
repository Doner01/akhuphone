package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uz.akhu.phone.TwoPhoneServer;
import uz.akhu.phone.mod.ui.Host;

/** Real App -> plugin protocol -> disk -> new plugin instance -> real Apps, with made-up players. */
class TwoPhonesChessTest {
   @TempDir Path folder;
   private TwoPhoneServer server;

   private final class Phone implements App.Game, AutoCloseable {
      final UUID id;
      final String name;
      final Path files;
      final App app;
      final boolean legacyServer;
      int chessRequests;
      volatile boolean home = true;
      Phone(long n, String name) throws Exception {
         this(n, name, false);
      }
      Phone(long n, String name, boolean legacyServer) throws Exception {
         id = new UUID(n, n); this.name = name; this.legacyServer = legacyServer;
         files = Files.createDirectories(folder.resolve(name));
         Film film = new Film(data -> {});
         app = new App(this, files, server.address(), film, new Glass(film));
         server.join(id, name, (kind, data) -> { if (home && kind.equals(TwoPhoneServer.APP)) app.json(data); });
      }
      <T> T get(Supplier<T> value) throws Exception {
         CompletableFuture<T> result = new CompletableFuture<>();
         app.run(() -> { try { result.complete(value.get()); } catch (Throwable e) { result.completeExceptionally(e); } });
         return result.get(2, TimeUnit.SECONDS);
      }
      void act(Consumer<App> action) throws Exception { get(() -> { action.accept(app); return true; }); }
      JsonObject board(Phone other) throws Exception {
         String json = get(() -> app.chess(other.id.toString()));
         return json.isEmpty() ? new JsonObject() : JsonParser.parseString(json).getAsJsonObject();
      }
      void action(Phone other, String what, String from, String to) throws Exception {
         act(a -> a.chess(other.id.toString(), what, from, to, ""));
      }
      public boolean home() { return home; }
      public String name() { return name; }
      public void send(byte[] data) {
         JsonObject request = JsonParser.parseString(new String(data, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
         String action = request.get("do").getAsString();
         if (action.equals("chess")) chessRequests++;
         if (legacyServer && action.equals("hello")) {
            JsonObject answer = new JsonObject();
            answer.add("n", request.get("n")); answer.addProperty("me", id.toString());
            answer.addProperty("name", name); answer.addProperty("quiet", false);
            answer.addProperty("version", 6); answer.addProperty("seen", true);
            app.json(answer.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
         } else server.send(id, TwoPhoneServer.APP, data);
      }
      public void sendPhoto(byte[] data) {}
      public void cam(Host.Cam cam) {}
      public void photo(Consumer<BufferedImage> to) {}
      public void head(String id, BiConsumer<BufferedImage, Boolean> to) { to.accept(null, false); }
      public void mute(boolean on) {}
      public void voice(boolean on, float loud, String mic, String output) {}
      public void noise(App.Noise noise) {}
      public List<String> speakers() { return List.of(); }
      public List<String> microphones() { return List.of(); }
      public boolean hasWebcam() { return false; }
      public void sound(String name) {}
      public void open() {}
      public Path pictures() { return files; }
      public void record(boolean on) {}
      public void hear(byte[] data) {}
      public void close() { app.quit(); }
   }
   interface Check { boolean yes() throws Exception; }
   private void until(String message, Check check) throws Exception {
      long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
      do {
         server.step();
         if (check.yes()) return;
         Thread.sleep(10);
      } while (System.nanoTime() < end);
      fail(message + " " + server.errors());
   }
   private boolean state(Phone phone, Phone other, String expected) throws Exception {
      JsonObject board = phone.board(other);
      return board.has("state") && board.get("state").getAsString().equals(expected);
   }

   @Test void oldPluginNegotiationDisablesChessWithoutSendingUnknownCommands() throws Exception {
      server = new TwoPhoneServer(Files.createDirectories(folder.resolve("server")));
      try (Phone legacy = new Phone(1, "Ann", true)) {
         until("old hello accepted", () -> legacy.get(() -> legacy.app.noExtras() == null));
         assertEquals("", legacy.get(() -> legacy.app.chess(new UUID(2, 2).toString())));
         legacy.act(a -> a.chess(new UUID(2, 2).toString(), "invite", "", "", ""));
         assertEquals(0, legacy.chessRequests);
         server.legacy(legacy.id); // New plugin also understands an older mod's hello.
         server.step();
         assertTrue(server.errors().isEmpty(), server.errors()::toString);
      } finally { server.close(); }
   }

   @Test void inviteAcceptMoveDisconnectRestartAndResignThroughBothActualPhones() throws Exception {
      Path data = Files.createDirectories(folder.resolve("server"));
      server = new TwoPhoneServer(data);
      Phone ann = null, bob = null;
      try {
         ann = new Phone(1, "Ann"); bob = new Phone(2, "Bob");
         final Phone firstAnn = ann, firstBob = bob;
         until("handshake", () -> server.hellos(firstAnn.id) > 0 && server.hellos(firstBob.id) > 0);
         ann.act(a -> a.friend(firstBob.id.toString(), "ask"));
         until("friend request", () -> firstBob.get(() -> firstBob.app.friends().requests().size() == 1));
         bob.act(a -> a.friend(firstAnn.id.toString(), "yes"));
         until("friends", () -> firstAnn.get(() -> firstAnn.app.friends().friends().size() == 1));
         until("empty board", () -> state(firstAnn, firstBob, "none"));
         ann.action(bob, "invite", "", "");
         until("invitation on other phone", () -> state(firstBob, firstAnn, "invited"));
         bob.action(ann, "accept", "", "");
         until("accepted", () -> state(firstAnn, firstBob, "playing"));
         ann.action(bob, "move", "e2", "e4");
         until("server applied white move", () -> firstBob.board(firstAnn).get("board").getAsString().charAt(28) == 'P');
         ann.close(); bob.close(); ann = bob = null;
         server.close();
         server = new TwoPhoneServer(data);
         ann = new Phone(1, "Ann"); bob = new Phone(2, "Bob");
         final Phone restartedAnn = ann, restartedBob = bob;
         until("saved board after plugin restart", () -> state(restartedAnn, restartedBob, "playing"));
         until("black can load saved game", () -> state(restartedBob, restartedAnn, "playing"));
         assertEquals('P', ann.board(bob).get("board").getAsString().charAt(28));
         bob.action(ann, "move", "e7", "e5");
         until("server applied black move", () -> restartedAnn.board(restartedBob).get("board").getAsString().charAt(36) == 'p');
         ann.action(bob, "resign", "", "");
         until("resignation received", () -> state(restartedBob, restartedAnn, "black-wins-resign"));
         assertTrue(server.errors().isEmpty(), server.errors()::toString);
      } finally {
         if (ann != null) ann.close(); if (bob != null) bob.close(); server.close();
      }
   }
}
