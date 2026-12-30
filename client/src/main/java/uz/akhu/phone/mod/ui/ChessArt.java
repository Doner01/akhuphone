package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;

/**
 * Tactile 2D chess: the existing sage board, ivory/slate pieces, light from above.
 * One shallow shadow and a bright upper edge; no animation or 3D engine.
 * Static board and 12 piece sprites are cached so the depth is not repainted each frame.
 */
final class ChessArt {
   private static final Map<Character, BufferedImage> PIECES = pieces();
   private static final BufferedImage BOARD = boardImage();
   private record CardKey(int width, boolean dark, boolean hot, boolean danger, double scale) { }
   private static final Map<CardKey, BufferedImage> CARDS = new LinkedHashMap<>(24, .75f, true) {
      @Override protected boolean removeEldestEntry(Map.Entry<CardKey, BufferedImage> entry) { return size() > 24; }
   };

   private ChessArt() { }

   static Color actionInk(boolean resign) {
      // Labels stay readable on the new raised cards, including the red confirmation state.
      return new Color(resign ? (Ui.night ? 0xFFB6AE : 0xBB3537) : (Ui.night ? 0x80BCFF : 0x0868CE));
   }

   /** Render a changed position once at the phone's pixel scale, then use a single unscaled blit. */
   static final class Scene {
      private String position = "", selection = "";
      private boolean orientation;
      private List<String> moves = List.of();
      private final Map<Double, BufferedImage> images = new HashMap<>();

      void draw(Graphics2D original, String board, boolean white, String selected, List<String> legal) {
         if (!position.equals(board) || orientation != white || !selection.equals(selected) || !moves.equals(legal)) {
            images.clear(); position = board; orientation = white; selection = selected; moves = List.copyOf(legal);
         }
         double scale = Math.clamp(Math.hypot(original.getTransform().getScaleX(), original.getTransform().getShearY()), .5, 3.0);
         BufferedImage image = images.get(scale);
         if (image == null) {
            if (images.size() >= 2) images.clear();
            image = new BufferedImage((int)Math.ceil(ChessLayout.SCENE_WIDTH * scale), (int)Math.ceil(ChessLayout.SCENE_HEIGHT * scale), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = image.createGraphics(); quality(g); g.scale(scale, scale); g.translate(-ChessLayout.SCENE_X, -ChessLayout.SCENE_Y);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            board(g);
            for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
               int file = white ? col : 7 - col, rank = white ? 7 - row : row;
               String square = "" + (char)('a' + file) + (char)('1' + rank);
               double x = ChessLayout.x(col), y = ChessLayout.y(row), half = ChessLayout.CELL / 2.0;
               if (selected.equals(square)) selected(g, x, y);
               char piece = board.charAt(file + rank * 8);
               if (piece != '.') {
                  Graphics2D fitted = (Graphics2D)g.create();
                  fitted.translate(x + half, y + half); fitted.scale(ChessLayout.CELL / 60.0, ChessLayout.CELL / 60.0);
                  piece(fitted, piece, 0, 0); fitted.dispose();
               }
               if (!selected.isEmpty() && legal.stream().anyMatch(move -> move.startsWith(selected + square))) {
                  target(g, x + half, y + half, piece != '.');
               }
            }
            g.dispose(); images.put(scale, image);
         }
         AffineTransform transform = AffineTransform.getTranslateInstance(ChessLayout.SCENE_X, ChessLayout.SCENE_Y);
         transform.scale(1.0 / scale, 1.0 / scale);
         original.drawImage(image, transform, null);
      }
   }

   static void board(Graphics2D g) {
      // The artwork keeps its native material geometry; fit it to the shared playable grid.
      AffineTransform transform = AffineTransform.getTranslateInstance(ChessLayout.BOARD_X, ChessLayout.BOARD_Y);
      transform.scale(ChessLayout.CELL / 60.0, ChessLayout.CELL / 60.0);
      transform.translate(18 - 30, 232 - 244);
      transform.scale(.5, .5);
      g.drawImage(BOARD, transform, null);
   }

   static void piece(Graphics2D g, char piece, double x, double y) {
      BufferedImage sprite = PIECES.get(piece);
      if (sprite == null) return;
      AffineTransform transform = AffineTransform.getTranslateInstance(x - 30, y - 30);
      transform.scale(1.0 / 3.0, 1.0 / 3.0);
      g.drawImage(sprite, transform, null);
   }

   static void selected(Graphics2D original, double x, double y) {
      Graphics2D g = (Graphics2D)original.create();
      try {
         g.setPaint(new GradientPaint((float)x, (float)y, new Color(0xF5D77D), (float)x, (float)y + ChessLayout.CELL, new Color(0xD7AE47)));
         g.fill(new Rectangle2D.Double(x, y, ChessLayout.CELL, ChessLayout.CELL));
         g.setColor(new Color(0xFFF0B1)); g.setStroke(new BasicStroke(2));
         g.draw(new Rectangle2D.Double(x + 1, y + 1, ChessLayout.CELL - 2, ChessLayout.CELL - 2));
      } finally { g.dispose(); }
   }

   static void target(Graphics2D original, double x, double y, boolean capture) {
      Graphics2D g = (Graphics2D)original.create();
      try {
         if (capture) {
            g.setColor(new Color(0x245B82)); g.setStroke(new BasicStroke(3));
            g.draw(new Ellipse2D.Double(x - 26, y - 26, 52, 52));
         } else {
            g.setColor(new Color(15, 40, 57, 45)); g.fill(new Ellipse2D.Double(x - 7, y - 5, 14, 14));
            g.setPaint(new GradientPaint((float)x, (float)y - 7, new Color(0x5389A5), (float)x, (float)y + 7, new Color(0x2C5D79)));
            g.fill(new Ellipse2D.Double(x - 7, y - 7, 14, 14));
            g.setColor(new Color(255, 255, 255, 90));
            g.draw(new java.awt.geom.Arc2D.Double(x - 5, y - 5, 10, 9, 35, 110, java.awt.geom.Arc2D.OPEN));
         }
      } finally { g.dispose(); }
   }

   static void actionCard(Graphics2D original, double x, double y, double width, boolean hot, boolean danger) {
      double scale = Math.clamp(Math.hypot(original.getTransform().getScaleX(), original.getTransform().getShearY()), .5, 3.0);
      CardKey key = new CardKey((int)width, Ui.night, hot, danger, scale);
      BufferedImage image;
      synchronized (CARDS) {
         image = CARDS.get(key);
         if (image == null) {
            image = new BufferedImage((int)Math.ceil(width * scale), (int)Math.ceil(76 * scale), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D g = image.createGraphics(); quality(g); g.scale(scale, scale);
            paintCard(g, 0, 0, width, hot, danger, key.dark()); g.dispose();
            CARDS.put(key, image);
         }
      }
      AffineTransform transform = AffineTransform.getTranslateInstance(x, y);
      transform.scale(1 / scale, 1 / scale);
      original.drawImage(image, transform, null);
   }

   private static void paintCard(Graphics2D original, double x, double y, double width, boolean hot, boolean danger, boolean dark) {
      Graphics2D g = (Graphics2D)original.create();
      try {
         double shift = hot ? 1 : 0;
         g.setColor(new Color(0, 0, 0, dark ? 50 : 12));
         g.fill(new RoundRectangle2D.Double(x, y + 4, width, 70, 32, 32));
         Color top = dark ? new Color(hot ? 0x343941 : 0x2B3038) : new Color(hot ? 0xF8FAFC : 0xFFFFFF);
         Color bottom = dark ? new Color(hot ? 0x272C34 : 0x20252D) : new Color(hot ? 0xE6EDF2 : 0xEEF2F5);
         if (danger) {
            top = dark ? new Color(0x713C44) : new Color(0xFFF0EF);
            bottom = dark ? new Color(0x512B35) : new Color(0xFADAD7);
         }
         Shape card = new RoundRectangle2D.Double(x, y + shift, width, 70, 32, 32);
         g.setPaint(new GradientPaint((float)x, (float)(y + shift), top, (float)x, (float)(y + 70 + shift), bottom));
         g.fill(card);
         g.clip(card);
         g.clip(new Rectangle2D.Double(x, y + shift, width, 9));
         g.setColor(new Color(255, 255, 255, dark ? 27 : 235));
         g.setStroke(new BasicStroke(1));
         g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5 + shift, width - 1, 70, 31, 31));
      } finally { g.dispose(); }
   }

   /** Text remains under these icons: a flag/draw/claim is never an unlabeled destructive action. */
   static void actionIcon(Graphics2D original, String icon, double x, double y, Color ink) {
      Graphics2D g = (Graphics2D)original.create();
      try {
         g.translate(x, y); g.setColor(Ui.ink(ink)); g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         Path2D p = new Path2D.Double();
         switch (icon) {
            case "resign":
               g.drawLine(-8, -12, -8, 12);
               p.moveTo(-8, -11); p.curveTo(-1, -17, 3, -5, 12, -10);
               p.lineTo(12, 2); p.curveTo(4, 7, -1, -5, -8, 1); p.closePath();
               g.fill(p); g.drawLine(-12, 12, -3, 12); break;
            case "draw":
               // Equals is the familiar chess draw sign; the paired arcs read as an agreement.
               g.drawLine(-6, -3, 6, -3); g.drawLine(-6, 4, 6, 4);
               p.moveTo(-10, -10); p.curveTo(-18, -6, -18, 7, -10, 11);
               p.moveTo(10, -10); p.curveTo(18, -6, 18, 7, 10, 11); g.draw(p); break;
            case "claim":
               p.moveTo(0, -14); p.lineTo(12, -9); p.lineTo(11, 3);
               p.curveTo(10, 9, 3, 12, 0, 14); p.curveTo(-3, 12, -10, 9, -11, 3);
               p.lineTo(-12, -9); p.closePath(); g.draw(p);
               p.reset(); p.moveTo(-6, 0); p.lineTo(-1, 5); p.lineTo(7, -5); g.draw(p); break;
            default:
               Icons.draw(original, icon, x, y, 27, ink);
               return;
         }
      } finally { g.dispose(); }
   }

   private static Map<Character, BufferedImage> pieces() {
      Map<Character, BufferedImage> sprites = new HashMap<>();
      for (char piece : "PNBRQKpnbrqk".toCharArray()) {
         BufferedImage image = new BufferedImage(180, 180, BufferedImage.TYPE_INT_ARGB_PRE);
         Graphics2D g = image.createGraphics();
         quality(g); g.scale(3, 3); g.translate(30, 30);
         paintPiece(g, piece); g.dispose(); sprites.put(piece, image);
      }
      return Map.copyOf(sprites);
   }

   private static BufferedImage boardImage() {
      BufferedImage image = new BufferedImage(1008, 1024, BufferedImage.TYPE_INT_ARGB_PRE);
      Graphics2D g = image.createGraphics(); quality(g); g.scale(2, 2); g.translate(-18, -232);
      // Three very light nested fills are one soft shadow, cached with the board.
      for (int i = 3; i >= 1; i--) {
         g.setColor(new Color(10, 23, 25, 7 + (3 - i) * 3));
         g.fill(new RoundRectangle2D.Double(22 - i, 241 - i, 496 + i * 2, 496 + i * 2, 28, 28));
      }
      g.setPaint(new GradientPaint(22, 240, new Color(0x3C514A), 22, 738, new Color(0x283D36)));
      g.fill(new RoundRectangle2D.Double(22, 241, 496, 496, 25, 25));
      g.setPaint(new GradientPaint(22, 236, new Color(0x9BB0A1), 22, 732, new Color(0x526E60)));
      g.fill(new RoundRectangle2D.Double(22, 236, 496, 496, 25, 25));
      g.setColor(new Color(235, 246, 229, 145));
      g.setStroke(new BasicStroke(1));
      g.draw(new java.awt.geom.Line2D.Double(35, 237, 505, 237));
      for (int row = 0; row < 8; row++) for (int col = 0; col < 8; col++) {
         double x = 30 + col * 60, y = 244 + row * 60;
         boolean light = (row + col) % 2 == 0;
         g.setPaint(new GradientPaint((float)x, (float)y, light ? new Color(0xE3EDDF) : new Color(0x76988B),
            (float)x, (float)y + 60, light ? new Color(0xD2E0D1) : new Color(0x608173)));
         g.fill(new Rectangle2D.Double(x, y, 60, 60));
         g.setColor(new Color(255, 255, 255, light ? 70 : 30));
         g.draw(new java.awt.geom.Line2D.Double(x, y + 0.5, x + 60, y + 0.5));
      }
      g.setColor(new Color(21, 46, 36, 100)); g.setStroke(new BasicStroke(1));
      g.draw(new Rectangle2D.Double(29.5, 243.5, 481, 481));
      g.dispose(); return image;
   }

   private static Path2D silhouette(char type) {
      Path2D p = new Path2D.Double();
      p.moveTo(-16, 19); p.lineTo(16, 19); p.lineTo(13, 13); p.lineTo(9, 11);
      switch (type) {
         case 'P':
            p.curveTo(6, 7, 5, 0, 5, -5); p.lineTo(-5, -5); p.curveTo(-5, 0, -6, 7, -9, 11); break;
         case 'R':
            p.lineTo(9, -7); p.lineTo(15, -10); p.lineTo(15, -22);
            p.lineTo(8, -22); p.lineTo(8, -16); p.lineTo(3, -16); p.lineTo(3, -22);
            p.lineTo(-3, -22); p.lineTo(-3, -16); p.lineTo(-8, -16); p.lineTo(-8, -22);
            p.lineTo(-15, -22); p.lineTo(-15, -10); p.lineTo(-9, -7); p.lineTo(-9, 11); break;
         case 'N':
            p.curveTo(13, 5, 15, -3, 11, -14); p.lineTo(2, -21); p.lineTo(-6, -25);
            p.lineTo(-8, -18); p.lineTo(-19, -6); p.quadTo(-18, 1, -13, 0);
            p.lineTo(-2, -5); p.curveTo(-2, 1, -6, 6, -9, 11); break;
         case 'B':
            p.curveTo(5, 8, 5, 3, 5, -1); p.curveTo(20, -12, 3, -21, 0, -26);
            p.curveTo(-3, -21, -20, -12, -5, -1); p.curveTo(-5, 3, -5, 8, -9, 11); break;
         case 'Q':
            p.lineTo(6, 0); p.lineTo(15, -18); p.lineTo(5, -11); p.lineTo(0, -25);
            p.lineTo(-5, -11); p.lineTo(-15, -18); p.lineTo(-6, 0); p.lineTo(-9, 11); break;
         default:
            p.lineTo(5, -6); p.lineTo(11, -6); p.lineTo(11, -14);
            p.lineTo(4, -14); p.lineTo(4, -25); p.lineTo(-4, -25);
            p.lineTo(-4, -14); p.lineTo(-11, -14); p.lineTo(-11, -6); p.lineTo(-5, -6); p.lineTo(-9, 11);
      }
      p.lineTo(-13, 13); p.closePath(); return p;
   }

   private static void paintPiece(Graphics2D g, char piece) {
      boolean white = Character.isUpperCase(piece);
      char type = Character.toUpperCase(piece);
      Color edge = new Color(white ? 0x6C624F : 0x101C27);
      Color shine = new Color(white ? 0xFFFFF2 : 0x98ACBD);
      Color middle = new Color(white ? 0xE8D9B8 : 0x354C60);
      Color lower = new Color(white ? 0xB09A73 : 0x142330);
      g.setColor(new Color(5, 17, 19, 30)); g.fill(new Ellipse2D.Double(-22, 17, 44, 11));
      g.setColor(new Color(5, 17, 19, 35)); g.fill(new Ellipse2D.Double(-18, 18, 36, 8));
      Path2D p = silhouette(type);
      g.translate(0, 1.5); g.setColor(lower); g.fill(p); g.translate(0, -1.5);
      g.setPaint(new LinearGradientPaint(-14, -24, 15, 22,
         new float[]{0, 0.27f, 0.58f, 1}, new Color[]{shine, middle, new Color(white ? 0xF6EACF : 0x4F687D), lower}));
      g.fill(p); g.setStroke(new BasicStroke(1.15f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(edge); g.draw(p);
      Shape clip = g.getClip();
      g.clip(p); g.translate(-0.8, -0.8);
      g.setColor(new Color(255, 255, 255, white ? 155 : 90)); g.draw(p);
      g.translate(0.8, 0.8); g.setClip(clip);
      if (type == 'P') {
         g.setPaint(new RadialGradientPaint(-3, -20, 15, new float[]{0, .42f, 1},
            new Color[]{shine, middle, lower}));
         g.fill(new Ellipse2D.Double(-8.5, -23, 17, 17));
         g.setColor(edge); g.draw(new Ellipse2D.Double(-8.5, -23, 17, 17));
         g.setColor(new Color(255, 255, 255, white ? 190 : 120));
         g.draw(new java.awt.geom.Arc2D.Double(-6.5, -21, 12, 12, 55, 100, java.awt.geom.Arc2D.OPEN));
      }
      if (type == 'B') {
         g.setColor(lower); g.setStroke(new BasicStroke(2.1f));
         g.draw(new java.awt.geom.Line2D.Double(1, -18, 6, -10));
      }
      if (type == 'N') {
         g.setColor(edge); g.fill(new Ellipse2D.Double(-1, -14, 3, 3));
         g.setColor(shine); g.setStroke(new BasicStroke(1.1f));
         Path2D mane = new Path2D.Double(); mane.moveTo(3, -17); mane.curveTo(10, -11, 10, -1, 6, 5); g.draw(mane);
      }
      if (type == 'Q') {
         for (int i = -1; i <= 1; i++) {
            double x = i * 15, y = i == 0 ? -25 : -18;
            g.setColor(middle); g.fill(new Ellipse2D.Double(x - 2.2, y - 2.2, 4.4, 4.4));
            g.setColor(shine); g.draw(new java.awt.geom.Arc2D.Double(x - 1.5, y - 1.5, 3, 3, 45, 130, java.awt.geom.Arc2D.OPEN));
         }
      }
      // Elliptical collars and foot create the round, solid profile of a real turned piece.
      g.setPaint(new GradientPaint(0, 11, shine, 0, 18, lower));
      g.fill(new Ellipse2D.Double(-14, 11, 28, 7)); g.setColor(edge); g.draw(new Ellipse2D.Double(-14, 11, 28, 7));
      g.setPaint(new GradientPaint(0, 16, middle, 0, 23, lower));
      g.fill(new RoundRectangle2D.Double(-19, 16, 38, 7, 6, 6));
      g.setColor(edge); g.draw(new RoundRectangle2D.Double(-19, 16, 38, 7, 6, 6));
      g.setColor(shine); g.setStroke(new BasicStroke(1.1f));
      g.draw(new java.awt.geom.Arc2D.Double(-17, 15, 34, 6, 10, 160, java.awt.geom.Arc2D.OPEN));
   }

   private static void quality(Graphics2D g) {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
   }
}
