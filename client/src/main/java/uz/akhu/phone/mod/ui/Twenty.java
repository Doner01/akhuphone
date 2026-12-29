package uz.akhu.phone.mod.ui;

import java.util.Random;
import java.util.stream.IntStream;

/** The game 2048, without its looks. */
final class Twenty {
   private final Random random;
   private final int[] cells;
   private int score;

   Twenty(Random random) {
      this(random, new int[16]);
      this.spawn();
      this.spawn();
   }

   Twenty(Random random, int[] cells) {
      this.random = random;
      this.cells = cells;
   }

   int at(int x, int y) {
      return this.cells[x + y * 4];
   }

   int score() {
      return this.score;
   }

   /** Pushes everything to one side. Returns whether anything moved. */
   boolean move(int dx, int dy) {
      boolean moved = false;

      for (int line = 0; line < 4; line++) {
         int[] place = new int[4];
         for (int i = 0; i < 4; i++) {
            int along = dx + dy > 0 ? 3 - i : i;
            place[i] = dx != 0 ? along + line * 4 : line + along * 4;
         }

         int[] now = IntStream.of(place).map(p -> this.cells[p]).filter(v -> v != 0).toArray();
         int[] next = new int[4];
         int n = 0;
         for (int i = 0; i < now.length; i++) {
            if (i + 1 < now.length && now[i] == now[i + 1]) {
               next[n++] = now[i] * 2;
               this.score += now[i] * 2;
               i++;
            } else {
               next[n++] = now[i];
            }
         }

         for (int i = 0; i < 4; i++) {
            moved |= this.cells[place[i]] != next[i];
            this.cells[place[i]] = next[i];
         }
      }

      if (moved) {
         this.spawn();
      }

      return moved;
   }

   boolean over() {
      for (int i = 0; i < 16; i++) {
         if (this.cells[i] == 0 || i % 4 < 3 && this.cells[i] == this.cells[i + 1] || i < 12 && this.cells[i] == this.cells[i + 4]) {
            return false;
         }
      }

      return true;
   }

   private void spawn() {
      int[] free = IntStream.range(0, 16).filter(i -> this.cells[i] == 0).toArray();
      if (free.length > 0) {
         this.cells[free[this.random.nextInt(free.length)]] = this.random.nextInt(10) == 0 ? 4 : 2;
      }
   }
}
