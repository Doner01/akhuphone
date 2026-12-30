package uz.akhu.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** UI samples use the actual server rules, including both one- and two-square pawn moves. */
public final class ChessFixtures {
   private ChessFixtures() { }

   public static JsonObject start(boolean black) {
      ChessPosition p = new ChessPosition();
      if (black) p = p.move("e2e4");
      return view(p, black);
   }

   public static JsonObject promotion() {
      return promotion(false);
   }

   public static JsonObject promotion(boolean black) {
      if (!black) return view(new ChessPosition("K...............................................P..............k", true, 0, -1, 0, 1), false);
      char[] pieces = new char[64]; java.util.Arrays.fill(pieces, '.');
      pieces[7] = 'K'; pieces[63] = 'k'; pieces[8] = 'p';
      return view(new ChessPosition(new String(pieces), false, 0, -1, 0, 1), true);
   }

   private static JsonObject view(ChessPosition p, boolean black) {
      JsonObject board = new JsonObject();
      board.addProperty("state", "playing"); board.addProperty("you", "me");
      board.addProperty("white", black ? "p1" : "me"); board.addProperty("black", black ? "me" : "p1");
      board.addProperty("turn", "me"); board.addProperty("revision", 2);
      board.addProperty("board", new String(p.board)); board.addProperty("offer", "");
      JsonArray legal = new JsonArray(); p.legal().forEach(legal::add); board.add("legal", legal);
      return board;
   }
}
