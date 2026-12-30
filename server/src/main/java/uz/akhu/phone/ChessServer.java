package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Authoritative friend chess. Separate, atomic files never change legacy chat/photo data. */
final class ChessServer {
   private static final Gson GSON = new Gson();
   private final PhonePlugin plugin;
   private final Path folder;
   private final Leaders leaders;

   ChessServer(PhonePlugin plugin, Path data) {
      this(plugin, data, new Leaders(plugin, data));
   }

   ChessServer(PhonePlugin plugin, Path data, Leaders leaders) {
      this.plugin = plugin;
      this.leaders = leaders;
      this.folder = data.resolve("chess");
   }

   /** Only the recipient's mutual, unblocked friends can appear in reconnect notifications. */
   JsonArray invitations(UUID me) {
      JsonArray invites = new JsonArray();
      for (UUID who : plugin.store().person(me).friends) {
         JsonObject req = new JsonObject(); req.addProperty("chat", who.toString());
         JsonObject response = request(me, req);
         if (response.has("chess")) {
            JsonObject board = response.getAsJsonObject("chess");
            if (board.get("state").getAsString().equals("invited") && board.get("black").getAsString().equals(me.toString())) {
               JsonObject invite = new JsonObject(); invite.addProperty("chat", who.toString());
               invite.addProperty("name", plugin.store().name(who)); invites.add(invite);
            }
         }
         if (invites.size() >= 16) break;
      }
      return invites;
   }

   synchronized JsonObject request(UUID me, JsonObject request) {
      JsonObject reply = new JsonObject();
      try {
         UUID who = UUID.fromString(request.get("chat").getAsString());
         if (me.equals(who) || !plugin.store().knows(who)) return error("Chess is for friends only.");
         Store.Person mine = plugin.store().person(me), theirs = plugin.store().person(who);
         if (mine.blocked.contains(who) || theirs.blocked.contains(me)
            || !mine.friends.contains(who) || !theirs.friends.contains(me)) return error("Chess is for friends only.");
         Path file = file(me, who);
         Game game = load(file);
         if (game != null && !(game.white.equals(me.toString()) && game.black.equals(who.toString())
            || game.black.equals(me.toString()) && game.white.equals(who.toString()))) return error("Chess could not be loaded or saved.");
         count(file, game);
         String action = request.has("action") ? request.get("action").getAsString() : "view";
         if (!action.equals("view")) {
            long revision = game == null ? 0 : game.revision;
            if (!request.has("revision") || request.get("revision").getAsLong() != revision) return error("The chess board changed. Try again.");
            if (action.equals("invite")) {
               if (game != null && (game.state.equals("invited") || game.state.equals("playing"))) return error("A chess game is already open.");
               game = new Game();
               game.leaderId = UUID.randomUUID().toString();
               game.white = me.toString(); game.black = who.toString(); game.revision = revision;
               game.state = "invited"; game.position = new ChessPosition();
               game.history.add(game.position.key());
            } else {
               if (game == null) return error("This chess game is gone.");
               boolean white = game.white.equals(me.toString());
               if (game.state.equals("invited")) {
                  switch (action) {
                     case "accept":
                        if (white) return error("Wait for your friend to accept.");
                        game.state = "playing"; break;
                     case "decline": game.state = "declined"; break;
                     default: return error("Accept the chess invitation first.");
                  }
               } else if (game.state.equals("playing")) {
                  switch (action) {
                     case "move":
                        if (game.position.white != white) return error("Wait for your turn.");
                        String move = request.get("from").getAsString() + request.get("to").getAsString()
                           + (request.has("promotion") ? request.get("promotion").getAsString() : "");
                        if (move.length() > 5 || !game.position.legal().contains(move)) return error("That chess move is not legal.");
                        game.position = game.position.move(move);
                        if (game.position.half == 0) game.history.clear();
                        game.history.add(game.position.key());
                        // An offer remains available until the recipient moves or explicitly declines.
                        if (!game.offer.equals(me.toString())) game.offer = "";
                        finish(game);
                        break;
                     case "resign":
                        // Nobody wins with pieces that can never mate.
                        game.state = !game.position.canMate(!white) ? "draw-material" : white ? "black-wins-resign" : "white-wins-resign"; break;
                     case "offer": game.offer = me.toString(); break;
                     case "draw":
                        if (game.offer.isEmpty() || game.offer.equals(me.toString())) return error("No draw offer to accept.");
                        game.state = "draw-agreed"; break;
                     case "reject":
                        if (game.offer.isEmpty() || game.offer.equals(me.toString())) return error("No draw offer to accept.");
                        game.offer = ""; break;
                     case "claim":
                        if (game.position.white != white) return error("Wait for your turn.");
                        boolean claim = game.position.half >= 100 || repetitions(game) >= 3;
                        String intended = request.has("from") && request.has("to") ? request.get("from").getAsString()
                           + request.get("to").getAsString() + (request.has("promotion") ? request.get("promotion").getAsString() : "") : "";
                        if (!claim && !intended.isEmpty() && game.position.legal().contains(intended)) {
                           ChessPosition after = game.position.move(intended);
                           String key = after.key();
                           claim = after.half >= 100 || game.history.stream().filter(key::equals).count() >= 2;
                        }
                        if (!claim) return error("A draw cannot be claimed yet.");
                        game.state = "draw-claimed"; break;
                     default: return error("Unknown chess action.");
                  }
               } else return error("This chess game has ended.");
            }
            game.revision++;
            save(file, game);
            count(file, game);
         }
         JsonObject board = view(game);
         board.addProperty("you", me.toString());
         reply.add("chess", board);
         return reply;
      } catch (IOException | RuntimeException e) {
         // Fail closed: damaged games are preserved, never silently overwritten.
         return error("Chess could not be loaded or saved.");
      }
   }

   private void count(Path file, Game game) throws IOException {
      if (game != null && game.leaderId != null && (game.state.startsWith("white-wins-") || game.state.startsWith("black-wins-"))) {
         leaders.win(file.getFileName().toString().replace(".json", ""), game.leaderId,
            UUID.fromString(game.state.startsWith("white-") ? game.white : game.black));
      }
   }

   private static int repetitions(Game game) {
      String key = game.position.key();
      return (int)game.history.stream().filter(key::equals).count();
   }

   private static void finish(Game game) {
      ChessPosition p = game.position;
      if (p.legal().isEmpty()) {
         game.state = p.check(p.white) ? (p.white ? "black-wins-mate" : "white-wins-mate") : "draw-stalemate";
      } else if (p.insufficient()) game.state = "draw-material";
      else if (p.half >= 150) game.state = "draw-75";
      else if (repetitions(game) >= 5) game.state = "draw-fivefold";
   }

   private JsonObject view(Game game) {
      JsonObject view = new JsonObject();
      view.addProperty("state", game == null ? "none" : game.state);
      view.addProperty("revision", game == null ? 0 : game.revision);
      if (game == null) return view;
      view.addProperty("white", game.white); view.addProperty("black", game.black);
      view.addProperty("board", new String(game.position.board));
      view.addProperty("turn", game.position.white ? game.white : game.black);
      view.addProperty("check", game.position.check(game.position.white));
      view.addProperty("offer", game.offer);
      view.addProperty("claim", game.position.half >= 100 || repetitions(game) >= 3);
      JsonArray legal = new JsonArray();
      if (game.state.equals("playing")) game.position.legal().forEach(legal::add);
      view.add("legal", legal);
      return view;
   }

   private Path file(UUID a, UUID b) {
      String first = a.toString(), second = b.toString();
      return folder.resolve(first.compareTo(second) < 0 ? first + "_" + second + ".json" : second + "_" + first + ".json");
   }

   private Game load(Path file) throws IOException {
      if (!Files.exists(file)) return null;
      if (Files.size(file) > 65536) throw new IOException("Chess file too large");
      Game game = GSON.fromJson(Files.readString(file), Game.class);
      if (game == null || game.position == null || game.history == null || game.history.size() > 151
         || game.state == null || game.offer == null || game.revision < 1) throw new IOException("Invalid chess save");
      UUID.fromString(game.white); UUID.fromString(game.black);
      game.position = game.position.copy(); // validates a parsed position
      return game;
   }

   private void save(Path file, Game game) throws IOException {
      Files.createDirectories(folder);
      if (!Files.exists(file)) {
         try (var files = Files.list(folder)) {
            if (files.limit(10001).count() >= 10000) throw new IOException("Chess storage full");
         }
      }
      byte[] bytes = GSON.toJson(game).getBytes(StandardCharsets.UTF_8);
      if (bytes.length > 65536) throw new IOException("Chess save too large");
      Path temp = Files.createTempFile(folder, ".chess-", ".tmp");
      try {
         Files.write(temp, bytes);
         try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally { Files.deleteIfExists(temp); }
   }

   private static JsonObject error(String message) {
      JsonObject error = new JsonObject(); error.addProperty("error", message); return error;
   }

   static final class Game {
      String leaderId;
      String white, black, state, offer = "";
      long revision;
      ChessPosition position;
      List<String> history = new ArrayList<>();
   }
}
