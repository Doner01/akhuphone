package uz.akhu.phone.mod;

import com.google.gson.JsonObject;
import java.util.*;

/** Capability-gated, own-server-only transport. Caches are discarded at every handshake. */
final class LeadersClient {
   static final List<String> GAMES = List.of("snake", "blocks", "bee", "slime", "mines", "breaker", "2048");
   private final App app;
   private boolean capable;
   private long generation;
   private final Map<String, JsonObject> lists = new HashMap<>();
   private final Map<String, Long> asked = new HashMap<>(), sentAt = new HashMap<>();
   private final Map<String, Long> sent = new HashMap<>();
   LeadersClient(App app) { this.app = app; }
   void reset() { capable = false; generation++; lists.clear(); asked.clear(); sent.clear(); sentAt.clear(); }
   void hello(JsonObject hello) {
      reset();
      capable = hello.has("leaders") && hello.get("leaders").getAsBoolean();
      if (problem() == null) for (String game : GAMES) {
         try { score(game, Long.parseLong(app.get("best2." + game, "0"))); } catch (NumberFormatException ignored) {}
      }
   }
   String problem() {
      // noServer's existing sentence is also used off-server and in singleplayer.
      if (!app.atHome() || app.noExtras() != null) return app.noServer();
      return capable ? null : "This needs a newer server.";
   }
   String view(String game) {
      if (problem() != null) return "";
      long now = System.currentTimeMillis();
      if (now - asked.getOrDefault(game, 0L) > 5000) {
         asked.put(game, now);
         long epoch = generation;
         app.ask("leaders", App.with("game", game), answer -> {
            if (epoch == generation && answer.has("leaders")) lists.put(game, answer.deepCopy());
         });
      }
      return lists.getOrDefault(game, new JsonObject()).toString();
   }
   void score(String game, long score) {
      if (problem() != null || !GAMES.contains(game) || score <= 0) return;
      long old = sent.getOrDefault(game, 0L), now = System.currentTimeMillis();
      if (old != 0 && (game.equals("mines") ? score >= old : score <= old)) return;
      // A running game updates its local record every paint. At most one write/second;
      // the next paint sends the newest value, and hello retries all persisted records.
      if (now - sentAt.getOrDefault(game, 0L) < 1000) return;
      sentAt.put(game, now); sent.put(game, score);
      long epoch = generation;
      app.ask("leader-score", App.with("game", game, "score", score), answer -> {
         if (epoch != generation) return;
         if (answer.has("leaders")) { lists.put(game, answer.deepCopy()); asked.put(game, now); }
         else sent.remove(game, score);
      });
   }
}
