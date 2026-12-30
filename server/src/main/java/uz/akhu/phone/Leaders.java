package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Public, self-reported arcade records; chess outcomes come only from ChessServer. */
final class Leaders {
   static final Map<String, Long> LIMITS = Map.of(
      "snake", 1090L, "blocks", 1_000_000_000L, "bee", 86_400L,
      "slime", 13_003_200L, "mines", 86_400L, "breaker", 1_000_000_000L, "2048", 4_000_000L);
   static final int MAX_ROWS = 8192, MAX_GAMES = 4096, MAX_BYTES = 2 * 1024 * 1024;
   private static final Gson GSON = new Gson();
   private final PhonePlugin plugin;
   private final Path file;
   private Data data = new Data();
   static final class Data {
      long sequence;
      List<Entry> rows = new ArrayList<>();
      Map<String, String> counted = new HashMap<>();
   }
   record Entry(String id, String name, String game, long score, long order) {}

   Leaders(PhonePlugin plugin, Path folder) {
      this.plugin = plugin; file = folder.resolve("leaders.json");
      if (!Files.exists(file)) return;
      try {
         if (Files.size(file) > MAX_BYTES) throw new IOException("Leaderboard too large");
         Data loaded = GSON.fromJson(Files.readString(file), Data.class);
         if (loaded == null || loaded.rows == null || loaded.counted == null || loaded.sequence < 0
            || loaded.rows.size() > MAX_ROWS || loaded.counted.size() > MAX_GAMES) throw new IOException("Invalid leaderboard");
         Set<String> keys = new HashSet<>();
         for (Entry e : loaded.rows) {
            UUID.fromString(e.id);
            if (!valid(e.game, e.score, true) || e.name == null || e.name.length() > 32 || e.order < 1
               || e.order > loaded.sequence || !keys.add(e.id + ":" + e.game)) throw new IOException("Invalid record");
         }
         for (var e : loaded.counted.entrySet()) {
            if (!e.getKey().matches("[0-9a-f-]{36}_[0-9a-f-]{36}")) throw new IOException("Invalid chess pair");
            UUID.fromString(e.getValue());
         }
         data = loaded;
      } catch (IOException | RuntimeException e) { Features.setAside(plugin, file, e); }
   }

   static boolean valid(String game, long score, boolean chess) {
      return score > 0 && (chess && "chess".equals(game) ? score <= Integer.MAX_VALUE
         : LIMITS.containsKey(game) && score <= LIMITS.get(game));
   }

   synchronized JsonObject request(UUID me, JsonObject request, boolean submit) {
      try {
         String game = request.get("game").getAsString();
         if (!LIMITS.containsKey(game) && !game.equals("chess")) return AppChannel.error("Unknown game.");
         if (submit) {
            JsonElement value = request.get("score");
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
               || !value.toString().matches("[0-9]{1,10}")) return AppChannel.error("Invalid score.");
            long score = value.getAsLong();
            if (!valid(game, score, false)) return AppChannel.error("Invalid score.");
            best(me, plugin.store().name(me), game, score);
         }
         return list(me, game);
      } catch (IOException e) { return AppChannel.error("The leaderboard could not be saved."); }
      catch (RuntimeException e) { return AppChannel.error("Invalid score."); }
   }

   synchronized void best(UUID me, String name, String game, long score) throws IOException {
      if (!valid(game, score, false)) throw new IllegalArgumentException("Invalid score");
      Entry old = find(me, game);
      if (old != null && (game.equals("mines") ? score >= old.score : score <= old.score)) return;
      replace(me, name, game, score, old);
   }

   /** Idempotent across reads, duplicate actions, reconnects and restart. One live game per pair. */
   synchronized void win(String pair, String gameId, UUID winner) throws IOException {
      if (gameId == null || gameId.equals(data.counted.get(pair))) return;
      if (!data.counted.containsKey(pair) && data.counted.size() >= MAX_GAMES) throw new IOException("Leaderboard full");
      Entry old = find(winner, "chess");
      String previous = data.counted.put(pair, gameId);
      try { replace(winner, plugin.store().name(winner), "chess", old == null ? 1 : old.score + 1, old); }
      catch (IOException | RuntimeException e) {
         if (previous == null) data.counted.remove(pair); else data.counted.put(pair, previous);
         throw e;
      }
   }

   private Entry find(UUID who, String game) {
      return data.rows.stream().filter(e -> e.id.equals(who.toString()) && e.game.equals(game)).findFirst().orElse(null);
   }

   private void replace(UUID me, String name, String game, long score, Entry old) throws IOException {
      if (old == null && data.rows.size() >= MAX_ROWS) throw new IOException("Leaderboard full");
      Entry next = new Entry(me.toString(), Features.clean(name, 32, false), game, score, ++data.sequence);
      if (old != null) data.rows.remove(old);
      data.rows.add(next);
      try { save(); }
      catch (IOException e) { data.rows.remove(next); if (old != null) data.rows.add(old); data.sequence--; throw e; }
   }

   synchronized JsonObject list(UUID me, String game) {
      Comparator<Entry> order = Comparator.comparingLong(Entry::score);
      if (!game.equals("mines")) order = order.reversed();
      List<Entry> rows = data.rows.stream().filter(e -> e.game.equals(game)).sorted(order.thenComparingLong(Entry::order)).toList();
      JsonObject out = new JsonObject(); out.addProperty("game", game);
      JsonArray top = new JsonArray();
      for (int i = 0; i < rows.size(); i++) {
         Entry e = rows.get(i);
         if (i < 10 || e.id.equals(me.toString())) {
            JsonObject row = GSON.toJsonTree(e).getAsJsonObject(); row.remove("order"); row.remove("game");
            row.addProperty("place", i + 1); row.addProperty("mine", e.id.equals(me.toString()));
            if (i < 10) top.add(row);
            if (e.id.equals(me.toString())) out.add("own", row);
         }
      }
      out.add("leaders", top); return out;
   }

   private void save() throws IOException {
      byte[] bytes = GSON.toJson(data).getBytes(StandardCharsets.UTF_8);
      if (bytes.length > MAX_BYTES) throw new IOException("Leaderboard too large");
      Files.createDirectories(file.getParent());
      Path temp = Files.createTempFile(file.getParent(), ".leaders-", ".tmp");
      try {
         Files.write(temp, bytes);
         try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
         catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
      } finally { Files.deleteIfExists(temp); }
   }
}
