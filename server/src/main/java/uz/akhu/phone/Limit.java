package uz.akhu.phone;

final class Limit {
   private final double most;
   private final double perSecond;
   private double left;
   private long at = System.nanoTime();

   Limit(double var1, double var3) {
      this.most = var1;
      this.perSecond = var3;
      this.left = var1;
   }

   synchronized boolean take() {
      long var1 = System.nanoTime();
      this.left = Math.min(this.most, this.left + (var1 - this.at) / 1.0E9 * this.perSecond);
      this.at = var1;
      if (this.left < 1.0) {
         return false;
      } else {
         this.left--;
         return true;
      }
   }
}
