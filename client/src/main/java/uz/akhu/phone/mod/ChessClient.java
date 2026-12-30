package uz.akhu.phone.mod;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Thin, revision-aware chess transport. Never predicts or decides a move on the client. */
final class ChessClient {
   private final BiConsumer<JsonObject, Consumer<JsonObject>> request;
   private final Map<String, JsonObject> boards = new HashMap<>();
   private final Map<String, Long> asked = new HashMap<>();
   private final Map<String, Long> pending = new HashMap<>();
   private final Map<String, Long> tokens = new HashMap<>();
   private final Map<String, String> operations = new HashMap<>();
   /** How long to wait after a look at the board that did not work: a broken game must not ask all the time. */
   private final Map<String, Long> waits = new HashMap<>();
   private final LongSupplier clock;
   private long generation, serial;

   ChessClient(BiConsumer<JsonObject, Consumer<JsonObject>> request) { this(request, System::currentTimeMillis); }

   ChessClient(BiConsumer<JsonObject, Consumer<JsonObject>> request, LongSupplier clock) { this.request = request; this.clock = clock; }

   void reset() { generation++; boards.clear(); asked.clear(); pending.clear(); tokens.clear(); operations.clear(); waits.clear(); }

   void invalidate(String chat) { asked.remove(chat); }

   String view(String chat) {
      long now = clock.getAsLong();
      if (now - asked.getOrDefault(chat, 0L) >= waits.getOrDefault(chat, 1500L) && now - pending.getOrDefault(chat, 0L) >= 5000) {
         send(chat, "view", "", "", "");
      }
      JsonObject board = boards.get(chat);
      return board == null ? "{}" : board.toString();
   }

   void send(String chat, String action, String from, String to, String promotion) {
      long now = clock.getAsLong(), epoch = generation;
      if (!action.equals("view") && pending.containsKey(chat) && !operations.getOrDefault(chat, "").equals("view")
         && now - pending.get(chat) < 5000) return;
      long token = ++serial;
      asked.put(chat, now); pending.put(chat, now);
      tokens.put(chat, token); operations.put(chat, action);
      JsonObject request = new JsonObject();
      request.addProperty("chat", chat); request.addProperty("action", action);
      JsonObject board = boards.get(chat);
      request.addProperty("revision", board != null && board.has("revision") ? board.get("revision").getAsLong() : 0);
      request.addProperty("from", from); request.addProperty("to", to); request.addProperty("promotion", promotion);
      this.request.accept(request, answer -> {
         if (epoch != generation) return;
         if (tokens.getOrDefault(chat, -1L) == token) { pending.remove(chat); operations.remove(chat); }
         if (answer.has("chess") && answer.get("chess").isJsonObject()) {
            JsonObject next = answer.getAsJsonObject("chess"), previous = boards.get(chat);
            if (next.has("revision") && (previous == null || !previous.has("revision")
               || next.get("revision").getAsLong() >= previous.get("revision").getAsLong())) boards.put(chat, next.deepCopy());
         }
         if (!answer.has("error")) waits.remove(chat);
         else if (action.equals("view")) waits.merge(chat, 3000L, (old, first) -> Math.min(30000L, old * 2));
         // The board may have changed: look once at what the server has now.
         else asked.put(chat, 0L);
      });
   }
}
