package uz.akhu.phone.mod.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** The game Snake, without its looks. Places are x + y * W. */
final class Snake {
   static final int W = 13;
   static final int H = 17;
   /** Every fifth apple brings a golden one that stays only for a while. */
   private static final int GOLD_STEPS = 45;
   private final Random random;
   private final Deque<Integer> body = new ArrayDeque<>();
   private final Deque<int[]> turns = new ArrayDeque<>();
   private int dx = 1;
   private int dy;
   private int food;
   private int gold = -1;
   private int goldLeft;
   private int eaten;
   private int score;
   private int left;
   private boolean ate;
   private boolean over;

   Snake(Random random) {
      this.random = random;
      for (int i = 0; i < 3; i++) {
         this.body.addFirst(2 + i + H / 2 * W);
      }

      this.left = this.body.getLast();
      this.food = this.free();
   }

   Iterable<Integer> body() {
      return this.body;
   }

   int length() {
      return this.body.size();
   }

   int head() {
      return this.body.getFirst();
   }

   /** The place the tail has just left, so the way there can be drawn. */
   int left() {
      return this.left;
   }

   int food() {
      return this.food;
   }

   /** The golden apple, or -1. */
   int gold() {
      return this.gold;
   }

   double goldLeft() {
      return this.goldLeft / (double)GOLD_STEPS;
   }

   int[] way() {
      return new int[]{this.dx, this.dy};
   }

   int score() {
      return this.score;
   }

   boolean ate() {
      return this.ate;
   }

   boolean over() {
      return this.over;
   }

   /** Milliseconds for one step. Faster with every apple. */
   long pace() {
      return Math.max(82L, 165L - this.eaten * 2L);
   }

   /** Two quick turns are both kept, one for each step. Turning straight back is not possible. */
   void turn(int x, int y) {
      int[] from = this.turns.isEmpty() ? new int[]{this.dx, this.dy} : this.turns.getLast();
      if (this.turns.size() < 2 && from[0] * x + from[1] * y == 0) {
         this.turns.add(new int[]{x, y});
      }
   }

   void step() {
      if (this.over) {
         return;
      }

      int[] turn = this.turns.poll();
      if (turn != null) {
         this.dx = turn[0];
         this.dy = turn[1];
      }

      int x = this.head() % W + this.dx;
      int y = this.head() / W + this.dy;
      int to = x + y * W;
      boolean out = x < 0 || y < 0 || x >= W || y >= H;
      boolean apple = !out && to == this.food;
      boolean golden = !out && to == this.gold;
      this.ate = apple || golden;
      // The tail moves away in the same step, so its place is free unless the snake grows.
      if (out || this.body.contains(to) && (this.ate || to != this.body.getLast())) {
         this.ate = false;
         this.over = true;
         return;
      }

      this.left = this.body.getLast();
      if (!this.ate) {
         this.body.removeLast();
      }

      this.body.addFirst(to);
      if (this.gold >= 0 && (golden || --this.goldLeft <= 0)) {
         this.gold = -1;
      }

      if (golden) {
         this.score += 5;
      }

      if (apple) {
         this.score++;
         this.eaten++;
         this.food = this.free();
         if (this.eaten % 5 == 0 && this.food >= 0) {
            this.gold = this.free();
            this.goldLeft = GOLD_STEPS;
         }
      }

      this.over = this.food < 0;
   }

   /** Some empty place, or -1 when the snake fills everything. */
   private int free() {
      int[] free = java.util.stream.IntStream.range(0, W * H).filter(i -> !this.body.contains(i) && i != this.food && i != this.gold).toArray();
      return free.length == 0 ? -1 : free[this.random.nextInt(free.length)];
   }
}
