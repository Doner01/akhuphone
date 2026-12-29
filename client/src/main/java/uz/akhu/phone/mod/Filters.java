package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;

/** The filters of the camera. They work on the live picture too, so each colour is looked up in a table. */
final class Filters {
   private static final int[] NIGHT = curve(v -> 255.0 * Math.pow(v / 255.0, 0.5));
   private static final int[] MORE = curve(v -> v * 1.12 + 6.0);
   private static final int[] LESS = curve(v -> v * 0.84);

   private Filters() {
   }

   private static int[] curve(java.util.function.DoubleUnaryOperator f) {
      int[] table = new int[256];
      for (int i = 0; i < 256; i++) {
         table[i] = (int)Math.clamp(Math.round(f.applyAsDouble(i)), 0L, 255L);
      }

      return table;
   }

   private static int limit(int v) {
      return v < 0 ? 0 : Math.min(v, 255);
   }

   /** Changes the picture itself and returns it. An unknown filter changes nothing. */
   static BufferedImage apply(BufferedImage image, String filter) {
      if (filter.equals("none") || image.getType() != BufferedImage.TYPE_INT_RGB) {
         return image;
      }

      int[] pixels = Pictures.pixels(image);
      switch (filter) {
         case "mono" -> {
            for (int i = 0; i < pixels.length; i++) {
               int grey = grey(pixels[i]);
               pixels[i] = grey << 16 | grey << 8 | grey;
            }
         }
         case "sepia" -> {
            for (int i = 0; i < pixels.length; i++) {
               int grey = grey(pixels[i]);
               pixels[i] = limit(grey + 38) << 16 | limit(grey + 10) << 8 | limit(grey - 26);
            }
         }
         case "warm" -> mix(pixels, MORE, null, LESS);
         case "cold" -> mix(pixels, LESS, null, MORE);
         case "night" -> mix(pixels, NIGHT, NIGHT, NIGHT);
         case "vivid" -> {
            for (int i = 0; i < pixels.length; i++) {
               int p = pixels[i];
               int grey = grey(p);
               int r = p >> 16 & 255;
               int g = p >> 8 & 255;
               int b = p & 255;
               pixels[i] = limit(r + (r - grey) * 3 / 5) << 16 | limit(g + (g - grey) * 3 / 5) << 8 | limit(b + (b - grey) * 3 / 5);
            }
         }
         default -> {
         }
      }

      return image;
   }

   private static int grey(int p) {
      return ((p >> 16 & 255) * 77 + (p >> 8 & 255) * 150 + (p & 255) * 29) >> 8;
   }

   private static void mix(int[] pixels, int[] red, int[] green, int[] blue) {
      for (int i = 0; i < pixels.length; i++) {
         int p = pixels[i];
         int g = p >> 8 & 255;
         pixels[i] = red[p >> 16 & 255] << 16 | (green == null ? g : green[g]) << 8 | blue[p & 255];
      }
   }
}
