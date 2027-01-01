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
            for (boolean lies : new boolean[]{false, true}) for (String place : new String[]{"middle", "right", "left"}) {
               double[] edge = glass.place(window[0], window[1], walks, lies, place);
               String where = window[0] + "x" + window[1] + (walks ? " walking" : "") + (lies ? " on its side" : "") + " " + place + " " + java.util.Arrays.toString(edge);
               assertTrue(edge[0] >= 0.0 && edge[1] >= 0.0 && edge[2] <= 1.0 && edge[3] <= 1.0, where);
               assertTrue(edge[3] - edge[1] > 0.2, where);
            }
         }
      }
   }

   /** The small phone of a call covered the chat, which is at the bottom left. */
   @Test
   void theSmallPhoneCanLeaveTheChatFree() {
      Glass glass = new Glass(new Film(data -> {}));
      for (int[] window : new int[][]{{960, 540}, {640, 360}, {523, 292}, {427, 240}, {840, 360}, {640, 480}, {480, 480}, {400, 700}}) {
         double[] left = glass.small(window[0], window[1], false);
         double[] right = glass.small(window[0], window[1], true);
         String where = window[0] + "x" + window[1] + " " + java.util.Arrays.toString(left) + " " + java.util.Arrays.toString(right);
         assertTrue(left[0] >= 0.0 && right[2] <= 1.0 && left[3] <= 1.0 && right[3] <= 1.0, where);
         assertTrue(right[0] > left[0], where);
         assertTrue(window[0] <= window[1] || left[2] < 0.4 && right[0] > 0.6, where);
         assertEquals(left[0], 1.0 - right[2], 0.01, where);
      }
   }

   @Test
   void theCrosshairStaysFreeWhileWalking() {
      double[] edge = new Glass(new Film(data -> {})).place(960, 540, true, false, "middle");
      assertTrue(edge[0] > 0.6, java.util.Arrays.toString(edge));
   }

   /** J did nothing with the phone open. */
   @Test
   void theOpenPhoneGoesToBothSides() {
      Glass glass = new Glass(new Film(data -> {}));
      for (int[] window : new int[][]{{960, 540}, {640, 360}, {427, 240}, {840, 360}, {640, 480}}) {
         double[] left = glass.place(window[0], window[1], false, false, "left");
         double[] middle = glass.place(window[0], window[1], false, false, "middle");
         double[] right = glass.place(window[0], window[1], false, false, "right");
         String where = window[0] + "x" + window[1] + " " + java.util.Arrays.toString(left) + " " + java.util.Arrays.toString(right);
         assertTrue(left[0] < middle[0] && middle[0] < right[0], where);
         assertTrue(left[2] < 0.5 && right[0] > 0.5, where);
         assertEquals(left[0], 1.0 - right[2], 0.01, where);
      }

      double[] walks = glass.place(960, 540, true, false, "left");
      assertTrue(walks[2] < 0.4, java.util.Arrays.toString(walks));
   }

   @Test
   void everyPressMovesThePhone() {
      assertEquals("right", Glass.next("middle", false));
      assertEquals("left", Glass.next("right", false));
      assertEquals("middle", Glass.next("left", false));
      // While walking the phone is at the right unless the player chose the left.
      assertEquals("left", Glass.next("middle", true));
      assertEquals("left", Glass.next("right", true));
      assertEquals("right", Glass.next("left", true));
   }

   /** Only the changed rows are sent, and the picture has to be the same as one that was sent whole. */
   @Test
   void aSmallChangeGivesTheSamePicture() {
      java.util.Random random = new java.util.Random(7);
      for (int[] size : new int[][]{{64, 96}, {61, 97}, {33, 30}}) {
         var image = new java.awt.image.BufferedImage(size[0], size[1], java.awt.image.BufferedImage.TYPE_INT_RGB);
         Glass.Layer parts = new Glass.Layer("parts");
         parts.put(image, true);
         for (int i = 0; i < 200; i++) {
            int y = random.nextInt(size[1]);
            image.setRGB(random.nextInt(size[0]), y, random.nextInt());
            parts.put(image, true);
            assertTrue(parts.top <= y && parts.end > y);
            Glass.Layer whole = new Glass.Layer("whole");
            whole.put(image, true);
            assertEquals(whole.data, parts.data, size[0] + "x" + size[1] + " row " + y);
         }
      }
   }
}
