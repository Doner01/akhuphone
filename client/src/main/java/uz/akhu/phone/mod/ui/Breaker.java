package uz.akhu.phone.mod.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Brick Breaker, without its looks. Lengths are parts of the screen, times are seconds. */
final class Breaker {
   static final int W = 8;
   static final int H = 7;
   static final double LEFT = 22.0;
   static final double TOP = 200.0;
   static final double WIDE = 62.0;
   static final double HIGH = 32.0;
   static final double FLOOR = 846.0;
   static final double R = 9.0;
   private static final double CEILING = 150.0;
   private final Random random;
   /** How many hits each brick still takes, and which colour it has. */
   private final int[] hits = new int[W * H];
   private final int[] kinds = new int[W * H];
   private final List<double[]> balls = new ArrayList<>();
   private final List<double[]> gifts = new ArrayList<>();
   private final List<double[]> broken = new ArrayList<>();
   private double x = 270.0;
   private double wideLeft;
   private boolean held = true;
   private int lives = 3;
   private int level = 1;
   private int score;

   Breaker(Random random) {
      this.random = random;
      this.build();
   }

   private void build() {
      for (int i = 0; i < W * H; i++) {
         int bx = i % W;
         int by = i / W;
         boolean there = switch (this.level % 4) {
            case 1 -> by < 5;
            case 2 -> (bx + by) % 2 == 0 || by == 0;
            case 3 -> Math.abs(bx - 3.5) + Math.abs(by - 3.0) < 5.0;
            default -> bx % 3 != 1 || by % 3 == 0;
         };
         this.kinds[i] = by;
         this.hits[i] = there ? (by == 0 && this.level > 1 || this.random.nextInt(100) < this.level * 4 ? 2 : 1) : 0;
      }

      this.balls.clear();
      this.gifts.clear();
      this.balls.add(new double[]{this.x, FLOOR - R, 0.0, 0.0});
      this.held = true;
   }

   double paddle() {
      return this.wideLeft > 0.0 ? 170.0 : 112.0;
   }

   private double pace() {
      return Math.min(760.0, 500.0 + this.level * 25.0);
   }

   /** Lets the ball go. */
   void shoot() {
      if (this.held && this.lives > 0) {
         double a = (this.random.nextDouble() - 0.5) * 0.9;
         this.balls.getFirst()[2] = Math.sin(a) * this.pace();
         this.balls.getFirst()[3] = -Math.cos(a) * this.pace();
         this.held = false;
      }
   }

   /** Returns 'b' for a broken brick, 'g' for a gift, 'l' for a lost ball, 'w' for a new level, or 0. */
   char step(double t, int way, double aim) {
      if (this.lives <= 0) {
         return 0;
      }

      double half = this.paddle() / 2.0;
      this.x = Math.clamp(aim >= 0.0 ? aim : this.x + way * 620.0 * t, 10.0 + half, 530.0 - half);
      this.wideLeft = Math.max(0.0, this.wideLeft - t);
      char what = 0;
      if (this.held) {
         this.balls.getFirst()[0] = this.x;
         return 0;
      }

      for (double[] b : this.balls) {
         // A small step for each direction, so the ball cannot jump into a brick.
         b[0] += b[2] * t;
         if (this.knock(b)) {
            b[0] -= b[2] * t;
            b[2] = -b[2];
            what = 'b';
         }

         b[1] += b[3] * t;
         if (this.knock(b)) {
            b[1] -= b[3] * t;
            b[3] = -b[3];
            what = 'b';
         }

         if (b[0] < 8.0 + R && b[2] < 0.0 || b[0] > 532.0 - R && b[2] > 0.0) {
            b[2] = -b[2];
         }

         if (b[1] < CEILING + R && b[3] < 0.0) {
            b[3] = -b[3];
         }

         if (b[3] > 0.0 && b[1] > FLOOR - R && b[1] < FLOOR + 16.0 && Math.abs(b[0] - this.x) < half + R) {
            double a = Math.clamp((b[0] - this.x) / half, -1.0, 1.0) * 1.05;
            b[2] = Math.sin(a) * this.pace();
            b[3] = -Math.cos(a) * this.pace();
         }
      }

      this.balls.removeIf(b -> b[1] > 930.0);
      for (double[] gift : this.gifts) {
         gift[1] += 210.0 * t;
         if (gift[1] > FLOOR - 14.0 && gift[1] < FLOOR + 24.0 && Math.abs(gift[0] - this.x) < half + 16.0) {
            gift[1] = 2000.0;
            this.take((int)gift[2]);
            what = 'g';
         }
      }

      this.gifts.removeIf(gift -> gift[1] > 940.0);
      if (this.balls.isEmpty()) {
         this.lives--;
         this.gifts.clear();
         this.balls.add(new double[]{this.x, FLOOR - R, 0.0, 0.0});
         this.held = true;
         return 'l';
      }

      if (java.util.Arrays.stream(this.hits).allMatch(h -> h == 0)) {
         this.level++;
         this.score += 200;
         this.build();
         return 'w';
      }

      return what;
   }

   private boolean knock(double[] b) {
      for (int i = 0; i < W * H; i++) {
         if (this.hits[i] > 0) {
            double bx = LEFT + i % W * WIDE;
            double by = TOP + i / W * HIGH;
            if (Math.hypot(b[0] - Math.clamp(b[0], bx + 2.0, bx + WIDE - 2.0), b[1] - Math.clamp(b[1], by + 2.0, by + HIGH - 2.0)) < R) {
               if (--this.hits[i] == 0) {
                  this.score += 10 * this.level;
                  this.broken.add(new double[]{bx + WIDE / 2.0, by + HIGH / 2.0, this.kinds[i]});
                  if (this.random.nextInt(100) < 14) {
                     int dice = this.random.nextInt(10);
                     this.gifts.add(new double[]{bx + WIDE / 2.0, by + HIGH / 2.0, dice < 5 ? 0 : (dice < 9 ? 1 : 2)});
                  }
               }

               return true;
            }
         }
      }

      return false;
   }

   private void take(int gift) {
      if (gift == 0) {
         this.wideLeft = 14.0;
      } else if (gift == 1) {
         for (double[] b : List.copyOf(this.balls)) {
            if (this.balls.size() < 9) {
               this.balls.add(new double[]{b[0], b[1], -b[2], b[3]});
               this.balls.add(new double[]{b[0], b[1], b[3] * 0.5, -Math.abs(b[3]) * 0.86});
            }
         }
      } else {
         this.lives = Math.min(5, this.lives + 1);
      }
   }

   int hits(int i) {
      return this.hits[i];
   }

   int kind(int i) {
      return this.kinds[i];
   }

   List<double[]> balls() {
      return this.balls;
   }

   List<double[]> gifts() {
      return this.gifts;
   }

   /** The middle and colour of the bricks broken since the last call. */
   List<double[]> broken() {
      List<double[]> all = List.copyOf(this.broken);
      this.broken.clear();
      return all;
   }

   double x() {
      return this.x;
   }

   boolean held() {
      return this.held;
   }

   int lives() {
      return this.lives;
   }

   int level() {
      return this.level;
   }

   int score() {
      return this.score;
   }

   boolean over() {
      return this.lives <= 0;
   }
}
