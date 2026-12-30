package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.awt.Rectangle;
import org.junit.jupiter.api.Test;

class ChessLayoutTest {
   @Test void coordinateInkHasEightPixelsOfClearanceFromTheFrameShadowAndPhoneEdge() {
      try {
         Ui.block = true;
         for (boolean dark : new boolean[]{false, true}) for (boolean white : new boolean[]{false, true}) {
            for (int width : new int[]{270, 1080}) {
               Ui.night = dark;
               BufferedImage frame = new BufferedImage(width, width * 16 / 9, BufferedImage.TYPE_INT_ARGB);
               BufferedImage labels = new BufferedImage(width, width * 16 / 9, BufferedImage.TYPE_INT_ARGB);
               Graphics2D g = Ui.page(frame); ChessArt.board(g); g.dispose();
               g = Ui.page(labels); ChessLayout.coordinates(g, white); g.dispose();
               int[] left = new int[frame.getHeight()], bottom = new int[width];
               Arrays.fill(left, width); Arrays.fill(bottom, -1);
               for (int y = 0; y < frame.getHeight(); y++) for (int x = 0; x < width; x++) {
                  if ((frame.getRGB(x, y) >>> 24) > 20) {
                     left[y] = Math.min(left[y], x); bottom[x] = Math.max(bottom[x], y);
                  }
               }
               int gap = (int)Math.ceil(8 * width / 540.0), pixels = 0;
               for (int y = 0; y < labels.getHeight(); y++) for (int x = 0; x < width; x++) {
                  if ((labels.getRGB(x, y) >>> 24) <= 20) continue;
                  pixels++;
                  assertTrue(x >= gap && width - x - 1 >= gap && y >= gap && labels.getHeight() - y - 1 >= gap, "coordinate touches phone edge");
                  boolean beside = left[y] < width && x < left[y] && left[y] - x - 1 >= gap;
                  boolean below = bottom[x] >= 0 && y > bottom[x] && y - bottom[x] - 1 >= gap;
                  assertTrue(beside || below, "coordinate touches frame/shadow at " + x + "," + y + " width=" + width);
               }
               assertTrue(pixels > 20, "the test must measure real rendered glyphs");
            }
         }
      } finally { Ui.night = false; Ui.block = false; }
   }

   @Test void actualGlyphCentresMatchEveryRowAndColumnAtBothSizesAndOrientations() {
      try {
         Ui.block = true;
         for (boolean white : new boolean[]{false, true}) for (int width : new int[]{270, 1080}) {
            double scale = width / 540.0;
            BufferedImage image = new BufferedImage(width, width * 16 / 9, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = Ui.page(image); ChessLayout.coordinates(g, white); g.dispose();
            for (int i = 0; i < 8; i++) {
               Rectangle rank = ink(image, 0, (int)(ChessLayout.y(i) * scale),
                  (int)(ChessLayout.FRAME_X * scale), (int)(ChessLayout.CELL * scale));
               Rectangle file = ink(image, (int)(ChessLayout.x(i) * scale), (int)((ChessLayout.BOARD_Y + ChessLayout.CELL * 8) * scale),
                  (int)(ChessLayout.CELL * scale), (int)(60 * scale));
               assertEquals(ChessLayout.RANK_X, rank.getCenterX() / scale, 1.5);
               assertEquals(ChessLayout.centerY(i), rank.getCenterY() / scale, 1.5);
               assertEquals(ChessLayout.centerX(i), file.getCenterX() / scale, 1.5);
               assertEquals(ChessLayout.FILE_Y, file.getCenterY() / scale, 1.5);
            }
         }
      } finally { Ui.block = false; }
   }

   private Rectangle ink(BufferedImage image, int x, int y, int w, int h) {
      int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
      for (int yy = y; yy < y + h; yy++) for (int xx = x; xx < x + w; xx++) {
         if ((image.getRGB(xx, yy) >>> 24) > 20) {
            left = Math.min(left, xx); top = Math.min(top, yy); right = Math.max(right, xx); bottom = Math.max(bottom, yy);
         }
      }
      assertTrue(right >= left && bottom >= top, "a coordinate disappeared");
      return new Rectangle(left, top, right - left + 1, bottom - top + 1);
   }
}
