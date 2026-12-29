package uz.akhu.phone.mod.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** Creeper Mines, without its looks. The first click is always safe. */
final class Mines {
   static final int W = 9;
   static final int H = 11;
   static final int CREEPERS = 14;
   private final Random random;
   private final boolean[] creeper = new boolean[W * H];
   private final boolean[] open = new boolean[W * H];
   private final boolean[] flag = new boolean[W * H];
   private boolean laid;
   private boolean lost;
   private int opened;

   Mines(Random random) {
      this.random = random;
   }

   private void lay(int first) {
      this.laid = true;
      for (int left = CREEPERS; left > 0;) {
         int at = this.random.nextInt(W * H);
         if (!this.creeper[at] && (Math.abs(at % W - first % W) > 1 || Math.abs(at / W - first / W) > 1)) {
            this.creeper[at] = true;
            left--;
         }
      }
   }

   private static int[] around(int at) {
      int[] all = new int[8];
      int n = 0;
      for (int dy = -1; dy <= 1; dy++) {
         for (int dx = -1; dx <= 1; dx++) {
            int x = at % W + dx;
            int y = at / W + dy;
            if ((dx != 0 || dy != 0) && x >= 0 && y >= 0 && x < W && y < H) {
               all[n++] = x + y * W;
            }
         }
      }

      return java.util.Arrays.copyOf(all, n);
   }

   /** Opens a place. On an open number with all its flags it opens the rest around it. */
   void open(int at) {
      if (this.over() || this.flag[at]) {
         return;
      }

      if (!this.laid) {
         this.lay(at);
      }

      if (this.open[at]) {
         int flags = 0;
         for (int n : around(at)) {
            flags += this.flag[n] ? 1 : 0;
         }

         if (flags == this.near(at)) {
            for (int n : around(at)) {
               if (!this.open[n] && !this.flag[n]) {
                  this.dig(n);
               }
            }
         }
      } else {
         this.dig(at);
      }
   }

   private void dig(int from) {
      if (this.creeper[from]) {
         this.lost = true;
         return;
      }

      Deque<Integer> todo = new ArrayDeque<>();
      todo.add(from);
      while (!todo.isEmpty()) {
         int at = todo.poll();
         if (!this.open[at] && !this.flag[at]) {
            this.open[at] = true;
            this.opened++;
            if (this.near(at) == 0) {
               for (int n : around(at)) {
                  todo.add(n);
               }
            }
         }
      }
   }

   void flag(int at) {
      if (!this.over() && !this.open[at]) {
         this.flag[at] = !this.flag[at];
      }
   }

   int near(int at) {
      int near = 0;
      for (int n : around(at)) {
         near += this.creeper[n] ? 1 : 0;
      }

      return near;
   }

   boolean isOpen(int at) {
      return this.open[at];
   }

   boolean flagged(int at) {
      return this.flag[at];
   }

   boolean creeper(int at) {
      return this.creeper[at];
   }

   int flags() {
      int n = 0;
      for (boolean f : this.flag) {
         n += f ? 1 : 0;
      }

      return n;
   }

   boolean started() {
      return this.laid;
   }

   boolean lost() {
      return this.lost;
   }

   boolean won() {
      return !this.lost && this.opened == W * H - CREEPERS;
   }

   boolean over() {
      return this.lost || this.won();
   }
}
