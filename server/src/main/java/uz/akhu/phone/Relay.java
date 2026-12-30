package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class Relay implements PluginMessageListener {
   static final String TOKEN = "akhuphone:token";
   private static final String PATH = "/phone/";
   private static final int ID = 16;
   private static final int IV = 12;
   private static final int PUBLIC = 44;
   private static final int BIGGEST = 4096;
   private static final int KEYS = 3;
   private static final int CHATS = 50;
   /** So many messages a phone elsewhere gets every few seconds. */
   private static final int LINES = 100;
   /** A part of a file. Written as text and with everything around it, it fits into the half megabyte a phone takes. */
   private static final int PART = 240000;
   private static final int PEOPLE = 500;
   private static final long AHEAD = 60000L;
   private static final long UNUSED = TimeUnit.DAYS.toMillis(30L);
   private static final Gson GSON = new Gson();
   private final PhonePlugin plugin;
   private final Path file;
   private final SecureRandom random = new SecureRandom();
   private final Map<String, Relay.Key> keys = new ConcurrentHashMap<>();
   private final Map<UUID, Limit> asking = new ConcurrentHashMap<>();
   private final Map<UUID, Limit> loading = new ConcurrentHashMap<>();
   private final Map<UUID, Limit> writing = new ConcurrentHashMap<>();
   private final Map<UUID, KeyPair> offers = new HashMap<>();
   private final Set<UUID> offered = new HashSet<>();
   private final ThreadPoolExecutor threads;
   private HttpServer server;
   private HttpContext context;
   private int age;

   Relay(PhonePlugin var1) {
      this.plugin = var1;
      this.file = var1.getDataFolder().toPath().resolve("relay-keys.txt");

      try {
         this.read();
      } catch (IOException var3) {
         var1.getLogger().severe("The phone keys cannot be read, so phones on other servers need a new login: " + var3);
      }

      this.threads = new ThreadPoolExecutor(3, 3, 1L, TimeUnit.MINUTES, new ArrayBlockingQueue<>(60), var0 -> {
         Thread var1x = new Thread(var0, "AkhuPhone relay");
         var1x.setDaemon(true);
         return var1x;
      });
      var1.getServer().getMessenger().registerOutgoingPluginChannel(var1, "akhuphone:token");
      var1.getServer().getMessenger().registerIncomingPluginChannel(var1, "akhuphone:token", this);
      this.server = (HttpServer)Bukkit.getServicesManager().load(HttpServer.class);
      if (this.server == null) {
         var1.getLogger().warning("No web server from MegaArena, so the phone works only on this server");
      } else {
         this.context = this.server.createContext("/phone/", this::come);
      }
   }

   void stop() {
      if (this.context != null) {
         try {
            this.server.removeContext(this.context);
         } catch (IllegalArgumentException var2) {
         }
      }

      this.threads.shutdownNow();
   }

   static byte[] derive(byte[] var0, String var1) throws GeneralSecurityException {
      Mac var2 = Mac.getInstance("HmacSHA256");
      var2.init(new SecretKeySpec(var0, "HmacSHA256"));
      return var2.doFinal(var1.getBytes(StandardCharsets.UTF_8));
   }

   static byte[] agree(KeyPair var0, byte[] var1) throws GeneralSecurityException {
      KeyAgreement var2 = KeyAgreement.getInstance("X25519");
      var2.init(var0.getPrivate());
      var2.doPhase(KeyFactory.getInstance("X25519").generatePublic(new X509EncodedKeySpec(var1)), true);
      MessageDigest var3 = MessageDigest.getInstance("SHA-256");
      var3.update("akhuphone".getBytes(StandardCharsets.UTF_8));
      var3.update(var2.generateSecret());
      var3.update(var0.getPublic().getEncoded());
      return var3.digest(var1);
   }

   void tick() {
      if (this.context != null && ++this.age % 20 == 0) {
         for (Player var2 : Bukkit.getOnlinePlayers()) {
            UUID var3 = var2.getUniqueId();
            if (!this.offered.contains(var3) && this.plugin.ready(var2) && var2.getListeningPluginChannels().contains("akhuphone:token")) {
               try {
                  KeyPair var4 = KeyPairGenerator.getInstance("X25519").generateKeyPair();
                  this.offered.add(var3);
                  this.offers.put(var3, var4);
                  var2.sendPluginMessage(this.plugin, "akhuphone:token", var4.getPublic().getEncoded());
               } catch (GeneralSecurityException var5) {
                  this.plugin.getLogger().warning("No phone key: " + var5);
               }
            }
         }
      }
   }

   void quit(UUID var1) {
      this.offered.remove(var1);
      this.offers.remove(var1);
   }

   public void onPluginMessageReceived(String var1, Player var2, byte[] var3) {
      KeyPair var4 = var1.equals("akhuphone:token") && var3.length == 44 && this.plugin.ready(var2) ? this.offers.remove(var2.getUniqueId()) : null;
      if (var4 != null) {
         try {
            long var5 = System.currentTimeMillis();
            Relay.Key var7 = new Relay.Key(var2.getUniqueId(), agree(var4, var3), 0L, var5);
            this.keys.put(var7.id, var7);
            this.keys
               .values()
               .stream()
               .filter(var1x -> var1x.player.equals(var7.player))
               .sorted(Comparator.<Relay.Key>comparingLong(var0 -> var0.used).reversed())
               .skip(3L)
               .toList()
               .forEach(var1x -> this.keys.remove(var1x.id));
            this.threads.execute(this::saveQuietly);
         } catch (RejectedExecutionException | GeneralSecurityException var8) {
            this.plugin.getLogger().warning("No phone key for " + var2.getName() + ": " + var8.getMessage());
         }
      }
   }

   void forget(UUID var1) {
      if (this.keys.values().removeIf(var1x -> var1x.player.equals(var1))) {
         this.saveQuietly();
      }
   }

   private void read() throws IOException {
      if (Files.exists(this.file)) {
         for (String var2 : Files.readAllLines(this.file)) {
            try {
               String[] var3 = var2.split(" ");
               Relay.Key var4 = new Relay.Key(UUID.fromString(var3[0]), HexFormat.of().parseHex(var3[1]), Long.parseLong(var3[2]), Long.parseLong(var3[3]));
               if (System.currentTimeMillis() - var4.used < UNUSED) {
                  this.keys.put(var4.id, var4);
               }
            } catch (GeneralSecurityException | RuntimeException var5) {
               this.plugin.getLogger().warning("Skipped a damaged line in relay-keys.txt");
            }
         }
      }
   }

   private synchronized void save() throws IOException {
      StringBuilder var1 = new StringBuilder();

      for (Relay.Key var3 : this.keys.values()) {
         var1.append(var3.player)
            .append(' ')
            .append(HexFormat.of().formatHex(var3.token))
            .append(' ')
            .append(var3.saved)
            .append(' ')
            .append(var3.used)
            .append('\n');
      }

      Path var4 = this.file.resolveSibling("relay-keys.txt.part");
      Files.writeString(var4, var1);
      Files.move(var4, this.file, StandardCopyOption.REPLACE_EXISTING);
   }

   private void saveQuietly() {
      try {
         this.save();
      } catch (IOException var2) {
         this.plugin.getLogger().severe("Could not save the phone keys: " + var2);
      }
   }

   private boolean fresh(Relay.Key var1, long var2) throws IOException {
      synchronized (var1) {
         if (var2 > var1.last && var2 != Long.MAX_VALUE) {
            var1.last = var2;
            var1.used = System.currentTimeMillis();
            if (var2 > var1.saved) {
               var1.saved = var2 > 9223372036854715807L ? var2 : var2 + 60000L;
               this.save();
            }

            return true;
         } else {
            return false;
         }
      }
   }

   private void come(HttpExchange var1) {
      try {
         this.threads.execute(() -> {
            try {
               HttpExchange var2 = var1;

               try {
                  this.answer(var1);
               } catch (Throwable var6) {
                  if (var1 != null) {
                     try {
                        var2.close();
                     } catch (Throwable var5) {
                        var6.addSuppressed(var5);
                     }
                  }

                  throw var6;
               }

               if (var1 != null) {
                  var1.close();
               }
            } catch (IOException var7) {
            } catch (RuntimeException var8) {
               this.plugin.getLogger().warning("Phone relay: " + var8);
            }
         });
      } catch (RejectedExecutionException var3) {
         var1.close();
      }
   }

   private void answer(HttpExchange var1) throws IOException {
      String var2 = var1.getRequestHeaders().getFirst("Content-Length");
      if (var1.getRequestMethod().equals("POST")
         && var1.getRequestURI().getPath().equals("/phone/")
         && var2 != null
         && var2.matches("\\d{1,4}")
         && Integer.parseInt(var2) <= 4096) {
         byte[] var3 = var1.getRequestBody().readNBytes(4096);
         Relay.Key var4 = var3.length < 52 ? null : this.keys.get(HexFormat.of().formatHex(var3, 0, 16));
         if (var4 == null) {
            var1.sendResponseHeaders(401, -1L);
         } else {
            ByteBuffer var5;
            try {
               Cipher var6 = Cipher.getInstance("AES/GCM/NoPadding");
               var6.init(2, var4.in, new GCMParameterSpec(128, var3, 16, 12));
               var6.updateAAD(var3, 0, 16);
               var5 = ByteBuffer.wrap(var6.doFinal(var3, 28, var3.length - 16 - 12));
            } catch (GeneralSecurityException var16) {
               var1.sendResponseHeaders(401, -1L);
               return;
            }

            long var17 = var5.getLong();
            Relay.Ask var9;
            try {
               var9 = GSON.fromJson(StandardCharsets.UTF_8.decode(var5).toString(), Relay.Ask.class);
            } catch (JsonParseException e) {
               var9 = null;
            }

            // Big files come in many parts, so they are counted apart from the chats.
            boolean file = var9 != null && var9.file != null;
            Limit limit = file
               ? this.loading.computeIfAbsent(var4.player, id -> new Limit(40.0, 4.0))
               : this.asking.computeIfAbsent(var4.player, id -> new Limit(15.0, 2.0));
            if (!limit.take()) {
               var1.sendResponseHeaders(429, -1L);
            } else {
               Relay.Answer var8;
               if (!this.fresh(var4, var17)) {
                  var8 = Relay.Answer.only(var4.last, null);
               } else {
                  Relay.Ask ask = var9;
                  var8 = ask == null ? null : (file ? this.file(var4.player, ask) : this.onMain(() -> this.serve(var4.player, ask)));
                  if (var8 == null) {
                     var1.sendResponseHeaders(403, -1L);
                     return;
                  }
               }

               byte[] var18;
               try {
                  byte[] var10 = new byte[12];
                  this.random.nextBytes(var10);
                  Cipher var11 = Cipher.getInstance("AES/GCM/NoPadding");
                  var11.init(1, var4.out, new GCMParameterSpec(128, var10));
                  var11.updateAAD(var3, 0, 16);
                  byte[] var12 = GSON.toJson(var8).getBytes(StandardCharsets.UTF_8);
                  byte[] var13 = var11.doFinal(ByteBuffer.allocate(8 + var12.length).putLong(var17).put(var12).array());
                  var18 = ByteBuffer.allocate(12 + var13.length).put(var10).put(var13).array();
               } catch (GeneralSecurityException var14) {
                  throw new IOException(var14);
               }

               var1.sendResponseHeaders(200, var18.length);
               var1.getResponseBody().write(var18);
            }
         }
      } else {
         var1.sendResponseHeaders(400, -1L);
      }
   }

   /** A part of a photo or a recording, for somebody who may see it right now. */
   private Relay.Answer file(UUID me, Relay.Ask ask) throws IOException {
      Boolean sees = this.onMain(() -> Bukkit.getOfflinePlayer(me).isBanned() ? null : (Boolean)this.plugin.app().sees(me, ask.file));
      if (sees == null) {
         return null;
      }

      Store.Part part = sees ? this.plugin.store().part(ask.file, ask.from, PART) : null;
      return part == null
         ? Relay.Answer.only(0L, "This photo is gone.")
         : new Relay.Answer(0L, null, false, null, null, null, null, Features.VERSION, null, ask.file, part.size(), ask.from, java.util.Base64.getEncoder().encodeToString(part.data()), null);
   }

   private <T> T onMain(java.util.concurrent.Callable<T> what) throws IOException {
      Future<T> var3 = Bukkit.getScheduler().callSyncMethod(this.plugin, what);

      try {
         return var3.get(3L, TimeUnit.SECONDS);
      } catch (InterruptedException var5) {
         Thread.currentThread().interrupt();
         throw new IOException(var5);
      } catch (TimeoutException | ExecutionException var6) {
         var3.cancel(false);
         throw new IOException(var6);
      }
   }

   private static UUID chat(String var0) {
      try {
         return var0 == null ? null : UUID.fromString(var0);
      } catch (IllegalArgumentException var2) {
         return null;
      }
   }

   private Relay.Answer serve(UUID var1, Relay.Ask var2) {
      if (Bukkit.getOfflinePlayer(var1).isBanned()) {
         return null;
      } else {
         Store var3 = this.plugin.store();
         String var6 = null;
         UUID var7 = chat(var2.to);
         if (var2.text != null) {
            if (var7 != null && var3.reaches(var1, var7) && !var7.equals(var1)) {
               if (!this.writing.computeIfAbsent(var1, var0 -> new Limit(5.0, 0.5)).take()) {
                  var6 = "Slow down a little.";
               } else {
                  var6 = this.plugin.send(var1, var3.name(var1), var7, 't', var2.text);
               }
            } else {
               var6 = "This player is not known.";
            }
         }

         if (var2.act != null) {
            try {
               String what = var2.act.get("do").getAsString();
               JsonObject did = this.writing.computeIfAbsent(var1, id -> new Limit(5.0, 0.5)).take()
                  ? this.plugin.features().serve(var1, what, var2.act, true)
                  : AppChannel.error("Slow down a little.");
               var6 = did == null ? "This works on AKHU SMP only." : (did.has("error") ? did.get("error").getAsString() : null);
            } catch (IllegalStateException | UnsupportedOperationException | NullPointerException | ClassCastException | IllegalArgumentException e) {
               var6 = "The phone did not understand that.";
            }
         }

         UUID var8 = chat(var2.open);
         com.google.gson.JsonArray var9 = null;
         if (var8 != null && var3.reaches(var1, var8) && !var8.equals(var1)) {
            this.plugin.read(var1, var8);
            // A 2.0 phone takes half a megabyte at most and knows nothing about older pages, so it gets the last hundred as before.
            boolean older = var2.before > 0L;
            List<Store.Message> all = var3.chat(var1, var8).stream().filter(line -> older ? line.time() < var2.before : line.time() > var2.since).toList();
            all = all.subList(Math.max(0, all.size() - (older ? Features.PAGE : LINES)), all.size());
            var9 = Features.fitting(this.plugin.features().lines(var1, var8, all, var2.v >= Features.VERSION), 200000);
         }

         return new Relay.Answer(
            0L, var6, var3.person(var1).quiet, this.chats(var1), var2.people ? this.people(var1) : null, var2.open, var9,
            Features.VERSION, var2.before > 0L ? var2.before : null, null, null, null, null, var9 == null ? null : var3.edits(var1, var8)
         );
      }
   }

   List<Relay.Chat> chats(UUID var1) {
      Store var2 = this.plugin.store();
      ArrayList var3 = new ArrayList();

      for (UUID var5 : var2.partners(var1).stream().limit(50L).toList()) {
         List var6 = var2.chat(var1, var5);
         Store.Message var7 = var6.isEmpty() ? null : (Store.Message)var6.getLast();
         var3.add(
            new Relay.Chat(
               var5.toString(),
               var2.name(var5),
               this.plugin.visible(var5),
               var2.unread(var1, var5),
               var7 == null ? 0L : var7.time(),
               var7 == null ? "" : last(var7),
               var7 != null && var7.from().equals(var1),
               var2.group(var5) != null
            )
         );
      }

      return var3;
   }

   List<Relay.Someone> people(UUID var1) {
      return this.plugin
         .store()
         .everybody()
         .stream()
         .filter(var1x -> !var1x.equals(var1))
         .map(var1x -> new Relay.Someone(var1x.toString(), this.plugin.store().name(var1x), this.plugin.visible(var1x)))
         .sorted(Comparator.comparing(var0 -> !var0.online))
         .limit(500L)
         .toList();
   }

   static String last(Store.Message line) {
      return switch (line.kind()) {
         case 'p' -> "Photo";
         case 'v' -> "Video";
         case 'a' -> "Voice message";
         default -> begin(line.text());
      };
   }

   private static String begin(String var0) {
      return var0.codePointCount(0, var0.length()) <= 60 ? var0 : var0.substring(0, var0.offsetByCodePoints(0, 60)) + "...";
   }

   /** The fields from "version" on are new in 2.1. Older phones do not look at them. */
   record Answer(
      long last, String error, boolean quiet, List<Relay.Chat> chats, List<Relay.Someone> people, String open, com.google.gson.JsonArray lines,
      Integer version, Long before, String file, Long size, Long from, String part, Long edits
   ) {
      static Relay.Answer only(long last, String error) {
         return new Relay.Answer(last, error, false, null, null, null, null, Features.VERSION, null, null, null, null, null, null);
      }
   }

   /** The fields from "v" on are new in 2.1. */
   record Ask(String open, long since, boolean people, String to, String text, int v, long before, JsonObject act, String file, long from) {
   }

   record Chat(String id, String name, boolean online, int unread, long time, String last, boolean mine, boolean group) {
   }

   static final class Key {
      final String id;
      final UUID player;
      final byte[] token;
      final SecretKeySpec in;
      final SecretKeySpec out;
      long last;
      long saved;
      volatile long used;

      Key(UUID var1, byte[] var2, long var3, long var5) throws GeneralSecurityException {
         this.player = var1;
         this.token = var2;
         this.last = var3;
         this.saved = var3;
         this.used = var5;
         this.id = HexFormat.of().formatHex(Relay.derive(var2, "id"), 0, 16);
         this.in = new SecretKeySpec(Relay.derive(var2, "to server"), "AES");
         this.out = new SecretKeySpec(Relay.derive(var2, "to phone"), "AES");
      }
   }

   /** What is empty is null, so it takes no room on the way. */
   record Line(
      long time, String from, boolean mine, String kind, String text,
      Long replyTo, String replyFrom, String replyText, Map<String, Integer> reactions, String reacted, Boolean forwarded
   ) {
   }

   record Someone(String id, String name, boolean online) {
   }
}
