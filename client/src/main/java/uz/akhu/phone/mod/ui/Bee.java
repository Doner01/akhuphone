package uz.akhu.phone.mod.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Flappy Bee, without its looks. Lengths are parts of the screen, times are seconds. */
final class Bee {
   static final double X = 165.0;
   static final double R = 19.0;
   static final double GROUND = 850.0;
   static final double WIDE = 84.0;
   private static final double EACH = 290.0;
   private final Random random;
   private final List<double[]> logs = new ArrayList<>();
   private double y = 430.0;
   private double speed;
   private double far;
   private int score;
   private boolean over;

   Bee(Random random) {
      this.random = random;
      this.logs.add(this.log(700.0));
   }

   /** x, the middle of the gap, its height, and 1 once the bee is through. */
   private double[] log(double x) {
      double gap = Math.max(168.0, 226.0 - this.score * 1.6);
      // The next gap is never so far up or down that nobody could get there in time.
      double before = this.logs.isEmpty() ? 430.0 : this.logs.getLast()[1];
      double middle = Math.clamp(before + (this.random.nextDouble() - 0.5) * 320.0, 260.0, 680.0);
      return new double[]{x, middle, gap, 0.0};
   }

   void flap() {
      if (!this.over) {
         this.speed = -470.0;
      }
   }

   /** Returns whether the bee has just come through a gap. */
   boolean step(double t) {
      this.speed = Math.min(760.0, this.speed + 1500.0 * t);
      this.y += this.speed * t;
      if (this.over) {
         this.y = Math.min(this.y, GROUND - R);
         return false;
      }

      double pace = Math.min(290.0, 200.0 + this.score * 2.0) * t;
      this.far += pace;
      boolean through = false;
      for (double[] log : this.logs) {
         log[0] -= pace;
         if (log[3] == 0.0 && log[0] + WIDE < X) {
            log[3] = 1.0;
            this.score++;
            through = true;
         }

         // The bee is round, so its corners are not counted.
         double nearX = Math.clamp(X, log[0], log[0] + WIDE);
         double low = log[1] + log[2] / 2.0;
         double high = log[1] - log[2] / 2.0;
         if (Math.hypot(X - nearX, Math.max(0.0, this.y - high)) < R || Math.hypot(X - nearX, Math.max(0.0, low - this.y)) < R) {
            this.over = true;
         }
      }

      this.logs.removeIf(log -> log[0] < -WIDE - 20.0);
      if (this.logs.isEmpty() || this.logs.getLast()[0] < 620.0 - EACH + 40.0) {
         this.logs.add(this.log(this.logs.isEmpty() ? 620.0 : this.logs.getLast()[0] + EACH));
      }

      if (this.y > GROUND - R) {
         this.over = true;
      }

      if (this.y < 40.0) {
         this.y = 40.0;
         this.speed = Math.max(0.0, this.speed);
      }

      return through;
   }

   List<double[]> logs() {
      return this.logs;
   }

   double y() {
      return this.y;
   }

   double speed() {
      return this.speed;
   }

   double far() {
      return this.far;
   }

   int score() {
      return this.score;
   }

   boolean over() {
      return this.over;
   }
}
