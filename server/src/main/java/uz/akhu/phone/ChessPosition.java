package uz.akhu.phone;

import java.util.ArrayList;
import java.util.List;

/** Server-only orthodox chess rules. a1 is 0; upper-case pieces are White. */
final class ChessPosition {
   char[] board;
   boolean white;
   int rights, ep, half, full;

   ChessPosition() {
      this("RNBQKBNRPPPPPPPP................................pppppppprnbqkbnr", true, 15, -1, 0, 1);
   }

   ChessPosition(String board, boolean white, int rights, int ep, int half, int full) {
      if (board.length() != 64 || !board.matches("[.PNBRQKpnbrqk]{64}")
         || board.chars().filter(c -> c == 'K').count() != 1
         || board.chars().filter(c -> c == 'k').count() != 1
         || rights < 0 || rights > 15 || ep < -1 || ep >= 64 || half < 0 || full < 1) {
         throw new IllegalArgumentException("Invalid chess position");
      }
      this.board = board.toCharArray(); this.white = white; this.rights = rights;
      this.ep = ep; this.half = half; this.full = full;
   }

   ChessPosition copy() {
      return new ChessPosition(new String(board), white, rights, ep, half, full);
   }

   static String square(int i) { return "" + (char)('a' + i % 8) + (char)('1' + i / 8); }

   static int square(String s) {
      return s != null && s.matches("[a-h][1-8]") ? s.charAt(0) - 'a' + 8 * (s.charAt(1) - '1') : -1;
   }

   private boolean ours(char c) { return c != '.' && Character.isUpperCase(c) == white; }

   List<String> legal() {
      List<String> moves = new ArrayList<>();
      for (int from = 0; from < 64; from++) {
         if (!ours(board[from])) continue;
         for (int to = 0; to < 64; to++) {
            if (!pseudo(from, to)) continue;
            if (Character.toUpperCase(board[from]) == 'P' && (to / 8 == 0 || to / 8 == 7)) {
               for (char p : new char[]{'q', 'r', 'b', 'n'}) addLegal(moves, from, to, p);
            } else addLegal(moves, from, to, '\0');
         }
      }
      return moves;
   }

   private void addLegal(List<String> moves, int from, int to, char promotion) {
      ChessPosition next = copy();
      next.apply(from, to, promotion);
      if (!next.check(white)) moves.add(square(from) + square(to) + (promotion == '\0' ? "" : promotion));
   }

   ChessPosition move(String uci) {
      if (!legal().contains(uci)) throw new IllegalArgumentException("Illegal chess move");
      ChessPosition next = copy();
      next.apply(square(uci.substring(0, 2)), square(uci.substring(2, 4)), uci.length() == 5 ? uci.charAt(4) : '\0');
      return next;
   }

   private boolean pseudo(int from, int to) {
      if (from == to || ours(board[to]) || Character.toUpperCase(board[to]) == 'K') return false;
      int dx = to % 8 - from % 8, dy = to / 8 - from / 8;
      int ax = Math.abs(dx), ay = Math.abs(dy);
      switch (Character.toUpperCase(board[from])) {
         case 'P':
            int step = white ? 1 : -1, start = white ? 1 : 6;
            if (dx == 0 && board[to] == '.') {
               return dy == step || from / 8 == start && dy == 2 * step && board[from + step * 8] == '.';
            }
            return ax == 1 && dy == step && (board[to] != '.' || to == ep
               && board[to - step * 8] == (white ? 'p' : 'P'));
         case 'N': return ax * ay == 2;
         case 'B': return ax == ay && clear(from, to);
         case 'R': return (dx == 0 || dy == 0) && clear(from, to);
         case 'Q': return (dx == 0 || dy == 0 || ax == ay) && clear(from, to);
         case 'K':
            if (Math.max(ax, ay) == 1) return true;
            int home = white ? 4 : 60, mask = white ? 1 : 4;
            if (from != home || dy != 0 || ax != 2 || check(white)) return false;
            boolean king = dx > 0;
            int rook = home + (king ? 3 : -4);
            if ((rights & (king ? mask : mask * 2)) == 0 || board[rook] != (white ? 'R' : 'r')) return false;
            if (!clear(from, rook)) return false;
            // Moving the king off its starting square may uncover an attack on its transit square.
            ChessPosition transit = copy();
            transit.board[from] = '.';
            transit.board[from + (king ? 1 : -1)] = white ? 'K' : 'k';
            return !transit.check(white) && !attacked(to, !white);
         default: return false;
      }
   }

   private boolean clear(int from, int to) {
      int sx = Integer.signum(to % 8 - from % 8), sy = Integer.signum(to / 8 - from / 8);
      for (int i = from + sx + sy * 8; i != to; i += sx + sy * 8) if (board[i] != '.') return false;
      return true;
   }

   boolean check(boolean side) {
      char king = side ? 'K' : 'k';
      for (int i = 0; i < 64; i++) if (board[i] == king) return attacked(i, !side);
      return true;
   }

   private boolean attacked(int to, boolean byWhite) {
      for (int from = 0; from < 64; from++) {
         char c = board[from];
         if (c == '.' || Character.isUpperCase(c) != byWhite || from == to) continue;
         int dx = to % 8 - from % 8, dy = to / 8 - from / 8;
         int ax = Math.abs(dx), ay = Math.abs(dy);
         boolean hit = switch (Character.toUpperCase(c)) {
            case 'P' -> ax == 1 && dy == (byWhite ? 1 : -1);
            case 'N' -> ax * ay == 2;
            case 'K' -> Math.max(ax, ay) == 1;
            case 'B' -> ax == ay && clear(from, to);
            case 'R' -> (dx == 0 || dy == 0) && clear(from, to);
            case 'Q' -> (dx == 0 || dy == 0 || ax == ay) && clear(from, to);
            default -> false;
         };
         if (hit) return true;
      }
      return false;
   }

   private void apply(int from, int to, char promotion) {
      char piece = board[from], captured = board[to];
      boolean pawn = Character.toUpperCase(piece) == 'P';
      if (pawn && to == ep && captured == '.' && from % 8 != to % 8) {
         board[to + (white ? -8 : 8)] = '.';
         captured = white ? 'p' : 'P';
      }
      if (Character.toUpperCase(piece) == 'K') {
         rights &= white ? ~3 : ~12;
         if (Math.abs(to - from) == 2) {
            int rook = to > from ? from + 3 : from - 4;
            board[(from + to) / 2] = board[rook]; board[rook] = '.';
         }
      }
      for (int corner : new int[]{0, 7, 56, 63}) {
         if (from == corner || to == corner) rights &= ~switch (corner) { case 0 -> 2; case 7 -> 1; case 56 -> 8; default -> 4; };
      }
      board[from] = '.';
      board[to] = promotion == '\0' ? piece : (white ? Character.toUpperCase(promotion) : promotion);
      ep = pawn && Math.abs(to - from) == 16 ? (from + to) / 2 : -1;
      half = pawn || captured != '.' ? 0 : half + 1;
      if (!white) full++;
      white = !white;
   }

   /** Repetition compares en passant only if an en passant capture is actually legal. */
   String key() {
      int effectiveEp = -1;
      if (ep >= 0) {
         for (String move : legal()) {
            int from = square(move.substring(0, 2)), to = square(move.substring(2, 4));
            if (to == ep && Character.toUpperCase(board[from]) == 'P' && from % 8 != to % 8) effectiveEp = ep;
         }
      }
      return new String(board) + (white ? "w" : "b") + rights + ":" + effectiveEp;
   }

   /** Whether this side could ever mate with any help of the other one. */
   boolean canMate(boolean side) {
      int mine = 0, knights = 0, bishops = 0, others = 0, blockers = 0, colours = 0;
      for (int i = 0; i < 64; i++) {
         char c = board[i], type = Character.toUpperCase(c);
         if (c == '.' || type == 'K') continue;
         boolean own = Character.isUpperCase(c) == side;
         if (own) mine++;
         if (own && (type == 'P' || type == 'R' || type == 'Q')) return true;
         if (type == 'N') { others++; if (own) knights++; else blockers++; }
         else if (type == 'B') { colours |= 1 << (i % 8 + i / 8) % 2; if (own) bishops++; else blockers++; }
         else if (type == 'P') { others++; blockers++; }
         else if (type == 'R') blockers++;
      }

      if (mine == 0) return false;
      // One knight needs a piece of the other king in the way, and a queen always takes the check away.
      if (knights > 0) return mine > 1 || blockers > 0;
      return bishops > 0 && (colours == 3 || others > 0);
   }

   boolean insufficient() {
      int minors = 0, bishops = 0, colour = -1;
      for (int i = 0; i < 64; i++) {
         switch (Character.toUpperCase(board[i])) {
            case '.', 'K': break;
            case 'N': minors++; break;
            case 'B':
               minors++; bishops++;
               int at = (i % 8 + i / 8) % 2;
               if (colour == -1) colour = at; else if (colour != at) colour = 2;
               break;
            default: return false;
         }
      }
      return minors <= 1 || minors == bishops && colour < 2;
   }
}
