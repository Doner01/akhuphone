package uz.akhu.phone.mod.ui;

import com.google.gson.*;
import java.awt.*;
import java.util.List;

/** Ten server records, plus the player's place when it is below the ten. */
final class LeaderPages {
   static final List<String> GAMES = List.of("snake", "blocks", "bee", "slime", "mines", "breaker", "2048", "chess");
   static final String[] NAMES = {"Snake", "Blocks", "Flappy Bee", "Slime Jump", "Creeper Mines", "Brick Breaker", "2048", "Chess"};
   private final Phone phone;
   LeaderPages(Phone phone) { this.phone = phone; }
   void draw(Graphics2D g) {
      String game = phone.page.arg();
      if (!GAMES.contains(game)) game = "snake";
      String selected = game;
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      phone.title(g, LeaderWords.t("Leaderboard"), Ui.PAPER);
      for (int i = 0; i < GAMES.size(); i++) {
         String id = GAMES.get(i);
         double x = 20 + i * 63, y = 145;
         if (id.equals(game)) Ui.raise(g, Ui.round(x, y, 59, 65, 16), Ui.SOFT, 2);
         int hot = phone.hot("leader-" + id, x, y, 59, 65, () -> phone.click(() -> phone.go("leaders", id, "fade")));
         if (id.equals("chess")) {
            Graphics2D piece = (Graphics2D)g.create(); piece.translate(x + 29.5, y + 32); piece.scale(.55, .55);
            ChessArt.piece(piece, 'N', 0, 0); piece.dispose();
         } else phone.games.picture(g, id, x + 29.5, y + 32, 44);
         if (hot > 0) phone.tip("leader-" + id, id.equals("chess") ? ChessWords.t("Chess") : Words.of(NAMES[i]), x + 29.5, y + 65);
      }
      int at = GAMES.indexOf(game);
      Ui.text(g, game.equals("chess") ? ChessWords.t("Chess") : Words.of(NAMES[at]), 28, 246, 2, 26, Ui.INK, 0);
      Ui.text(g, LeaderWords.t(game.equals("mines") ? "Fastest time" : game.equals("chess") ? "Wins" : "Best scores"), 28, 277, 0, 19, Ui.GREY, 0);
      String problem = phone.host.leaderProblem();
      String json = problem == null ? phone.host.leaders(selected) : "";
      if (problem != null) { message(g, Words.of(problem)); phone.foot(g, Ui.PAPER); return; }
      JsonObject state;
      try { state = JsonParser.parseString(json.isEmpty() ? "{}" : json).getAsJsonObject(); }
      catch (RuntimeException e) { state = new JsonObject(); }
      if (!state.has("leaders")) message(g, LeaderWords.t("Loading records…"));
      else {
         JsonArray rows = state.getAsJsonArray("leaders");
         if (rows.isEmpty()) message(g, LeaderWords.t("No records yet."));
         for (int i = 0; i < rows.size() && i < 10; i++) row(g, rows.get(i).getAsJsonObject(), game, 299 + i * 50);
         if (state.has("own")) {
            JsonObject own = state.getAsJsonObject("own");
            if (own.get("place").getAsInt() > 10) row(g, own, game, 823);
         } else Ui.text(g, Ui.fit(LeaderWords.t("No record of yours yet."), 0, 19, 468), 270, 850, 0, 19, Ui.GREY, 1);
      }
      phone.foot(g, Ui.PAPER);
      phone.wake(1000);
   }
   private void message(Graphics2D g, String message) {
      Ui.text(g, Ui.fit(message, 0, 22, 460), 270, 416, 0, 22, Ui.GREY, 1);
   }
   private void row(Graphics2D g, JsonObject row, String game, double y) {
      boolean mine = row.has("mine") && row.get("mine").getAsBoolean();
      Ui.raise(g, Ui.round(20, y, 500, 34, 16), mine ? Ui.SOFT : Color.WHITE, 2);
      String name = row.get("name").getAsString(), id = row.get("id").getAsString();
      Ui.text(g, String.valueOf(row.get("place").getAsInt()), 54, y + 24, 1, 18, Ui.GREY, 2);
      Ui.face(g, phone.host.head(id), name, 66, y + 3, 28);
      Ui.text(g, Ui.fit(name, 1, 18, mine ? 190 : 236), 106, y + 24, 1, 18, Ui.INK, 0);
      if (mine) Ui.text(g, LeaderWords.t("You"), 344, y + 24, 1, 16, Ui.BLUE, 2);
      long score = row.get("score").getAsLong();
      String text = game.equals("mines") ? "%d:%02d".formatted(score / 60, score % 60) : String.valueOf(score);
      Ui.text(g, text, 508, y + 24, 1, 18, Ui.INK, 2);
   }
}
