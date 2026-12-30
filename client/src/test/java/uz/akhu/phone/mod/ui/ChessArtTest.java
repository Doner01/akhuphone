package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import java.util.List;

class ChessArtTest {
   private BufferedImage piece(char piece, int size) {
      BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics(); g.scale(size / 60.0, size / 60.0);
      ChessArt.piece(g, piece, 30, 30); g.dispose(); return image;
   }
   private double light(int rgb) {
      Color c = new Color(rgb, true); return .2126 * c.getRed() + .7152 * c.getGreen() + .0722 * c.getBlue();
   }
   private double luminance(Color c) {
      double[] rgb = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
      for (int i = 0; i < 3; i++) rgb[i] = rgb[i] <= .04045 ? rgb[i] / 12.92 : Math.pow((rgb[i] + .055) / 1.055, 2.4);
      return .2126 * rgb[0] + .7152 * rgb[1] + .0722 * rgb[2];
   }

   @Test void actionLabelsMeetSmallTextContrastInLightDarkAndResignConfirmation() {
      try {
         for (boolean dark : new boolean[]{false, true}) for (boolean resign : new boolean[]{false, true}) {
            Ui.night = dark;
            BufferedImage image = new BufferedImage(238, 76, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            ChessArt.actionCard(g, 0, 0, 238, false, resign); g.dispose();
            double ink = luminance(ChessArt.actionInk(resign));
            for (int y : new int[]{22, 56}) {
               double back = luminance(new Color(image.getRGB(119, y), true));
               double ratio = (Math.max(ink, back) + .05) / (Math.min(ink, back) + .05);
               assertTrue(ratio >= 4.5, "contrast " + ratio + " dark=" + dark + " resign=" + resign);
            }
         }
      } finally { Ui.night = false; }
   }

   @Test void sidesRemainDistinctAtTheSmallestPhoneScaleAndEveryPieceHasBodyAndShadow() {
      for (int size : new int[]{30, 60, 120}) for (char type : "PNBRQK".toCharArray()) {
         BufferedImage white = piece(type, size), black = piece(Character.toLowerCase(type), size);
         int x = size / 2, y = (int)(size * .57);
         assertTrue(light(white.getRGB(x, y)) - light(black.getRGB(x, y)) > 90, "" + type + " at " + size);
         assertTrue((white.getRGB(x, y) >>> 24) > 240);
         assertTrue((black.getRGB(x, y) >>> 24) > 240);
      }
   }

   @Test void spritesAreDeterministicAndBoardRetainsAlternatingSquares() {
      BufferedImage first = piece('P', 60), second = piece('P', 60);
      for (int y = 0; y < 60; y++) for (int x = 0; x < 60; x++) assertEquals(first.getRGB(x, y), second.getRGB(x, y));
      BufferedImage image = new BufferedImage(540, 960, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics(); ChessArt.board(g); g.dispose();
      int y = (int)ChessLayout.centerY(0);
      assertTrue(light(image.getRGB((int)ChessLayout.centerX(0), y)) - light(image.getRGB((int)ChessLayout.centerX(1), y)) > 65);
   }

   @Test void sceneInvalidatesForSelectionMovesOrientationAndPixelSize() {
      ChessArt.Scene scene = new ChessArt.Scene();
      String board = "RNBQKBNRPPPPPPPP................................pppppppprnbqkbnr";
      BufferedImage image = new BufferedImage(540, 960, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics();
      scene.draw(g, board, true, "", List.of("e2e3", "e2e4"));
      int targetX = (int)ChessLayout.centerX(4), targetY = (int)ChessLayout.centerY(5);
      int before = image.getRGB(targetX, targetY);
      scene.draw(g, board, true, "e2", List.of("e2e3", "e2e4"));
      assertNotEquals(before, image.getRGB(targetX, targetY), "new target is visible, not a stale scene");
      int selected = image.getRGB(targetX, targetY);
      scene.draw(g, board, true, "e2", List.of("e2e4"));
      assertNotEquals(selected, image.getRGB(targetX, targetY), "changed legal targets invalidate the cache");
      scene.draw(g, board, false, "", List.of());
      assertTrue(light(image.getRGB((int)ChessLayout.centerX(0), (int)ChessLayout.centerY(0))) > 150, "White's pieces are at the top when playing Black");
      g.scale(.5, .5); scene.draw(g, board, true, "", List.of()); g.dispose();
   }
}
