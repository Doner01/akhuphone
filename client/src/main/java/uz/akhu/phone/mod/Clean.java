package uz.akhu.phone.mod;

/** Takes the steady noise, like a fan, out of a voice. It learns the noise from the quietest moments of every pitch. */
final class Clean {
   private static final int HOP = Codec.FRAME / 2;
   private static final int SIZE = 1024;
   private static final int BINS = SIZE / 2 + 1;
   /** What stays of the noise. Without any the voice sounds like a robot. */
   private static final double REST = 0.1;
   private static final double[] WINDOW = new double[Codec.FRAME];
   private final double[] in = new double[Codec.FRAME];
   private final double[] out = new double[Codec.FRAME];
   private final double[] re = new double[SIZE];
   private final double[] im = new double[SIZE];
   private final double[] power = new double[BINS];
   private final double[] noise = new double[BINS];
   private final double[] gain = new double[BINS];
   private int seen;
   private static final double[] COS = new double[SIZE / 2];
   private static final double[] SIN = new double[SIZE / 2];

   static {
      for (int i = 0; i < SIZE / 2; i++) {
         COS[i] = Math.cos(2.0 * Math.PI * i / SIZE);
         SIN[i] = Math.sin(2.0 * Math.PI * i / SIZE);
      }

      for (int i = 0; i < WINDOW.length; i++) {
         WINDOW[i] = Math.sin(Math.PI * (i + 0.5) / WINDOW.length);
      }
   }

   /** Cleans a frame in place. The sound comes out 10 milliseconds later. */
   void clean(short[] frame) {
      for (int half = 0; half < frame.length; half += HOP) {
         System.arraycopy(this.in, HOP, this.in, 0, HOP);
         for (int i = 0; i < HOP; i++) {
            this.in[HOP + i] = frame[half + i];
         }

         this.step();
         for (int i = 0; i < HOP; i++) {
            frame[half + i] = (short)Math.clamp(Math.round(this.out[i]), -32768, 32767);
         }
      }
   }

   private void step() {
      for (int i = 0; i < SIZE; i++) {
         this.re[i] = i < WINDOW.length ? this.in[i] * WINDOW[i] : 0.0;
         this.im[i] = 0.0;
      }

      turn(this.re, this.im, false);
      this.seen++;
      for (int k = 0; k < BINS; k++) {
         double now = this.re[k] * this.re[k] + this.im[k] * this.im[k];
         this.power[k] = this.seen == 1 ? now : this.power[k] * 0.8 + now * 0.2;
         // Down at once, up only about 3 decibels a second, so a voice is not taken for noise.
         this.noise[k] = this.seen < 10 ? Math.max(this.power[k], 1.0) : Math.max(1.0, Math.min(this.power[k], this.noise[k] * 1.007));
         double want = k * Codec.RATE / SIZE < 80 ? 0.0 : Math.max(REST, 1.0 - 4.0 * this.noise[k] / Math.max(1.0, Math.max(now, this.power[k])));
         this.gain[k] += (want - this.gain[k]) * (want > this.gain[k] ? 0.7 : 0.3);
         this.re[k] *= this.gain[k];
         this.im[k] *= this.gain[k];
         if (k > 0 && k < SIZE / 2) {
            this.re[SIZE - k] = this.re[k];
            this.im[SIZE - k] = -this.im[k];
         }
      }

      turn(this.re, this.im, true);
      System.arraycopy(this.out, HOP, this.out, 0, HOP);
      java.util.Arrays.fill(this.out, HOP, this.out.length, 0.0);
      for (int i = 0; i < this.out.length; i++) {
         this.out[i] += this.re[i] * WINDOW[i];
      }
   }

   /** The fast Fourier transform. */
   private static void turn(double[] re, double[] im, boolean back) {
      int n = re.length;
      for (int i = 1, j = 0; i < n; i++) {
         int bit = n >> 1;
         for (; (j & bit) != 0; bit >>= 1) {
            j ^= bit;
         }

         j ^= bit;
         if (i < j) {
            double a = re[i];
            re[i] = re[j];
            re[j] = a;
            a = im[i];
            im[i] = im[j];
            im[j] = a;
         }
      }

      for (int len = 2; len <= n; len <<= 1) {
         for (int k = 0; k < len / 2; k++) {
            double c = COS[k * (n / len)];
            double s = (back ? 1.0 : -1.0) * SIN[k * (n / len)];
            for (int i = k; i < n; i += len) {
               int j = i + len / 2;
               double a = re[j] * c - im[j] * s;
               double b = re[j] * s + im[j] * c;
               re[j] = re[i] - a;
               im[j] = im[i] - b;
               re[i] += a;
               im[i] += b;
            }
         }
      }

      if (back) {
         for (int i = 0; i < n; i++) {
            re[i] /= n;
            im[i] /= n;
         }
      }
   }
}
