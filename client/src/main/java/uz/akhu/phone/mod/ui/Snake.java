package uz.akhu.phone.mod.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** The game Snake, without its looks. Places are x + y * W. */
final class Snake {
   static final int W = 18;
   static final int H = 22;
   private final Random random;
   private final Deque<Integer> body = new ArrayDeque<>();
   private final Deque<int[]> turns = new ArrayDeque<>();
   private int dx = 1;
   private int dy;
   private int food;
   private int score;
   private boolean over;

   Snake(Random random) {
      this.random = random;
      for (int i = 0; i < 3; i++) {
         this.body.addFirst(4 + i + H / 2 * W);
      }

      this.feed();
   }

   Iterable<Integer> body() {
      return this.body;
   }

   int head() {
      return this.body.getFirst();
   }

   int food() {
      return this.food;
   }

   int score() {
      return this.score;
   }

   boolean over() {
      return this.over;
   }

   /** Two quick turns are both kept, one for each step. Turning straight back is not possible. */
   void turn(int x, int y) {
      int[] from = this.turns.isEmpty() ? new int[]{this.dx, this.dy} : this.turns.getLast();
      if (this.turns.size() < 2 && from[0] * x + from[1] * y == 0) {
         this.turns.add(new int[]{x, y});
      }
   }

   void step() {
      if (!this.over) {
         int[] turn = this.turns.poll();
         if (turn != null) {
            this.dx = turn[0];
            this.dy = turn[1];
         }

         int x = this.head() % W + this.dx;
         int y = this.head() / W + this.dy;
         int to = x + y * W;
         boolean eats = to == this.food;
         boolean out = x < 0 || y < 0 || x >= W || y >= H;
         // The tail moves away in the same step, so its place is free unless the snake grows.
         if (out || this.body.contains(to) && (eats || to != this.body.getLast())) {
            this.over = true;
         } else {
            if (!eats) {
               this.body.removeLast();
            }

            this.body.addFirst(to);
            if (eats) {
               this.score++;
               this.feed();
            }
         }
      }
   }

   private void feed() {
      int free = W * H - this.body.size();
      if (free == 0) {
         this.over = true;
      } else {
         int nth = this.random.nextInt(free);
         for (int i = 0; i < W * H; i++) {
            if (!this.body.contains(i) && nth-- == 0) {
               this.food = i;
               return;
            }
         }
      }
   }
}
