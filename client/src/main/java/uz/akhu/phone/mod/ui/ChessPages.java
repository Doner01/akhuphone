package uz.akhu.phone.mod.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Friend chess using only the server's legal moves. Pieces are vectors, never missing font glyphs. */
final class ChessPages {
   private static final String INITIAL = "RNBQKBNRPPPPPPPP................................pppppppprnbqkbnr";
   private final Phone phone;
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
      if (claiming) label(g, ChessWords.t("Choose a move to claim draw."), 231, 18, Ui.GREY);
      String board = text("board");
      if (board.length() != 64) board = INITIAL;
      boolean playable = available && status.equals("playing") && mine && promotionTo.isEmpty();
      for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
         int file = white ? col : 7 - col, rank = white ? 7 - row : row;
         int i = file + rank * 8;
         String square = "" + (char)('a' + file) + (char)('1' + rank);
         double x = 30 + col * 60, y = 244 + row * 60;
         Color tile = (file + rank) % 2 == 0 ? new Color(0x6B8B83) : new Color(0xD8E5D9);
         Ui.asIs(() -> Ui.fill(g, new Rectangle2D.Double(x, y, 60, 60), tile));
         if (selected.equals(square)) Ui.asIs(() -> Ui.fill(g, new Rectangle2D.Double(x, y, 60, 60), new Color(0xEBC45A)));
         char piece = board.charAt(i);
         if (piece != '.') piece(g, piece, x + 30, y + 30);
         if (!selected.isEmpty() && legal.stream().anyMatch(move -> move.startsWith(selected + square))) {
            Ui.asIs(() -> Ui.fill(g, Ui.circle(x + 30, y + 30, piece == '.' ? 7 : 24), new Color(28, 70, 130, piece == '.' ? 120 : 65)));
         }
         if (playable) phone.hot("chess-" + square, x, y, 60, 60, () -> phone.click(() -> choose(square)));
      }
      for (int i = 0; i < 8; i++) {
         Ui.text(g, "" + (char)('a' + (white ? i : 7 - i)), 60 + i * 60, 745, 1, 17, Ui.GREY, 1);
         Ui.text(g, "" + (white ? 8 - i : i + 1), 16, 282 + i * 60, 1, 17, Ui.GREY, 1);
      }
      if (!promotionTo.isEmpty()) {
         label(g, ChessWords.t("Choose a promotion"), 784, 22, Ui.INK);
         String[] names = {"Queen", "Rook", "Bishop", "Knight"}, pieces = {"q", "r", "b", "n"};
         for (int i = 0; i < 4; i++) {
            String p = pieces[i];
            action(g, "promote-" + p, names[i], 24 + i * 126, 808, 114, () -> move(p));
         }
      } else if (available && status.equals("none")) {
         action(g, "chess-invite", "Invite", 90, 782, 360, () -> send("invite"));
      } else if (status.equals("invited")) {
         if (!white) action(g, "chess-accept", "Accept", 24, 782, 238, () -> send("accept"));
         action(g, "chess-decline", white ? "Cancel" : "Decline", white ? 90 : 278, 782, white ? 360 : 238, () -> send("decline"));
      } else if (status.equals("playing")) {
         boolean offer = !text("offer").isEmpty(), received = offer && !text("offer").equals(you);
         action(g, "chess-resign", phone.now < resignUntil ? "Really resign?" : "Resign", 24, 772, 238, () -> {
            if (phone.now < resignUntil) send("resign"); else resignUntil = phone.now + 5000;
         });
         action(g, "chess-draw", received ? "Accept draw" : offer ? "Draw offered" : "Offer draw", 278, 772, 238,
            () -> { if (received) send("draw"); else if (!offer) send("offer"); });
         if (received) action(g, "chess-reject", "No draw", 90, 838, 360, () -> send("reject"));
         else if (mine) action(g, "chess-claim", flag("claim") ? "Claim draw" : claiming ? "Cancel" : "Claim with move", 90, 838, 360,
            () -> { if (flag("claim")) send("claim"); else { claiming = !claiming; selected = ""; } });
         else label(g, ChessWords.t("Select a piece, then a marked square."), 875, 18, Ui.GREY);
      } else if (available && !status.isEmpty()) {
         String reason = switch (status) {
            case "draw-stalemate" -> "Stalemate"; case "draw-material" -> "Insufficient material";
            case "draw-agreed" -> "By agreement"; case "draw-claimed" -> "Repetition / 50 moves";
            case "draw-fivefold" -> "Fivefold repetition"; case "draw-75" -> "75 moves";
            default -> status.endsWith("mate") ? "Checkmate" : status.endsWith("resign") ? "Resignation" : "";
         };
         label(g, ChessWords.t(reason), 786, 23, Ui.GREY);
         action(g, "chess-rematch", "Play again", 90, 816, 360, () -> send("invite"));
      }
      if (!status.equals("playing")) label(g, ChessWords.t("Games are saved on the server."), 912, 18, Ui.GREY);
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
      int hot = phone.hot(id, x, y, width, 54, () -> phone.click(run));
      Ui.fill(g, Ui.round(x, y, width, 54, 16), hot > 0 ? Ui.SOFT : Ui.CARD);
      Ui.text(g, Ui.fit(ChessWords.t(text), 1, 21, width - 16), x + width / 2, y + 35, 1, 21, Ui.BLUE, 1);
   }

   /** Deliberately hand-drawn geometry, independent of the selected text font and locale. */
   private static void piece(Graphics2D original, char piece, double x, double y) {
      Graphics2D g = (Graphics2D)original.create();
      try {
         g.translate(x, y); g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         Color fill = Character.isUpperCase(piece) ? new Color(0xFFF4D9) : new Color(0x283747);
         Color edge = Character.isUpperCase(piece) ? new Color(0x39404A) : new Color(0xF2E9D2);
         Path2D p = new Path2D.Double();
         char type = Character.toUpperCase(piece);
         p.moveTo(-17, 21); p.lineTo(17, 21); p.lineTo(15, 15); p.lineTo(10, 12);
         switch (type) {
            case 'P':
               p.lineTo(6, -2); p.curveTo(18, -20, -18, -20, -6, -2); break;
            case 'R':
               p.lineTo(10, -8); p.lineTo(16, -8); p.lineTo(16, -21); p.lineTo(9, -21);
               p.lineTo(9, -15); p.lineTo(3, -15); p.lineTo(3, -21); p.lineTo(-3, -21);
               p.lineTo(-3, -15); p.lineTo(-9, -15); p.lineTo(-9, -21); p.lineTo(-16, -21);
               p.lineTo(-16, -8); p.lineTo(-10, -8); break;
            case 'N':
               p.lineTo(13, -2); p.lineTo(10, -15); p.lineTo(0, -22); p.lineTo(-8, -25);
               p.lineTo(-8, -17); p.lineTo(-19, -5); p.lineTo(-14, 1); p.lineTo(-2, -4);
               p.lineTo(-8, 12); break;
            case 'B':
               p.lineTo(5, 1); p.curveTo(24, -11, 3, -22, 0, -25);
               p.curveTo(-3, -22, -24, -11, -5, 1); break;
            case 'Q':
               p.lineTo(17, -16); p.lineTo(6, -9); p.lineTo(0, -24);
               p.lineTo(-6, -9); p.lineTo(-17, -16); break;
            default:
               p.lineTo(6, -7); p.lineTo(12, -7); p.lineTo(12, -15);
               p.lineTo(4, -15); p.lineTo(4, -25); p.lineTo(-4, -25);
               p.lineTo(-4, -15); p.lineTo(-12, -15); p.lineTo(-12, -7); p.lineTo(-6, -7);
         }
         p.lineTo(-10, 12); p.lineTo(-15, 15); p.closePath();
         g.setColor(fill); g.fill(p); g.setColor(edge); g.draw(p);
         g.drawLine(-11, 15, 11, 15);
         if (type == 'B') g.drawLine(1, -16, 6, -9);
         if (type == 'N') { g.setColor(edge); g.fillOval(0, -14, 3, 3); }
      } finally { g.dispose(); }
   }
}
