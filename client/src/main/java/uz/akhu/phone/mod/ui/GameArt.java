package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/** The drawings the games are made of: blocks, the bee, the slime, creepers and apples. */
final class GameArt {
   /** Diamond, gold, amethyst, copper, lapis, redstone, emerald. */
   static final Color[] ORES = new Color[]{
      new Color(0x3FD8D0), new Color(0xF9C82F), new Color(0xA56BE8), new Color(0xEE7F3C), new Color(0x3C6BE4), new Color(0xE5403C), new Color(0x36C65C)
   };
   private static final int PIXELS = 9;
   private static final Map<Integer, BufferedImage> SPRITES = new HashMap<>();
   private static final Map<String, BufferedImage> BACKS = new HashMap<>();

   private GameArt() {
   }

   static Shape box(double x, double y, double w, double h) {
      return new Rectangle2D.Double(x, y, w, h);
   }

   static void put(Graphics2D g, Shape s, Color c) {
      g.setPaint(c);
      g.fill(s);
   }

   /** A background that does not move is made once, as sharp as the screen. */
   static void back(Graphics2D g, String key, Consumer<Graphics2D> how) {
      BufferedImage made = BACKS.computeIfAbsent(key, k -> {
         BufferedImage image = new BufferedImage(810, 1440, BufferedImage.TYPE_INT_ARGB_PRE);
         Graphics2D on = Ui.page(image);
         how.accept(on);
         on.dispose();
         return image;
      });
      g.drawImage(made, 0, 0, 540, 960, null);
   }

   /** A block of ore made of 9 x 9 pixels, with light from the top left. */
   static void ore(Graphics2D g, int kind, double x, double y, double w, double h) {
      BufferedImage sprite = SPRITES.computeIfAbsent(kind, GameArt::sprite);
      Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
      AffineTransform at = AffineTransform.getTranslateInstance(x, y);
      at.scale(w / PIXELS, h / PIXELS);
      g.drawImage(sprite, at, null);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
   }

   private static BufferedImage sprite(int kind) {
      Color c = ORES[kind % ORES.length];
      Random random = new Random(kind * 77L + 5L);
      BufferedImage image = new BufferedImage(PIXELS, PIXELS, BufferedImage.TYPE_INT_ARGB_PRE);
      int last = PIXELS - 1;
      for (int y = 0; y < PIXELS; y++) {
         for (int x = 0; x < PIXELS; x++) {
            double light = (random.nextDouble() - 0.5) * 0.12;
            if (x == 0 && y < last || y == 0 && x < last) {
               light = 0.42;
            } else if (x == last || y == last) {
               light = -0.4;
            } else if (x == 1 && y < last - 1 || y == 1 && x < last - 1) {
               light += 0.14;
            } else if (x == last - 1 || y == last - 1) {
               light -= 0.14;
            } else if (x + y == 6 || x + y == 7 && x < 5) {
               light += 0.24;
            }

            image.setRGB(x, y, Ui.mix(c, light > 0.0 ? Color.WHITE : Color.BLACK, Math.abs(light)).getRGB());
         }
      }

      return image;
   }

   static void apple(Graphics2D g, double x, double y, double r, boolean gold) {
      Color c = gold ? new Color(0xFFC928) : new Color(0xE8352E);
      put(g, new Ellipse2D.Double(x - r * 0.8, y + r * 0.72, r * 1.6, r * 0.42), new Color(0, 0, 0, 38));
      put(g, new Ellipse2D.Double(x - r, y - r * 0.82, r * 1.18, r * 1.72), c);
      put(g, new Ellipse2D.Double(x - r * 0.18, y - r * 0.82, r * 1.18, r * 1.72), c);
      put(g, new Ellipse2D.Double(x - r * 0.68, y - r * 0.5, r * 0.42, r * 0.56), new Color(255, 255, 255, 130));
      g.setStroke(new BasicStroke((float)(r * 0.2), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(new Color(0x6B4423));
      g.draw(new java.awt.geom.Line2D.Double(x, y - r * 0.68, x + r * 0.14, y - r * 1.2));
      AffineTransform old = g.getTransform();
      g.rotate(-0.5, x + r * 0.45, y - r * 1.05);
      put(g, new Ellipse2D.Double(x + r * 0.12, y - r * 1.25, r * 0.72, r * 0.38), new Color(0x4CA83A));
      g.setTransform(old);
   }

   static void bee(Graphics2D g, double x, double y, double size, double angle, double wing) {
      AffineTransform old = g.getTransform();
      g.translate(x, y);
      g.rotate(angle);
      g.scale(size / 20.0, size / 20.0);
      Shape body = Ui.round(-23.0, -16.0, 46.0, 33.0, 12.0);
      Path2D sting = new Path2D.Double();
      sting.moveTo(-22.0, -4.0);
      sting.lineTo(-31.0, 1.0);
      sting.lineTo(-22.0, 6.0);
      put(g, sting, new Color(0x3A2A20));
      put(g, body, new Color(0xF8C534));
      Shape clip = g.getClip();
      g.clip(body);
      for (int i = 0; i < 2; i++) {
         put(g, box(-16.0 + i * 14.0, -18.0, 7.0, 38.0), new Color(0x46322A));
      }

      put(g, box(-24.0, 9.0, 48.0, 12.0), new Color(120, 70, 0, 45));
      put(g, box(-24.0, -17.0, 48.0, 7.0), new Color(255, 255, 255, 70));
      g.setClip(clip);
      put(g, Ui.round(11.0, -8.0, 8.0, 10.0, 3.0), new Color(0x241A16));
      put(g, box(15.5, -6.5, 2.6, 3.2), Color.WHITE);
      put(g, Ui.circle(9.0, 7.0, 2.6), new Color(255, 120, 90, 150));
      g.rotate(-0.35 + wing * 0.9, -4.0, -15.0);
      put(g, new Ellipse2D.Double(-18.0, -36.0, 17.0, 24.0), new Color(225, 244, 255, 200));
      put(g, new Ellipse2D.Double(-3.0, -34.0, 14.0, 21.0), new Color(240, 250, 255, 220));
      g.setTransform(old);
   }

   /** x is the middle, y the ground under it. squash is 1 at rest, less when it is pressed flat. */
   static void slime(Graphics2D g, double x, double y, double size, double squash, double look) {
      double w = size * 2.0 / Math.sqrt(squash);
      double h = size * 1.8 * squash;
      Shape skin = Ui.round(x - w / 2.0, y - h, w, h, size * 0.28);
      put(g, skin, new Color(112, 205, 88, 215));
      put(g, Ui.round(x - w * 0.31, y - h * 0.82, w * 0.62, h * 0.66, size * 0.16), new Color(62, 146, 52, 225));
      put(g, Ui.round(x - w * 0.42, y - h * 0.93, w * 0.34, h * 0.12, size * 0.06), new Color(255, 255, 255, 120));
      double eye = size * 0.36;
      double shift = look * size * 0.16;
      put(g, box(x - w * 0.27 + shift, y - h * 0.72, eye, eye * squash), new Color(0x12300F));
      put(g, box(x + w * 0.27 - eye + shift, y - h * 0.72, eye, eye * squash), new Color(0x12300F));
      put(g, box(x - size * 0.02 + shift, y - h * 0.36, size * 0.22, size * 0.2), new Color(0x12300F));
      g.setStroke(new BasicStroke((float)(size * 0.07)));
      g.setColor(new Color(52, 122, 44, 190));
      g.draw(skin);
   }

   static void creeper(Graphics2D g, double x, double y, double size) {
      Random random = new Random(9L);
      double p = size / 8.0;
      for (int i = 0; i < 64; i++) {
         Color c = Ui.mix(new Color(0x5DBB4A), random.nextBoolean() ? Color.WHITE : Color.BLACK, random.nextDouble() * 0.2);
         put(g, box(x + i % 8 * p, y + i / 8 * p, p + 0.4, p + 0.4), c);
      }

      Color dark = new Color(0x12200F);
      for (double[] r : new double[][]{{1, 2, 2, 2}, {5, 2, 2, 2}, {3, 4, 2, 3}, {2, 5, 1, 3}, {5, 5, 1, 3}}) {
         put(g, box(x + r[0] * p, y + r[1] * p, r[2] * p + 0.4, r[3] * p + 0.4), dark);
      }
   }

   static void flag(Graphics2D g, double x, double y, double size) {
      g.setStroke(new BasicStroke((float)(size * 0.1), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(new Color(0x5A3A1E));
      g.draw(new java.awt.geom.Line2D.Double(x - size * 0.2, y - size * 0.36, x - size * 0.2, y + size * 0.38));
      Path2D cloth = new Path2D.Double();
      cloth.moveTo(x - size * 0.18, y - size * 0.4);
      cloth.lineTo(x + size * 0.36, y - size * 0.18);
      cloth.lineTo(x - size * 0.18, y + size * 0.06);
      cloth.closePath();
      put(g, cloth, new Color(0xE8352E));
   }

   static void cloud(Graphics2D g, double x, double y, double size, int alpha) {
      Color c = new Color(255, 255, 255, alpha);
      java.awt.geom.Area a = new java.awt.geom.Area(Ui.round(x, y, size * 2.4, size * 0.62, size * 0.31));
      a.add(new java.awt.geom.Area(Ui.circle(x + size * 0.85, y + size * 0.08, size * 0.46)));
      a.add(new java.awt.geom.Area(Ui.circle(x + size * 1.5, y + size * 0.14, size * 0.34)));
      put(g, a, c);
   }

   /** Joins the middles of the places, from the head to the tail. */
   static void snake(Graphics2D g, List<double[]> way, double wide, double dx, double dy, boolean dead) {
      Path2D path = new Path2D.Double();
      path.moveTo(way.getFirst()[0], way.getFirst()[1]);
      way.stream().skip(1L).forEach(p -> path.lineTo(p[0], p[1]));
      double x = way.getFirst()[0];
      double y = way.getFirst()[1];
      Color skin = dead ? new Color(0x8792A6) : new Color(0x4B7BF0);
      g.translate(0.0, 4.0);
      line(g, path, wide, new Color(0, 0, 0, 40));
      g.translate(0.0, -4.0);
      line(g, path, wide, Ui.mix(skin, Color.BLACK, 0.3));
      line(g, path, wide - 5.0, skin);
      line(g, path, wide * 0.24, new Color(255, 255, 255, 62));
      AffineTransform old = g.getTransform();
      g.translate(x, y);
      g.rotate(Math.atan2(dy, dx));
      put(g, new Ellipse2D.Double(-wide * 0.55, -wide * 0.62, wide * 1.24, wide * 1.24), Ui.mix(skin, Color.BLACK, 0.3));
      put(g, new Ellipse2D.Double(-wide * 0.5, -wide * 0.55, wide * 1.12, wide * 1.1), skin);
      for (int side : new int[]{-1, 1}) {
         put(g, Ui.circle(wide * 0.16, side * wide * 0.33, wide * 0.21), Color.WHITE);
         put(g, Ui.circle(wide * 0.23, side * wide * 0.33, wide * 0.11), new Color(0x141B30));
      }

      g.setTransform(old);
   }

   private static void line(Graphics2D g, Shape path, double wide, Color c) {
      g.setStroke(new BasicStroke((float)wide, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(c);
      g.draw(path);
   }

   static void cup(Graphics2D g, double x, double y, double size) {
      Color c = new Color(0xFFC928);
      put(g, new Arc2D.Double(x - size * 0.32, y - size * 0.72, size * 0.64, size * 1.1, 180.0, 180.0, Arc2D.CHORD), c);
      put(g, box(x - size * 0.32, y - size * 0.44, size * 0.64, size * 0.28), c);
      g.setStroke(new BasicStroke((float)(size * 0.09)));
      g.setColor(c);
      g.draw(new Arc2D.Double(x - size * 0.5, y - size * 0.4, size * 0.36, size * 0.36, 90.0, 180.0, Arc2D.OPEN));
      g.draw(new Arc2D.Double(x + size * 0.14, y - size * 0.4, size * 0.36, size * 0.36, 270.0, 180.0, Arc2D.OPEN));
      put(g, box(x - size * 0.06, y + size * 0.1, size * 0.12, size * 0.24), c);
      put(g, Ui.round(x - size * 0.24, y + size * 0.32, size * 0.48, size * 0.13, size * 0.05), c);
   }

   static GradientPaint across(double x0, Color a, double x1, Color b) {
      return new GradientPaint((float)x0, 0.0F, a, (float)x1, 0.0F, b);
   }
}
