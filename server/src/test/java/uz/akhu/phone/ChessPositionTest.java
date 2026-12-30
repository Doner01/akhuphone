package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ChessPositionTest {
   static ChessPosition fen(String fen) {
      String[] parts = fen.split(" ");
      StringBuilder board = new StringBuilder();
      String[] ranks = parts[0].split("/");
      for (int r = 7; r >= 0; r--) for (char c : ranks[r].toCharArray()) {
         if (Character.isDigit(c)) board.append(".".repeat(c - '0')); else board.append(c);
      }
      int rights = 0;
      if (parts[2].contains("K")) rights |= 1;
      if (parts[2].contains("Q")) rights |= 2;
      if (parts[2].contains("k")) rights |= 4;
      if (parts[2].contains("q")) rights |= 8;
      return new ChessPosition(board.toString(), parts[1].equals("w"), rights,
         ChessPosition.square(parts[3]), Integer.parseInt(parts[4]), Integer.parseInt(parts[5]));
   }

   private long perft(ChessPosition p, int depth) {
      if (depth == 1) return p.legal().size();
      long count = 0;
      for (String move : p.legal()) count += perft(p.move(move), depth - 1);
      return count;
   }

   @Test void standardPerftPositionsCoverPinsChecksCastlingAndCaptures() {
      ChessPosition p = new ChessPosition();
      assertEquals(20, perft(p, 1));
      assertEquals(400, perft(p, 2));
      assertEquals(8902, perft(p, 3));
      ChessPosition kiwipete = fen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
      assertEquals(48, perft(kiwipete, 1));
      assertEquals(2039, perft(kiwipete, 2));
      ChessPosition ep = fen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1");
      assertEquals(14, perft(ep, 1));
      assertEquals(191, perft(ep, 2));
   }

   @Test void castlingRequiresRightsRookEmptyPathAndUnattackedTransit() {
      ChessPosition p = fen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
      assertTrue(p.legal().contains("e1g1")); assertTrue(p.legal().contains("e1c1"));
      ChessPosition shortCastle = p.move("e1g1");
      assertEquals('K', shortCastle.board[6]); assertEquals('R', shortCastle.board[5]);
      assertEquals('.', shortCastle.board[7]); assertEquals(0, shortCastle.rights & 3);
      assertFalse(fen("r3k2r/8/8/8/8/5r2/8/R3K2R w KQkq - 0 1").legal().contains("e1g1"));
      assertFalse(fen("r3k2r/8/8/8/8/8/8/R3K2R w - - 0 1").legal().contains("e1g1"));
      assertFalse(fen("4k3/8/8/8/8/8/8/4K3 w K - 0 1").legal().contains("e1g1"));
      ChessPosition captured = p.move("a1a8");
      assertEquals(0, captured.rights & 8);
      assertFalse(captured.legal().contains("e8c8"));
   }

   @Test void enPassantExpiresAndCannotExposeOwnKing() {
      ChessPosition p = new ChessPosition().move("e2e4").move("a7a6").move("e4e5").move("d7d5");
      assertTrue(p.legal().contains("e5d6"));
      ChessPosition capture = p.move("e5d6");
      assertEquals('.', capture.board[ChessPosition.square("d5")]);
      assertEquals('P', capture.board[ChessPosition.square("d6")]);
      assertFalse(p.move("a2a3").move("a6a5").legal().contains("e5d6"));
      ChessPosition pinned = fen("k3r3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
      assertFalse(pinned.legal().contains("e5d6"));
      assertEquals(fen("k3r3/8/8/3pP3/8/8/8/4K3 w - - 0 1").key(), pinned.key());
   }

   @Test void allFourPromotionsAndNoKingCaptureOrAdjacentKings() {
      ChessPosition p = fen("7k/P7/8/8/8/8/8/7K w - - 0 1");
      for (String piece : new String[]{"q", "r", "b", "n"}) {
         assertTrue(p.legal().contains("a7a8" + piece));
         assertEquals(Character.toUpperCase(piece.charAt(0)), p.move("a7a8" + piece).board[56]);
      }
      assertFalse(p.legal().contains("a7a8"));
      assertFalse(fen("8/8/8/8/8/4k3/8/4K3 w - - 0 1").legal().contains("e1e2"));
      assertFalse(fen("7k/8/8/8/8/8/8/K6R w - - 0 1").legal().contains("h1h8"));
   }

   @Test void mateStalemateAndConservativeDeadMaterial() {
      ChessPosition p = new ChessPosition().move("f2f3").move("e7e5").move("g2g4").move("d8h4");
      assertTrue(p.check(true)); assertTrue(p.legal().isEmpty());
      ChessPosition stalemate = fen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
      assertFalse(stalemate.check(false)); assertTrue(stalemate.legal().isEmpty());
      assertTrue(fen("7k/8/8/8/8/8/8/K7 w - - 0 1").insufficient());
      assertTrue(fen("7k/8/8/8/8/8/8/KN6 w - - 0 1").insufficient());
      assertTrue(fen("7k/8/8/8/8/8/5b2/K1B5 w - - 0 1").insufficient());
      assertFalse(fen("7k/8/8/8/8/8/8/KNN5 w - - 0 1").insufficient());
      assertFalse(new ChessPosition().insufficient());
   }

   @Test void knowsWhichSideCouldEverMate() {
      Object[][] all = {
         {"7k/8/8/8/8/8/8/KR6 w - - 0 1", true, false}, {"7k/8/8/8/8/8/8/KN6 w - - 0 1", false, false}, {"7k/8/8/8/8/8/8/KB6 w - - 0 1", false, false},
         {"7k/7p/8/8/8/8/8/KN6 w - - 0 1", true, true}, {"6qk/8/8/8/8/8/8/KN6 w - - 0 1", false, true}, {"6rk/8/8/8/8/8/8/KN6 w - - 0 1", true, true},
         {"6rk/8/8/8/8/8/8/KB6 w - - 0 1", false, true}, {"6nk/8/8/8/8/8/8/KB6 w - - 0 1", true, true}, {"7k/8/8/8/8/8/8/KNN5 w - - 0 1", true, false},
         {"7k/8/8/8/8/8/8/KBB5 w - - 0 1", true, false}, {"7k/8/8/8/8/8/P7/K7 w - - 0 1", true, false}
      };
      for (Object[] one : all) {
         ChessPosition p = fen((String)one[0]);
         assertEquals(one[1], p.canMate(true), "white " + one[0]);
         assertEquals(one[2], p.canMate(false), "black " + one[0]);
      }
   }
}
