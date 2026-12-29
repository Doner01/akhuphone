package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class AppChannel implements PluginMessageListener {
   static final String APP = "akhuphone:app";
   static final String VIDEO = "akhuphone:video";
   static final String PHOTO = "akhuphone:photo";
   private static final int PICTURE = 28000;
   private static final int PARTS = 8;
   private static final int HEAD = 18;
   private static final int LINES = 60;
   private static final Gson GSON = new Gson();
   private final PhonePlugin plugin;
   private final Map<UUID, AppChannel.User> users = new HashMap<>();
   private Set<UUID> online = Set.of();

   AppChannel(PhonePlugin var1) {
      this.plugin = var1;

      for (String var3 : List.of("akhuphone:app", "akhuphone:video", "akhuphone:photo")) {
         var1.getServer().getMessenger().registerOutgoingPluginChannel(var1, var3);
         var1.getServer().getMessenger().registerIncomingPluginChannel(var1, var3, this);
      }
   }

   boolean has(UUID var1) {
      return this.users.containsKey(var1);
   }

   void quit(UUID var1) {
      this.users.remove(var1);
   }

   void tick() {
      HashSet<UUID> var1 = new HashSet<>();

      for (Player var3 : Bukkit.getOnlinePlayers()) {
         UUID var4 = var3.getUniqueId();
         if (this.plugin.visible(var4)) {
            var1.add(var4);
         }

         if (this.plugin.ready(var3) && var3.getListeningPluginChannels().contains("akhuphone:app")) {
            AppChannel.User var5 = this.users.computeIfAbsent(var4, var0 -> new AppChannel.User());
            JsonObject var6 = this.call(var4);
            if (var6 == null && var5.call != null) {
               JsonObject var10 = var5.call;
               var10.addProperty("state", "ended");
               var10.addProperty("why", var5.why);
               var10.addProperty("seconds", var5.seconds);
               var5.call = null;
               var5.why = "Call ended";
               var5.waiting = 0;
               this.event(var3, "call", var10);
            } else if (var6 != null && !var6.equals(var5.call)) {
               var5.call = var6;
               JsonObject var7 = var6.deepCopy();
               Calls.Call var8 = this.plugin.calls().of(var4);
               var7.addProperty("seconds", Math.max(0, var8.talked) / 20);
               this.event(var3, "call", var7);
            }
         }
      }

      if (!var1.equals(this.online)) {
         Set<UUID> var9 = this.online;
         this.online = var1;
         var1.stream().filter(var1x -> !var9.contains(var1x)).forEach(var1x -> this.online(var1x, true));
         var9.stream().filter(var1x -> !var1.contains(var1x)).forEach(var1x -> this.online(var1x, false));
      }
   }

   private void online(UUID var1, boolean var2) {
      JsonObject var3 = new JsonObject();
      var3.addProperty("id", var1.toString());
      var3.addProperty("name", this.plugin.store().name(var1));
      var3.addProperty("online", var2);
      this.users.keySet().stream().filter(var1x -> !var1x.equals(var1)).toList().forEach(var2x -> this.event(Bukkit.getPlayer(var2x), "online", var3));
   }

   private JsonObject call(UUID var1) {
      Calls.Call var2 = this.plugin.calls().of(var1);
      if (var2 == null) {
         return null;
      } else {
         Calls.Side var3 = var2.other(var1);
         JsonObject var4 = new JsonObject();
         var4.addProperty("state", var2.on() ? "on" : (var2.caller.id.equals(var1) ? "calling" : "ringing"));
         var4.addProperty("id", var3.id.toString());
         var4.addProperty("name", this.plugin.store().name(var3.id));
         var4.addProperty("video", var2.video);
         var4.addProperty("camera", var3.camera);
         var4.addProperty("muted", var3.muted);
         return var4;
      }
   }

   private void send(Player var1, JsonObject var2) {
      if (var1 != null) {
         var1.sendPluginMessage(this.plugin, "akhuphone:app", GSON.toJson(var2).getBytes(StandardCharsets.UTF_8));
      }
   }

   private void event(Player var1, String var2, JsonObject var3) {
      JsonObject var4 = var3.deepCopy();
      var4.addProperty("event", var2);
      this.send(var1, var4);
   }

   boolean note(Player var1, String var2) {
      return this.simple(var1, "note", var2);
   }

   boolean open(Player var1) {
      return this.simple(var1, "open", "");
   }

   private boolean simple(Player var1, String var2, String var3) {
      if (!this.has(var1.getUniqueId())) {
         return false;
      } else {
         JsonObject var4 = new JsonObject();
         var4.addProperty("text", var3);
         this.event(var1, var2, var4);
         return true;
      }
   }

   void why(UUID var1, String var2, int var3) {
      AppChannel.User var4 = this.users.get(var1);
      if (var4 != null) {
         var4.why = var2;
         var4.seconds = var3;
      }
   }

   boolean message(Player var1, UUID var2, Store.Message var3) {
      if (!this.has(var1.getUniqueId())) {
         return false;
      } else {
         JsonObject var4 = new JsonObject();
         var4.addProperty("chat", var2.toString());
         var4.addProperty("name", this.plugin.store().name(var2));
         var4.add("line", GSON.toJsonTree(this.line(var1.getUniqueId(), var3)));
         this.event(var1, "message", var4);
         return true;
      }
   }

   private Relay.Line line(UUID var1, Store.Message var2) {
      return new Relay.Line(var2.time(), this.plugin.store().name(var2.from()), var2.from().equals(var1), String.valueOf(var2.kind()), var2.text());
   }

   public void onPluginMessageReceived(String var1, Player var2, byte[] var3) {
      AppChannel.User var4 = this.users.get(var2.getUniqueId());
      if (var4 != null && this.plugin.ready(var2)) {
         switch (var1) {
            case "akhuphone:app":
               this.ask(var2, var4, var3);
               break;
            case "akhuphone:video":
               this.video(var2, var4, var3);
               break;
            case "akhuphone:photo":
               this.upload(var2, var4, var3);
         }
      }
   }

   private void ask(Player var1, AppChannel.User var2, byte[] var3) {
      JsonObject var4;
      try {
         var4 = JsonParser.parseString(new String(var3, StandardCharsets.UTF_8)).getAsJsonObject();
      } catch (IllegalStateException | StackOverflowError | JsonParseException var9) {
         return;
      }

      new JsonObject();

      JsonObject var5;
      try {
         var5 = var2.asks.take() ? this.serve(var1, var2, var4) : error("Slow down a little.");
      } catch (IllegalStateException | UnsupportedOperationException | NullPointerException | ClassCastException | IllegalArgumentException var8) {
         var5 = error("The phone did not understand that.");
      }

      if (var5 != null) {
         JsonElement var7 = var4.get("n");
         if (var7 instanceof JsonElement && var7.isJsonPrimitive()) {
            var5.add("n", var7);
            this.send(var1, var5);
         }
      }
   }

   private static JsonObject error(String var0) {
      JsonObject var1 = new JsonObject();
      var1.addProperty("error", var0);
      return var1;
   }

   private JsonObject serve(Player var1, AppChannel.User var2, JsonObject var3) {
      UUID var4 = var1.getUniqueId();
      Store var5 = this.plugin.store();
      JsonObject var6 = new JsonObject();
      String var7 = var3.get("do").getAsString();
      switch (var7) {
         case "hello":
            var2.call = null;
            var6.addProperty("me", var4.toString());
            var6.addProperty("name", var1.getName());
            var6.addProperty("quiet", var5.person(var4).quiet);
            var6.addProperty("seen", true);
            break;
         case "chats":
            var6.add("chats", GSON.toJsonTree(this.plugin.relay().chats(var4)));
            break;
         case "people":
            var6.add("people", GSON.toJsonTree(this.plugin.relay().people(var4)));
            break;
         case "open":
            UUID var18 = this.known(var4, var3, "chat");
            long var19 = var3.has("before") ? var3.get("before").getAsLong() : Long.MAX_VALUE;
            List<Store.Message> var12 = var5.chat(var4, var18).stream().filter(var2x -> var2x.time() < var19).toList();
            var5.seen(var4, var18);
            var6.addProperty("chat", var18.toString());
            var6.add(
               "lines", GSON.toJsonTree(var12.subList(Math.max(0, var12.size() - 60), var12.size()).stream().map(var2x -> this.line(var4, var2x)).toList())
            );

            while (GSON.toJson(var6).getBytes(StandardCharsets.UTF_8).length > 60000) {
               var6.getAsJsonArray("lines").remove(0);
            }
            break;
         case "seen":
            var5.seen(var4, this.known(var4, var3, "chat"));
            break;
         case "send":
            UUID var17 = this.known(var4, var3, "to");
            if (this.plugin.phone(var4).tooFast()) {
               return error("Slow down a little.");
            }

            String notSent = this.plugin.send(var4, var1.getName(), var17, 't', var3.get("text").getAsString());
            if (notSent != null) {
               return error(notSent);
            }
            break;
         case "photo":
            UUID var16 = this.known(var4, var3, "to");
            String var10 = var3.get("photo").getAsString();
            if (!var2.uploaded.contains(var10) && !this.sees(var4, var10)) {
               return error("This photo is gone.");
            }

            if (this.plugin.phone(var4).tooFast()) {
               return error("Slow down a little.");
            }

            String refused = this.plugin.send(var4, var1.getName(), var16, 'p', var10);
            if (refused != null) {
               return error(refused);
            }
            break;
         case "get":
            String var15 = var3.get("photo").getAsString();
            if (!Store.jpeg(var15) || !this.sees(var4, var15)) {
               return error("This photo is gone.");
            }

            var5.read(var15, var3x -> this.plugin.main(() -> this.download(var1, var15, var3x)));
            break;
         case "quiet":
            var5.person(var4).quiet = var3.get("on").getAsBoolean();
            var5.save(var4);
            break;
         case "call":
            this.plugin.calls().start(var1, this.known(var4, var3, "to"), var3.get("video").getAsBoolean());
            break;
         case "answer":
            this.plugin.calls().answer(var1);
            break;
         case "hangup":
            Calls.Call var14 = this.plugin.calls().of(var4);
            this.plugin.calls().end(var4, var14 != null && !var14.on() ? (var14.caller.id.equals(var4) ? "Cancelled" : "Declined") : "Call ended");
            break;
         case "mute":
            Calls.Call var13 = this.plugin.calls().of(var4);
            if (var13 != null && var13.mine(var4).muted != var3.get("on").getAsBoolean()) {
               this.plugin.calls().mute(var13, var13.mine(var4));
            }
            break;
         case "camera":
            Calls.Call var9 = this.plugin.calls().of(var4);
            if (var9 != null) {
               var9.mine(var4).camera = var3.get("on").getAsBoolean();
            }
            break;
         default:
            return error("This needs a newer server.");
      }

      return var6;
   }

   private UUID known(UUID var1, JsonObject var2, String var3) {
      UUID var4 = UUID.fromString(var2.get(var3).getAsString());
      if (!var4.equals(var1) && (var4.equals(Store.ALL) || this.plugin.store().knows(var4))) {
         return var4;
      } else {
         throw new IllegalArgumentException();
      }
   }

   private boolean sees(UUID var1, String var2) {
      return this.plugin
         .store()
         .partners(var1)
         .stream()
         .anyMatch(var3 -> this.plugin.store().chat(var1, var3).stream().anyMatch(var1xx -> var1xx.kind() == 'p' && var1xx.text().equals(var2)));
   }

   private void video(Player var1, AppChannel.User var2, byte[] var3) {
      if (var3.length == 1) {
         var2.waiting = Math.max(0, var2.waiting - 1);
      } else {
         Calls.Call var4 = this.plugin.calls().of(var1.getUniqueId());
         if (var3.length <= 28000 && var4 != null && var4.on() && var4.mine(var1.getUniqueId()).camera) {
            if (var3.length > 0) {
               var1.sendPluginMessage(this.plugin, "akhuphone:video", new byte[]{1});
            }

            UUID var5 = var4.other(var1.getUniqueId()).id;
            AppChannel.User var6 = this.users.get(var5);
            Player var7 = Bukkit.getPlayer(var5);
            if (var6 != null && var7 != null && var7.getListeningPluginChannels().contains("akhuphone:video")) {
               long var8 = System.currentTimeMillis();
               if (var8 - var6.sent > 3000L) {
                  var6.waiting = 0;
               }

               if (var3.length == 0) {
                  var7.sendPluginMessage(this.plugin, "akhuphone:video", var3);
               } else if (var6.waiting < 10 && var2.pictures.take() && var3[0] == -1 && var3[1] == -40) {
                  var6.waiting++;
                  var6.sent = var8;
                  var7.sendPluginMessage(this.plugin, "akhuphone:video", var3);
               }
            }
         }
      }
   }

   private void upload(Player var1, AppChannel.User var2, byte[] var3) {
      if (var3.length > 18 && var3.length <= 28018) {
         String var4 = HexFormat.of().formatHex(var3, 0, 16);
         byte var5 = var3[16];
         byte var6 = var3[17];
         if (var6 >= 1 && var6 <= 8 && var5 >= 0 && var5 < var6) {
            if (var5 == 0) {
               if (!var2.photos.take()) {
                  this.note(var1, "Slow down a little.");
                  return;
               }

               var2.upload = var4;
               var2.parts = new byte[var6][];
            }

            if (var2.upload.equals(var4) && var2.parts.length == var6) {
               var2.parts[var5] = Arrays.copyOfRange(var3, 18, var3.length);
               if (!Arrays.stream(var2.parts).anyMatch(var0 -> var0 == null)) {
                  ByteBuffer var7 = ByteBuffer.allocate(Arrays.stream(var2.parts).mapToInt(var0 -> var0.length).sum());
                  Arrays.stream(var2.parts).forEach(var7::put);
                  var2.upload = "";
                  var2.parts = new byte[0][];
                  if (good(var7.array()) && this.plugin.store().keep(var4, var7.array())) {
                     var2.uploaded.add(var4);
                  } else {
                     this.note(var1, "This photo cannot be sent.");
                  }
               }
            }
         }
      }
   }

   private static boolean good(byte[] var0) {
      if (var0.length >= 4 && var0[0] == -1 && var0[1] == -40) {
         ImageReader var1 = ImageIO.getImageReadersByFormatName("jpeg").next();

         boolean var3;
         try (MemoryCacheImageInputStream var2 = new MemoryCacheImageInputStream(new ByteArrayInputStream(var0))) {
            var1.setInput(var2, true, true);
            return var1.getWidth(0) <= 1280 && var1.getHeight(0) <= 1280;
         } catch (RuntimeException | IOException var12) {
            var3 = false;
         } finally {
            var1.dispose();
         }

         return var3;
      } else {
         return false;
      }
   }

   private void download(Player var1, String var2, byte[] var3) {
      if (var1.isOnline()) {
         int var4 = (var3.length + 28000 - 1) / 28000;

         for (int var5 = 0; var5 < var4; var5++) {
            byte[] var6 = Arrays.copyOfRange(var3, var5 * 28000, Math.min(var3.length, (var5 + 1) * 28000));
            var1.sendPluginMessage(
               this.plugin,
               "akhuphone:photo",
               ByteBuffer.allocate(18 + var6.length).put(HexFormat.of().parseHex(var2)).put((byte)var5).put((byte)var4).put(var6).array()
            );
         }
      }
   }

   private static final class User {
      final Limit asks = new Limit(30.0, 10.0);
      final Limit pictures = new Limit(10.0, 65.0);
      final Limit photos = new Limit(3.0, 0.1);
      JsonObject call;
      String why = "Call ended";
      int seconds;
      int waiting;
      long sent;
      String upload = "";
      byte[][] parts = new byte[0][];
      final Set<String> uploaded = new HashSet<>();
   }
}
