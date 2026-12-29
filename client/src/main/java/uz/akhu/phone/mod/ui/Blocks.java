package uz.akhu.phone.mod.ui;

import java.util.Arrays;
import java.util.Random;

/** The game with the falling blocks, without its looks. */
final class Blocks {
   static final int W = 10;
   static final int H = 18;
   private static final int[][] SHAPES = new int[][]{
      {-1, 0, 0, 0, 1, 0, 2, 0}, {0, 0, 1, 0, 0, 1, 1, 1}, {-1, 0, 0, 0, 1, 0, 0, 1}, {-1, 0, 0, 0, 1, 0, 1, 1}, {-1, 0, 0, 0, 1, 0, -1, 1}, {-1, 0, 0, 0, 0, 1, 1, 1}, {0, 0, 1, 0, -1, 1, 0, 1}
   };
   private static final int[] POINTS = new int[]{0, 10, 30, 60, 100};
   private final Random random;
   private final int[] cells = new int[W * H];
   private int[] shape;
   private int kind;
   private int x;
   private int y;
   private int score;
   private int lines;
   private boolean over;

   Blocks(Random random) {
      this.random = random;
      this.next();
   }

   private void next() {
      this.kind = this.random.nextInt(SHAPES.length);
      this.shape = SHAPES[this.kind].clone();
      this.x = W / 2 - 1;
      this.y = 0;
      this.over = !this.fits(this.shape, this.x, this.y);
   }

   private boolean fits(int[] shape, int x, int y) {
      for (int i = 0; i < 8; i += 2) {
         int cx = x + shape[i];
         int cy = y + shape[i + 1];
         if (cx < 0 || cx >= W || cy >= H || cy >= 0 && this.cells[cx + cy * W] != 0) {
            return false;
         }
      }

      return true;
   }

   void side(int dx) {
      if (!this.over && this.fits(this.shape, this.x + dx, this.y)) {
         this.x += dx;
      }
   }

   void turn() {
      if (!this.over && this.kind != 1) {
         int[] turned = new int[8];
         for (int i = 0; i < 8; i += 2) {
            turned[i] = -this.shape[i + 1];
            turned[i + 1] = this.shape[i];
         }

         // Next to a wall the block moves aside to make room.
         for (int aside : new int[]{0, 1, -1, 2, -2}) {
            if (this.fits(turned, this.x + aside, this.y)) {
               this.shape = turned;
               this.x += aside;
               return;
            }
         }
      }
   }

   /** One place down. Returns false when the block has landed. */
   boolean fall() {
      if (this.over) {
         return false;
      } else if (this.fits(this.shape, this.x, this.y + 1)) {
         this.y++;
         return true;
      } else {
         this.land();
         return false;
      }
   }

   private void land() {
      for (int i = 0; i < 8; i += 2) {
         int cy = this.y + this.shape[i + 1];
         if (cy < 0) {
            this.over = true;
            return;
         }

         this.cells[this.x + this.shape[i] + cy * W] = this.kind + 1;
      }

      int full = 0;
      for (int row = H - 1; row >= 0; row--) {
         int from = row * W;
         if (Arrays.stream(this.cells, from, from + W).allMatch(c -> c != 0)) {
            System.arraycopy(this.cells, 0, this.cells, W, from);
            Arrays.fill(this.cells, 0, W, 0);
            full++;
            row++;
         }
      }

      this.lines += full;
      this.score += POINTS[full];
      this.next();
   }

   /** What is at this place: 0 for nothing, else the kind of the block, from 1. */
   int at(int cx, int cy) {
      for (int i = 0; i < 8; i += 2) {
         if (this.x + this.shape[i] == cx && this.y + this.shape[i + 1] == cy) {
            return this.kind + 1;
         }
      }

      return this.cells[cx + cy * W];
   }

   int score() {
      return this.score;
   }

   boolean over() {
      return this.over;
   }

   /** Milliseconds for one place down. Faster with every ten lines. */
   long pace() {
      return Math.max(110L, 620L - this.lines / 10 * 70L);
   }
}
