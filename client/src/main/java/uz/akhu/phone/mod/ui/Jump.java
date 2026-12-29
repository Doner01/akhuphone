package uz.akhu.phone.mod.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Slime Jump, without its looks. Heights grow upwards, times are seconds. */
final class Jump {
   static final double WIDE = 92.0;
   static final double R = 24.0;
   private static final double PULL = 1750.0;
   private static final double HOP = 860.0;
   private final Random random;
   private final List<Step> steps = new ArrayList<>();
   private double x = 270.0;
   private double y = 60.0;
   private double speed = HOP;
   private double side;
   private double top = 60.0;
   /** The height at the bottom edge of the screen. */
   private double low;
   private double made;
   private double at = 224.0;
   private boolean over;

   static final class Step {
      final char kind;
      final double y;
      double x;
      double way;
      boolean gone;

      Step(char kind, double x, double y, double way) {
         this.kind = kind;
         this.x = x;
         this.y = y;
         this.way = way;
      }
   }

   Jump(Random random) {
      this.random = random;
      this.steps.add(new Step('g', 270.0 - WIDE / 2.0, 30.0, 0.0));
      this.made = 30.0;
      this.grow();
   }

   private void grow() {
      while (this.made < this.low + 1300.0) {
         double hard = Math.min(1.0, this.made / 12000.0);
         this.made += 62.0 + this.random.nextDouble() * (45.0 + 60.0 * hard);
         // Never further to the side than a jump goes.
         double left = Math.max(12.0, this.at - 230.0);
         double at = this.at = left + this.random.nextDouble() * (Math.min(528.0 - WIDE, this.at + 230.0) - left);
         int dice = this.random.nextInt(100);
         // A spring, one that moves, or the usual grass.
         char kind = dice < 7 ? 's' : (dice < 7 + 45 * hard ? 'm' : 'g');
         this.steps.add(new Step(kind, at, this.made, kind == 'm' ? (this.random.nextBoolean() ? 1 : -1) * (60.0 + 80.0 * hard) : 0.0));
         if (this.random.nextInt(100) < 10 + 20 * hard) {
            // One that breaks is always an extra, never the only way up.
            this.steps.add(new Step('b', (at + 180.0 + this.random.nextDouble() * 160.0) % (528.0 - WIDE), this.made + 28.0, 0.0));
         }
      }
   }

   /** Steers with -1, 0 or 1, or to a place when aim is not negative. Returns what the slime hit, or 0. */
   char step(double t, int way, double aim) {
      double want = aim >= 0.0 ? Math.clamp((aim - this.x) * 9.0, -640.0, 640.0) : way * 430.0;
      this.side += (want - this.side) * Math.min(1.0, t * 12.0);
      this.x += this.side * t;
      this.x = this.x < -R ? 540.0 + R : (this.x > 540.0 + R ? -R : this.x);
      double before = this.y;
      this.speed -= PULL * t;
      this.y += this.speed * t;
      char hit = 0;
      for (Step s : this.steps) {
         s.x += s.way * t;
         if (s.x < 8.0 && s.way < 0.0 || s.x > 532.0 - WIDE && s.way > 0.0) {
            s.way = -s.way;
         }

         if (hit == 0 && !s.gone && this.speed < 0.0 && before >= s.y && this.y <= s.y && this.x > s.x - R * 0.6 && this.x < s.x + WIDE + R * 0.6) {
            hit = s.kind;
            if (s.kind == 'b') {
               s.gone = true;
            } else {
               this.y = s.y;
               this.speed = s.kind == 's' ? HOP * 1.75 : HOP;
            }
         }
      }

      this.top = Math.max(this.top, this.y);
      this.low = Math.max(this.low, this.y - 470.0);
      this.steps.removeIf(s -> s.y < this.low - 60.0);
      this.grow();
      this.over |= this.y < this.low - 60.0;
      return hit;
   }

   List<Step> steps() {
      return this.steps;
   }

   double x() {
      return this.x;
   }

   double y() {
      return this.y;
   }

   double speed() {
      return this.speed;
   }

   double side() {
      return this.side;
   }

   double low() {
      return this.low;
   }

   int score() {
      return (int)((this.top - 60.0) / 10.0);
   }

   boolean over() {
      return this.over;
   }
}
