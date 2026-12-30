package uz.akhu.phone.mod.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** Friend chess using only the server's legal moves. Pieces are vectors, never missing font glyphs. */
final class ChessPages {
   private static final String INITIAL = "RNBQKBNRPPPPPPPP................................pppppppprnbqkbnr";
   private final Phone phone;
   private final ChessArt.Scene scene = new ChessArt.Scene();
   private String chat = "", selected = "", promotionTo = "";
   private long revision = -1, resignUntil;
   private boolean claiming;
   private JsonObject state = new JsonObject();
   private List<String> legal = List.of();

   ChessPages(Phone phone) { this.phone = phone; }

   void draw(Graphics2D g) {
      String current = phone.page.arg();
      if (!current.equals(chat)) { chat = current; selected = ""; promotionTo = ""; revision = -1; resignUntil = 0; claiming = false; }
      String json = phone.host.chess(chat);
      boolean available = !json.isEmpty();
      try { state = available ? JsonParser.parseString(json).getAsJsonObject() : new JsonObject(); }
      catch (RuntimeException e) { state = new JsonObject(); }
      long next = state.has("revision") ? state.get("revision").getAsLong() : -1;
      if (revision != next) { selected = ""; promotionTo = ""; resignUntil = 0; revision = next; claiming = false; }
      String status = text("state"), you = text("you");
      boolean mine = !you.isEmpty() && text("turn").equals(you);
      boolean white = !state.has("white") || text("white").equals(you);
      legal = new ArrayList<>();
      if (state.has("legal") && state.get("legal") instanceof JsonArray moves) {
         moves.forEach(move -> legal.add(move.getAsString()));
      }
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      phone.title(g, ChessWords.t("Chess"), Ui.PAPER, Ui.INK);
      label(g, phone.who(chat)[0], 163, 25, Ui.INK);
      String headline = !available ? "Join an updated server to play." : !state.has("state") ? "Loading chess…"
         : status.equals("none") ? "Invite a friend to play."
         : status.equals("invited") ? (white ? "Waiting for your friend." : "Your friend invited you.")
         : status.equals("playing") ? (mine ? "Your turn" : "Friend's turn")
         : status.startsWith("draw-") ? "Draw"
         : status.equals("declined") ? "Invitation declined"
         : (status.startsWith(white ? "white-" : "black-") ? "You won" : "Your friend won");
      label(g, ChessWords.t(headline) + (status.equals("playing") && flag("check") ? " · " + ChessWords.t("Check") : ""), 202, 24, Ui.BLUE);
      if (claiming) label(g, ChessWords.t("Choose a move to claim draw."), 224, 18, Ui.GREY);
      String board = text("board");
      if (board.length() != 64) board = INITIAL;
      boolean playable = available && status.equals("playing") && mine && promotionTo.isEmpty();
      scene.draw(g, board, white, selected, legal);
      for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
         int file = white ? col : 7 - col, rank = white ? 7 - row : row;
         String square = "" + (char)('a' + file) + (char)('1' + rank);
         double x = ChessLayout.x(col), y = ChessLayout.y(row);
         if (playable) phone.hot("chess-" + square, x, y, ChessLayout.CELL, ChessLayout.CELL, () -> phone.click(() -> choose(square)));
      }
      ChessLayout.coordinates(g, white);
      if (!promotionTo.isEmpty()) {
         label(g, ChessWords.t("Choose a promotion"), ChessLayout.PROMPT_Y, 22, Ui.INK);
         String[] names = {"Queen", "Rook", "Bishop", "Knight"}, pieces = {"q", "r", "b", "n"};
         for (int i = 0; i < 4; i++) {
            String p = pieces[i];
            action(g, "promote-" + p, names[i], ChessLayout.FRAME_X + i * (ChessLayout.PROMOTION_WIDTH + ChessLayout.GAP),
               ChessLayout.PROMOTION_Y, ChessLayout.PROMOTION_WIDTH, () -> move(p));
         }
      } else if (available && status.equals("none")) {
         action(g, "chess-invite", "Invite", ChessLayout.FRAME_X, ChessLayout.ACTIONS_Y, ChessLayout.FRAME_WIDTH, () -> send("invite"));
      } else if (status.equals("invited")) {
         if (!white) action(g, "chess-accept", "Accept", ChessLayout.FRAME_X, ChessLayout.ACTIONS_Y, ChessLayout.PAIR_WIDTH, () -> send("accept"));
         action(g, "chess-decline", white ? "Cancel" : "Decline", white ? ChessLayout.FRAME_X : ChessLayout.SECOND_X,
            ChessLayout.ACTIONS_Y, white ? ChessLayout.FRAME_WIDTH : ChessLayout.PAIR_WIDTH, () -> send("decline"));
      } else if (status.equals("playing")) {
         boolean offer = !text("offer").isEmpty(), received = offer && !text("offer").equals(you);
         action(g, "chess-resign", phone.now < resignUntil ? "Really resign?" : "Resign", ChessLayout.FRAME_X, ChessLayout.ACTIONS_Y, ChessLayout.PAIR_WIDTH, () -> {
            if (phone.now < resignUntil) send("resign"); else resignUntil = phone.now + 5000;
         });
         action(g, "chess-draw", received ? "Accept draw" : offer ? "Draw offered" : "Offer draw", ChessLayout.SECOND_X, ChessLayout.ACTIONS_Y, ChessLayout.PAIR_WIDTH,
            () -> { if (received) send("draw"); else if (!offer) send("offer"); });
         if (received) action(g, "chess-reject", "No draw", ChessLayout.FRAME_X, ChessLayout.SECONDARY_Y, ChessLayout.FRAME_WIDTH, () -> send("reject"));
         else if (mine) action(g, "chess-claim", flag("claim") ? "Claim draw" : claiming ? "Cancel" : "Claim with move", ChessLayout.FRAME_X, ChessLayout.SECONDARY_Y, ChessLayout.FRAME_WIDTH,
            () -> { if (flag("claim")) send("claim"); else { claiming = !claiming; selected = ""; } });
         else label(g, ChessWords.t("Select a piece, then a marked square."), ChessLayout.SHORT_NOTE_Y, 18, Ui.GREY);
      } else if (available && !status.isEmpty()) {
         String reason = switch (status) {
            case "draw-stalemate" -> "Stalemate"; case "draw-material" -> "Insufficient material";
            case "draw-agreed" -> "By agreement"; case "draw-claimed" -> "Repetition / 50 moves";
            case "draw-fivefold" -> "Fivefold repetition"; case "draw-75" -> "75 moves";
            default -> status.endsWith("mate") ? "Checkmate" : status.endsWith("resign") ? "Resignation" : "";
         };
         label(g, ChessWords.t(reason), ChessLayout.PROMPT_Y, 23, Ui.GREY);
         action(g, "chess-rematch", "Play again", ChessLayout.FRAME_X, ChessLayout.PROMOTION_Y, ChessLayout.FRAME_WIDTH, () -> send("invite"));
      }
      if (!status.equals("playing")) label(g, ChessWords.t("Games are saved on the server."),
         status.equals("none") || status.equals("invited") || status.isEmpty() ? ChessLayout.SHORT_NOTE_Y : ChessLayout.LONG_NOTE_Y, 18, Ui.GREY);
      phone.foot(g, Ui.PAPER);
      phone.wake(1000);
   }

   private String text(String key) { return state.has(key) ? state.get(key).getAsString() : ""; }
   private boolean flag(String key) { return state.has(key) && state.get(key).getAsBoolean(); }
   private void send(String action) { phone.host.chess(chat, action, "", "", ""); }
   private void choose(String square) {
      List<String> moves = legal.stream().filter(move -> move.startsWith(selected + square) && selected.length() == 2).toList();
      if (!moves.isEmpty()) {
         promotionTo = square;
         if (moves.getFirst().length() == 4) move("");
      } else {
         selected = legal.stream().anyMatch(move -> move.startsWith(square)) ? square : "";
      }
   }
   private void move(String promotion) {
      phone.host.chess(chat, claiming ? "claim" : "move", selected, promotionTo, promotion);
      selected = ""; promotionTo = ""; claiming = false;
   }

   private void label(Graphics2D g, String text, double y, double size, Color color) {
      Ui.text(g, Ui.fit(text, 1, size, 484), 270, y, 1, size, color, 1);
   }
   private void action(Graphics2D g, String id, String text, double x, double y, double width, Runnable run) {
      int hot = phone.hot(id, x, y, width, 70, () -> phone.click(run));
      boolean resign = id.equals("chess-resign");
      ChessArt.actionCard(g, x, y, width, hot > 0, resign && phone.now < resignUntil);
      Color ink = ChessArt.actionInk(resign);
      if (id.startsWith("promote-")) {
         Graphics2D small = (Graphics2D)g.create();
         small.translate(x + width / 2, y + 22); small.scale(.55, .55);
         char type = id.charAt(id.length() - 1);
         if (text("white").equals(text("you"))) type = Character.toUpperCase(type);
         ChessArt.piece(small, type, 0, 0); small.dispose();
      } else {
         String icon = resign ? "resign" : id.equals("chess-draw") ? "draw"
            : id.equals("chess-claim") ? (claiming ? "close" : "claim")
            : id.equals("chess-accept") ? "check" : id.equals("chess-rematch") ? "rotate"
            : id.equals("chess-invite") ? "people" : "close";
         ChessArt.actionIcon(g, icon, x + width / 2, y + 22, ink);
      }
      Ui.text(g, Ui.fit(ChessWords.t(text), 1, 18, width - 16), x + width / 2, y + 56, 1, 18, ink, 1);
   }
}
