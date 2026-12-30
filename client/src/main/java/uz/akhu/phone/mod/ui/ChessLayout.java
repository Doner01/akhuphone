package uz.akhu.phone.mod.ui;

import java.awt.Graphics2D;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Shared board coordinates, so the artwork, labels and click targets cannot drift apart. */
final class ChessLayout {
   static final int CELL = 56, BOARD_X = 46, BOARD_Y = 248;
   static final int FRAME_X = 38, FRAME_WIDTH = 464;
   static final int SCENE_X = 34, SCENE_Y = 236, SCENE_WIDTH = 472, SCENE_HEIGHT = 480;
   static final int RANK_X = 18, FILE_Y = 730;
   static final int GAP = 16, PAIR_WIDTH = 224, SECOND_X = 278;
   static final int ACTIONS_Y = 760, SECONDARY_Y = 850;
   static final int PROMPT_Y = 778, PROMOTION_Y = 804, PROMOTION_WIDTH = 104;
   static final int SHORT_NOTE_Y = 868, LONG_NOTE_Y = 912;
   private static final Map<String, Rectangle> GLYPHS = new ConcurrentHashMap<>();

   private ChessLayout() { }

   static double x(int column) { return BOARD_X + column * CELL; }
   static double y(int row) { return BOARD_Y + row * CELL; }
   static double centerX(int column) { return x(column) + CELL / 2.0; }
   static double centerY(int row) { return y(row) + CELL / 2.0; }

   static void coordinates(Graphics2D g, boolean white) {
      for (int i = 0; i < 8; i++) {
         centered(g, "" + (char)('a' + (white ? i : 7 - i)), centerX(i), FILE_Y);
         centered(g, "" + (white ? 8 - i : i + 1), RANK_X, centerY(i));
      }
   }

   /** Centre actual visible ink, not the font's advance or its baseline. */
   private static void centered(Graphics2D g, String text, double x, double y) {
      Rectangle ink = GLYPHS.computeIfAbsent((Ui.block ? "block:" : "normal:") + text, key -> {
         BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
         Graphics2D at = Ui.graphics(image);
         Ui.text(at, text, 32, 32, 1, 17, Color.WHITE, 0); at.dispose();
         int left = 64, top = 64, right = -1, bottom = -1;
         for (int yy = 0; yy < 64; yy++) for (int xx = 0; xx < 64; xx++) {
            if ((image.getRGB(xx, yy) >>> 24) > 20) {
               left = Math.min(left, xx); top = Math.min(top, yy);
               right = Math.max(right, xx); bottom = Math.max(bottom, yy);
            }
         }
         return new Rectangle(left - 32, top - 32, right - left + 1, bottom - top + 1);
      });
      Ui.text(g, text, x - ink.getCenterX(), y - ink.getCenterY(), 1, 17, Ui.GREY, 0);
   }
}
