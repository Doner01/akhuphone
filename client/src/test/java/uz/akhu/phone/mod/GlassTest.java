package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class GlassTest {
   /** In walk mode a third of the phone was once below the screen. */
   @Test
   void theWholePhoneIsOnTheScreen() {
      Glass glass = new Glass(new Film(data -> {}));
      for (int[] window : new int[][]{{960, 540}, {640, 360}, {427, 240}, {840, 360}, {640, 480}, {640, 512}, {480, 480}, {400, 700}}) {
         for (boolean walks : new boolean[]{false, true}) {
            for (boolean lies : new boolean[]{false, true}) {
               double[] edge = glass.place(window[0], window[1], walks, lies);
               String where = window[0] + "x" + window[1] + (walks ? " walking" : "") + (lies ? " on its side" : "") + " " + java.util.Arrays.toString(edge);
               assertTrue(edge[0] >= 0.0 && edge[1] >= 0.0 && edge[2] <= 1.0 && edge[3] <= 1.0, where);
               assertTrue(edge[3] - edge[1] > 0.2, where);
            }
         }
      }
   }

   @Test
   void theCrosshairStaysFreeWhileWalking() {
      double[] edge = new Glass(new Film(data -> {})).place(960, 540, true, false);
      assertTrue(edge[0] > 0.6, java.util.Arrays.toString(edge));
   }
}
