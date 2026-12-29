package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.Random;
import org.junit.jupiter.api.Test;

class FiltersTest {
   private static BufferedImage picture() {
      BufferedImage image = new BufferedImage(48, 85, BufferedImage.TYPE_INT_RGB);
      Random random = new Random(1L);
      for (int i = 0; i < 48 * 85; i++) {
         image.setRGB(i % 48, i / 48, random.nextInt(0x1000000));
      }

      return image;
   }

   private static double bright(BufferedImage image) {
      double sum = 0.0;
      for (int p : Pictures.pixels(image)) {
         sum += (p >> 16 & 255) + (p >> 8 & 255) + (p & 255);
      }

      return sum / Pictures.pixels(image).length;
   }

   @Test
   void blackAndWhiteHasNoColours() {
      for (int p : Pictures.pixels(Filters.apply(picture(), "mono"))) {
         assertEquals(p & 255, p >> 8 & 255);
         assertEquals(p & 255, p >> 16 & 255);
      }
   }

   @Test
   void nightIsBrighterAndNothingOverflows() {
      assertTrue(bright(Filters.apply(picture(), "night")) > bright(picture()) + 30.0);
      for (String filter : new String[]{"vivid", "warm", "cold", "sepia", "mono", "night"}) {
         for (int p : Pictures.pixels(Filters.apply(picture(), filter))) {
            assertEquals(0, p >>> 24, filter);
         }

         assertFalse(java.util.Arrays.equals(Pictures.pixels(picture()), Pictures.pixels(Filters.apply(picture(), filter))), filter);
      }
   }

   @Test
   void unknownFiltersChangeNothing() {
      assertArrayEquals(Pictures.pixels(picture()), Pictures.pixels(Filters.apply(picture(), "none")));
      assertArrayEquals(Pictures.pixels(picture()), Pictures.pixels(Filters.apply(picture(), "???")));
   }
}
