package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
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
import java.util.LinkedHashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class AppChannel implements PluginMessageListener {
   static final String APP = "akhuphone:app";
   static final String VIDEO = "akhuphone:video";
   static final String PHOTO = "akhuphone:photo";
   private static final int PICTURE = 28000;
   private static final int PARTS = 12;
   /** Videos and voice messages may be bigger than photos. */
   private static final int CLIP = 220;
   private static final byte[] CLIP_START = "AKC1".getBytes(StandardCharsets.US_ASCII);
   private static final int HEAD = 18;
   private static final int LINES = 60;
   private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
   private final PhonePlugin plugin;
   private final Map<UUID, AppChannel.User> users = new HashMap<>();
   private Set<UUID> online = Set.of();
   private ChessServer chess;
   private Leaders leaders;
   private Leaders leaders() {
      if (leaders == null) leaders = new Leaders(plugin, plugin.getDataFolder().toPath());
      return leaders;
   }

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

   static byte[] bytes(JsonObject answer) {
      return GSON.toJson(answer).getBytes(StandardCharsets.UTF_8);
   }

   private void send(Player var1, JsonObject var2) {
      if (var1 != null) {
         var1.sendPluginMessage(this.plugin, "akhuphone:app", bytes(var2));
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
         var4.add("line", GSON.toJsonTree(this.plugin.features().line(var1.getUniqueId(), var2, var3)));
         this.event(var1, "message", var4);
         return true;
      }
   }

   /** Tells a player that somebody has read their messages. */
   void read(UUID to, UUID by, long time) {
      if (this.has(to)) {
         JsonObject read = new JsonObject();
         read.addProperty("chat", by.toString());
         read.addProperty("time", time);
         this.event(Bukkit.getPlayer(to), "read", read);
      }
   }

   private JsonElement people(java.util.Collection<UUID> all) {
      return GSON.toJsonTree(all.stream().map(id -> new Relay.Someone(id.toString(), this.plugin.store().name(id), this.plugin.visible(id))).toList());
   }

   /** Tells a player that somebody asked to be friends, said yes, or is not a friend any more. */
   void friends(UUID to, UUID by, String what) {
      if (this.has(to)) {
         JsonObject event = new JsonObject();
         event.addProperty("id", by.toString());
         event.addProperty("name", this.plugin.store().name(by));
         event.addProperty("what", what);
         this.event(Bukkit.getPlayer(to), "friends", event);
      }
   }

   private void deleted(UUID by, UUID chat, long time) {
      Group group = this.plugin.store().group(chat);
      boolean all = chat.equals(Store.ALL);
      for (UUID id : List.copyOf(this.users.keySet())) {
         if (all || id.equals(by) || (group == null ? id.equals(chat) : group.members.containsKey(id))) {
            JsonObject gone = new JsonObject();
            gone.addProperty("chat", (all || group != null || id.equals(by) ? chat : by).toString());
            gone.addProperty("time", time);
            this.event(Bukkit.getPlayer(id), "deleted", gone);
         }
      }
   }

   /** Tells a player that they are not in a group any more. */
   void gone(UUID who, UUID group) {
      if (this.has(who)) {
         JsonObject gone = new JsonObject();
         gone.addProperty("chat", group.toString());
         this.event(Bukkit.getPlayer(who), "gone", gone);
      }
   }

   static String place(Location at) {
      return world(at.getWorld()) + "  " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
   }

   static String world(World world) {
      return switch (world.getEnvironment()) {
         case NORMAL -> "Overworld";
         case NETHER -> "Nether";
         case THE_END -> "The End";
         default -> world.getName();
      };
   }

   record Recent(String id, String name, boolean online, long time, String text, boolean mine) {
   }

   /** Tells one player with the mod about something. */
   void tell(UUID who, String event, JsonObject what) {
      if (this.has(who)) {
         this.event(Bukkit.getPlayer(who), event, what);
      }
   }

   Set<UUID> phones() {
      return Set.copyOf(this.users.keySet());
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

      if (var4.has("do") && var4.get("do").isJsonPrimitive() && var4.get("do").getAsString().equals("noise")) {
         this.noise(var1, var2, var4);
         return;
      }

      JsonObject var5;
      try {
         boolean ranking = var4.has("do") && (var4.get("do").getAsString().equals("leaders") || var4.get("do").getAsString().equals("leader-score"));
         var5 = (ranking ? var2.leaderRequests.take() : var2.asks.take()) ? this.serve(var1, var2, var4) : error("Slow down a little.");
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

   /** Whether the mods of both players carry the sounds of the game themselves. */
   boolean carrySounds(UUID one, UUID two) {
      AppChannel.User a = this.users.get(one);
      AppChannel.User b = this.users.get(two);
      return a != null && b != null && a.version >= 4 && b.version >= 4;
   }

   /** The sounds of the game around somebody in a call, for the one on the other end. */
   private void noise(Player from, AppChannel.User user, JsonObject what) {
      UUID to = this.plugin.calls().hearing.get(from.getUniqueId());
      Player other = to == null ? null : Bukkit.getPlayer(to);
      if (other == null || !user.noises.take() || !this.carrySounds(from.getUniqueId(), to) || !this.plugin.worldSounds() || WorldSounds.near(from, other)) {
         return;
      }

      JsonArray good = new JsonArray();
      try {
         for (JsonElement one : what.getAsJsonArray("s")) {
            JsonArray sound = one.getAsJsonArray();
            String name = sound.get(0).getAsString();
            float loud = sound.get(1).getAsFloat();
            float pitch = sound.get(2).getAsFloat();
            if (good.size() < 12 && name.matches("[a-z0-9_.-]{1,40}:[a-z0-9_./-]{1,80}") && loud > 0.0F && pitch > 0.0F) {
               JsonArray clean = new JsonArray();
               clean.add(name);
               clean.add(Math.min(1.0F, loud));
               clean.add(Math.clamp(pitch, 0.5F, 2.0F));
               good.add(clean);
            }
         }
      } catch (IllegalStateException | UnsupportedOperationException | NullPointerException | IllegalArgumentException | IndexOutOfBoundsException | ClassCastException e) {
         return;
      }

      if (!good.isEmpty()) {
         JsonObject event = new JsonObject();
         event.add("s", good);
         this.event(other, "noise", event);
      }
   }

   static JsonObject error(String var0) {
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
            var6.addProperty("version", Features.VERSION);
            this.plugin.features().hello(var1, var6);
            var6.addProperty("chess", true);
            var6.addProperty("leaders", true);
            if (var3.has("chess") && var3.get("chess").getAsBoolean()) {
               if (this.chess == null) this.chess = new ChessServer(this.plugin, this.plugin.getDataFolder().toPath(), this.leaders());
               var6.add("chessInvites", this.chess.invitations(var4));
            }
            var2.version = var3.has("v") ? var3.get("v").getAsInt() : 1;
            JsonObject holds = new JsonObject();
            this.users.forEach((id, user) -> {
               if (user.holds > 0 && !id.equals(var4) && this.plugin.visible(id)) {
                  holds.addProperty(id.toString(), user.holds);
               }
            });
            var6.add("holds", holds);
            break;
         case "leaders":
         case "leader-score":
            return this.leaders().request(var4, var3, var7.equals("leader-score"));
         case "chess":
            if (this.chess == null) this.chess = new ChessServer(this.plugin, this.plugin.getDataFolder().toPath(), this.leaders());
            JsonObject chessReply = this.chess.request(var4, var3);
            if (!chessReply.has("error") && var3.has("action") && !var3.get("action").getAsString().equals("view")) {
               UUID peer = UUID.fromString(var3.get("chat").getAsString());
               if (this.has(peer)) {
                  JsonObject change = new JsonObject();
                  change.addProperty("chat", var4.toString());
                  change.addProperty("name", this.plugin.store().name(var4));
                  change.addProperty("action", var3.get("action").getAsString());
                  this.event(Bukkit.getPlayer(peer), "chess", change);
               }
            }
            return chessReply;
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
            this.plugin.read(var4, var18);
            if (var5.group(var18) == null && !var18.equals(Store.ALL) && !var5.person(var18).hideSeen) {
               var6.addProperty("read", var5.readBy(var18, var4));
            }

            var6.addProperty("chat", var18.toString());
            int most = var3.has("count") ? Math.clamp(var3.get("count").getAsInt(), 1, Features.PAGE) : LINES;
            var6.add("lines", Features.fitting(this.plugin.features().lines(var4, var18, var12.subList(Math.max(0, var12.size() - most), var12.size()), true), 58000));
            break;
         case "seen":
            this.plugin.read(var4, this.known(var4, var3, "chat"));
            break;
         case "typing":
            UUID reader = this.known(var4, var3, "chat");
            if (var5.knows(reader) && this.plugin.visible(var4) && this.plugin.refusal(var4, reader) == null && this.has(reader)) {
               JsonObject typing = new JsonObject();
               typing.addProperty("chat", var4.toString());
               this.event(Bukkit.getPlayer(reader), "typing", typing);
            }
            break;
         case "where":
            UUID friend = this.known(var4, var3, "to");
            if (this.plugin.phone(var4).tooFast()) {
               return error("Slow down a little.");
            }

            String hidden = this.plugin.send(var4, var1.getName(), friend, 'l', place(var1.getLocation()));
            if (hidden != null) {
               return error(hidden);
            }
            break;
         case "hold":
            var2.holds = Math.clamp(var3.get("how").getAsInt(), 0, 2);
            if (this.plugin.visible(var4)) {
               JsonObject hold = new JsonObject();
               hold.addProperty("id", var4.toString());
               hold.addProperty("how", var2.holds);
               this.users.keySet().stream().filter(id -> !id.equals(var4)).toList().forEach(id -> this.event(Bukkit.getPlayer(id), "hold", hold));
            }
            break;
         case "friends":
            Store.Person self = var5.person(var4);
            var6.add("friends", this.people(self.friends));
            var6.add("requests", this.people(self.asked));
            var6.add("sent", this.people(var5.askedBy(var4)));
            var6.add("blocked", this.people(self.blocked));
            var6.addProperty("onlyFriends", self.onlyFriends);
            var6.addProperty("hideSeen", self.hideSeen);
            break;
         case "friend":
            UUID mate = UUID.fromString(var3.get("who").getAsString());
            String answer = var3.get("what").getAsString();
            if (this.plugin.phone(var4).tooFast()) {
               return error("Slow down a little.");
            } else if (answer.equals("ask") || answer.equals("yes")) {
               String no = answer.equals("ask") ? this.plugin.friends().ask(var4, mate) : this.plugin.friends().accept(var4, mate);
               if (no != null) {
                  return error(no);
               }
            } else if (var5.knows(mate)) {
               this.plugin.friends().remove(var4, mate);
            }
            break;
         case "block":
            UUID pest = UUID.fromString(var3.get("who").getAsString());
            if (pest.equals(var4) || !var5.knows(pest)) {
               return error("This player is not known.");
            }

            this.plugin.friends().block(var4, pest, var3.get("on").getAsBoolean());
            break;
         case "privacy":
            if (var3.has("onlyFriends")) {
               var5.person(var4).onlyFriends = var3.get("onlyFriends").getAsBoolean();
            }

            if (var3.has("hideSeen")) {
               var5.person(var4).hideSeen = var3.get("hideSeen").getAsBoolean();
            }

            var5.save(var4);
            break;
         case "delete":
            UUID where = this.known(var4, var3, "chat");
            long time = var3.get("time").getAsLong();
            if (!var5.delete(var4, where, time)) {
               return error("This message is gone.");
            }

            this.deleted(var4, where, time);
            break;
         case "calls":
            var6.add(
               "calls",
               GSON.toJsonTree(
                  var5.calls(var4)
                     .stream()
                     .map(
                        recent -> new AppChannel.Recent(
                           recent.other().toString(),
                           var5.name(recent.other()),
                           this.plugin.visible(recent.other()),
                           recent.line().time(),
                           recent.line().text(),
                           recent.line().from().equals(var4)
                        )
                     )
                     .toList()
               )
            );
            break;
         case "group-new":
            Set<UUID> others = new LinkedHashSet<>();
            var3.getAsJsonArray("members").forEach(member -> others.add(UUID.fromString(member.getAsString())));
            String name = var3.get("name").getAsString();
            String problem = this.plugin.phone(var4).tooFast() ? "Slow down a little." : this.plugin.groups().problem(var4, name, others);
            if (problem != null) {
               return error(problem);
            }

            var6.addProperty("chat", this.plugin.groups().create(var4, name, others).toString());
            break;
         case "group":
            Group group = var5.group(this.known(var4, var3, "chat"));
            var6.addProperty("name", group.name);
            var6.addProperty("owner", group.owner.toString());
            var6.addProperty("mine", group.owner.equals(var4));
            var6.add(
               "members",
               GSON.toJsonTree(group.members.keySet().stream().map(id -> new Relay.Someone(id.toString(), var5.name(id), this.plugin.visible(id))).toList())
            );
            break;
         case "group-add":
         case "group-remove":
            UUID which = this.known(var4, var3, "chat");
            UUID who = UUID.fromString(var3.get("who").getAsString());
            String refusal = this.plugin.phone(var4).tooFast()
               ? "Slow down a little."
               : (var7.equals("group-add") ? this.plugin.groups().add(var4, which, who) : this.plugin.groups().remove(var4, which, who));
            if (refusal != null) {
               return error(refusal);
            }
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

            String kind = var3.has("kind") ? var3.get("kind").getAsString() : "p";
            String refused = this.plugin.send(var4, var1.getName(), var16, kind.equals("v") ? 'v' : (kind.equals("a") ? 'a' : 'p'), var10);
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
            JsonObject more = this.plugin.features().serve(var4, var7, var3, false);
            return more == null ? error("This needs a newer server.") : more;
      }

      return var6;
   }

   private UUID known(UUID var1, JsonObject var2, String var3) {
      UUID var4 = UUID.fromString(var2.get(var3).getAsString());
      if (!var4.equals(var1) && this.plugin.store().reaches(var1, var4)) {
         return var4;
      } else {
         throw new IllegalArgumentException();
      }
   }

   /** Whether a photo or a recording is in one of the chats of this player. */
   boolean sees(UUID var1, String var2) {
      return this.plugin
         .store()
         .partners(var1)
         .stream()
         .anyMatch(var3 -> this.plugin.store().chat(var1, var3).stream().anyMatch(var1xx -> Store.file(var1xx.kind()) && var1xx.text().equals(var2)));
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
         int var5 = var3[16] & 255;
         int var6 = var3[17] & 255;
         if (var6 >= 1 && var6 <= CLIP && var5 < var6) {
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
      if (var0.length >= 10 && Arrays.equals(var0, 0, 4, CLIP_START, 0, 4)) {
         return true;
      } else if (var0.length > PARTS * 28000) {
         return false;
      }

      if (var0.length >= 4 && var0[0] == -1 && var0[1] == -40) {
         ImageReader var1 = ImageIO.getImageReadersByFormatName("jpeg").next();

         boolean var3;
         try (MemoryCacheImageInputStream var2 = new MemoryCacheImageInputStream(new ByteArrayInputStream(var0))) {
            var1.setInput(var2, true, true);
            return var1.getWidth(0) <= 1600 && var1.getHeight(0) <= 1600;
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

   private void download(Player to, String id, byte[] data) {
      this.download(to, id, data, 0);
   }

   /** A few parts in every tick, so that a video does not hold up the game of the one who gets it. */
   private void download(Player to, String id, byte[] data, int from) {
      int count = (data.length + 28000 - 1) / 28000;
      for (int part = from; part < Math.min(count, from + 2) && to.isOnline(); part++) {
         byte[] piece = Arrays.copyOfRange(data, part * 28000, Math.min(data.length, (part + 1) * 28000));
         to.sendPluginMessage(
            this.plugin,
            "akhuphone:photo",
            ByteBuffer.allocate(18 + piece.length).put(HexFormat.of().parseHex(id)).put((byte)part).put((byte)count).put(piece).array()
         );
      }

      if (from + 2 < count && to.isOnline()) {
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.download(to, id, data, from + 2), 1L);
      }
   }

   private static final class User {
      final Limit asks = new Limit(30.0, 10.0);
      final Limit leaderRequests = new Limit(12.0, 2.0);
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
      /** How the phone is held: 0 not at all, 1 looking at it, 2 for a selfie. */
      int holds;
      int version = 1;
      final Limit noises = new Limit(12.0, 20.0);
   }
}
