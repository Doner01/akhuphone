package uz.akhu.phone.mod.ui;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Random;

/** The game with the falling blocks, without its looks. */
final class Blocks {
   static final int W = 10;
   static final int H = 20;
   static final int[][] SHAPES = new int[][]{
      {-1, 0, 0, 0, 1, 0, 2, 0}, {0, 0, 1, 0, 0, 1, 1, 1}, {-1, 0, 0, 0, 1, 0, 0, 1}, {-1, 0, 0, 0, 1, 0, 1, 1}, {-1, 0, 0, 0, 1, 0, -1, 1}, {-1, 0, 0, 0, 0, 1, 1, 1}, {0, 0, 1, 0, -1, 1, 0, 1}
   };
   private static final int[] POINTS = new int[]{0, 100, 300, 500, 800};
   private final Random random;
   private final int[] cells = new int[W * H];
   private final Deque<Integer> coming = new ArrayDeque<>();
   private int[] shape;
   private int kind;
   private int x;
   private int y;
   private int score;
   private int lines;
   private int kept = -1;
   private boolean swapped;
   private int[] gone = new int[0];
   private boolean over;

   Blocks(Random random) {
      this.random = random;
      this.enter(this.draw());
   }

   /** Every seven blocks have all the shapes in them, so none stays away for long. */
   private int draw() {
      while (this.coming.size() < SHAPES.length + 1) {
         int[] bag = new int[]{0, 1, 2, 3, 4, 5, 6};
         for (int i = bag.length - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            int held = bag[i];
            bag[i] = bag[j];
            bag[j] = held;
         }

         Arrays.stream(bag).forEach(this.coming::add);
      }

      return this.coming.poll();
   }

   private void enter(int which) {
      this.kind = which;
      this.shape = SHAPES[which].clone();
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

   boolean side(int dx) {
      if (!this.over && this.fits(this.shape, this.x + dx, this.y)) {
         this.x += dx;
         return true;
      } else {
         return false;
      }
   }

   void turn() {
      if (!this.over && this.kind != 1) {
         int[] turned = new int[8];
         for (int i = 0; i < 8; i += 2) {
            turned[i] = -this.shape[i + 1];
            turned[i + 1] = this.shape[i];
         }

         // Next to a wall or on the ground the block moves aside to make room.
         for (int[] aside : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, -1}, {1, -1}, {-1, -1}, {2, 0}, {-2, 0}}) {
            if (this.fits(turned, this.x + aside[0], this.y + aside[1])) {
               this.shape = turned;
               this.x += aside[0];
               this.y += aside[1];
               return;
            }
         }
      }
   }

   /** Puts the block away for later, once for each block. */
   void keep() {
      if (!this.over && !this.swapped) {
         int back = this.kept;
         this.kept = this.kind;
         this.enter(back < 0 ? this.draw() : back);
         this.swapped = true;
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

   /** All the way down at once. */
   void drop() {
      if (!this.over) {
         int far = this.ghost() - this.y;
         this.y += far;
         this.score += far * 2;
         this.land();
      }
   }

   /** The row in which the block would land. */
   int ghost() {
      int to = this.y;
      while (this.fits(this.shape, this.x, to + 1)) {
         to++;
      }

      return to;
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

      int[] full = java.util.stream.IntStream.range(0, H).filter(row -> Arrays.stream(this.cells, row * W, row * W + W).allMatch(c -> c != 0)).toArray();
      for (int row : full) {
         System.arraycopy(this.cells, 0, this.cells, W, row * W);
         Arrays.fill(this.cells, 0, W, 0);
      }

      this.score += POINTS[full.length] * this.level();
      this.lines += full.length;
      this.gone = full;
      this.swapped = false;
      this.enter(this.draw());
   }

   /** The rows that went away with the last block. Asking takes them, so each is shown once. */
   int[] gone() {
      int[] rows = this.gone;
      this.gone = new int[0];
      return rows;
   }

   /** The places of the falling block: x, y, x, y and so on. */
   int[] piece(int row) {
      int[] all = new int[8];
      for (int i = 0; i < 8; i += 2) {
         all[i] = this.x + this.shape[i];
         all[i + 1] = row + this.shape[i + 1];
      }

      return all;
   }

   /** What lies at this place: 0 for nothing, else the kind of the block, from 1. */
   int at(int cx, int cy) {
      return this.cells[cx + cy * W];
   }

   int row() {
      return this.y;
   }

   int kind() {
      return this.kind;
   }

   int next() {
      return this.coming.isEmpty() ? this.kind : this.coming.peek();
   }

   /** The kind that was put away, or -1. */
   int kept() {
      return this.kept;
   }

   int score() {
      return this.score;
   }

   int lines() {
      return this.lines;
   }

   int level() {
      return this.lines / 10 + 1;
   }

   boolean over() {
      return this.over;
   }

   /** Milliseconds for one place down. Faster with every level. */
   long pace() {
      return Math.max(70L, Math.round(720.0 * Math.pow(0.82, this.level() - 1)));
   }
}
