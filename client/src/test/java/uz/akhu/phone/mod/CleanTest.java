package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class CleanTest {
   private static double rms(short[] sound) {
      double sum = 0.0;
      for (short s : sound) sum += s * s;
      return Math.sqrt(sum / sound.length);
   }

   /** Seconds of fan noise, with a "voice" that comes in words, through the cleaner. Gives the loudness of the last second. */
   private static double after(double noise, double voice, boolean clean) {
      Random random = new Random(7);
      Clean cleaner = new Clean();
      double total = 0.0;
      int counted = 0;
      for (int f = 0; f < 300; f++) {
         short[] frame = new short[Codec.FRAME];
         boolean word = f % 25 < 15;
         for (int i = 0; i < frame.length; i++) {
            double t = (f * Codec.FRAME + i) / (double)Codec.RATE;
            double v = 0.0;
            for (int h = 1; word && h < 12; h++) v += Math.sin(2 * Math.PI * 140 * h * t) / h;
            frame[i] = (short)(random.nextGaussian() * noise + v * voice);
         }
         if (clean) cleaner.clean(frame);
         if (f >= 250 && f % 25 > 2 && f % 25 < 14) {
            total += rms(frame);
            counted++;
         }
      }
      return total / counted;
   }

   @Test void takesOutAFanButKeepsAVoice() {
      double fan = after(300, 0, true);
      assertTrue(fan < after(300, 0, false) / 3, "fan left: " + fan);
      double voice = after(0, 3000, false);
      assertEquals(1.0, after(0, 3000, true) / voice, 0.15, "a clean voice stays");
      assertEquals(1.0, after(300, 3000, true) / voice, 0.2, "a voice over a fan stays");
   }

   @Test void louderNeverCrackles() {
      short[] sound = {0, 1000, -1000, 20000, -20000, Short.MAX_VALUE, Short.MIN_VALUE};
      Codec.louder(sound, 2.0);
      assertEquals(2000, sound[1]);
      assertEquals(-2000, sound[2]);
      assertTrue(sound[3] > 22000 && sound[4] == -sound[3]);
      assertTrue(sound[5] >= sound[3] && sound[6] <= sound[4]);
      Codec.louder(sound, 0.0);
      assertEquals(0, sound[5]);
   }

   @Test void gateHoldsTheEndOfAWord() {
      Codec.Gate gate = new Codec.Gate();
      assertFalse(gate.open(0.4, 0.5));
      assertTrue(gate.open(0.6, 0.5));
      assertTrue(gate.open(0.0, 0.5));
      for (int i = 0; i < 30; i++) gate.open(0.0, 0.5);
      assertFalse(gate.open(0.0, 0.5));
      assertEquals(0.0, Codec.heard(new short[960]));
      short[] old = new short[960];
      java.util.Arrays.fill(old, (short)180);
      assertEquals(0.5, Codec.heard(old), 0.001);
   }
}
