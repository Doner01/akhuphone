package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Path2D.Double;
import java.awt.image.BufferedImage;
import java.util.Random;

final class Walls {
   static final int COUNT = 6;
   private static final int W = 540;
   private static final int H = 1170;

   private Walls() {
   }

   static BufferedImage paint(int which) {
      // A wallpaper is a picture, so dark mode leaves its colours alone.
      BufferedImage[] made = new BufferedImage[1];
      Ui.asIs(() -> made[0] = draw(which));
      return made[0];
   }

   private static BufferedImage draw(int n) {
      BufferedImage img = new BufferedImage(540, 1170, 3);
      Graphics2D g = Ui.graphics(img);
      switch (n) {
         case 1:
            dunes(g);
            break;
         case 2:
            night(img, g);
            break;
         case 3:
            silk(img);
            break;
         case 4:
            cubes(g);
            break;
         case 5:
            blossom(g);
            break;
         default:
            bloom(img);
      }

      g.dispose();
      return Ui.cover(img, 540, 960);
   }

   static BufferedImage blur(BufferedImage src) {
      BufferedImage s = Ui.cover(src, 18, 32);
      BufferedImage out = new BufferedImage(540, 960, 3);
      Graphics2D g = Ui.graphics(out);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.drawImage(s, 0, 0, 540, 960, null);
      g.dispose();
      return out;
   }

   private static void each(BufferedImage img, Walls.Field f) {
      Random r = new Random(1L);
      double[] c = new double[3];

      for (int y = 0; y < 1170; y++) {
         for (int x = 0; x < 540; x++) {
            f.at((x + 0.5) / 540.0, (y + 0.5) / 1170.0, c);
            double n = r.nextDouble() - 0.5;
            int rgb = 255;

            for (double v : c) {
               rgb = rgb << 8 | Math.clamp(Math.round(v + n), 0, 255);
            }

            img.setRGB(x, y, rgb);
         }
      }
   }

   private static double soft(double a, double b, double x) {
      double t = Math.clamp((x - a) / (b - a), 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   private static void bloom(BufferedImage img) {
      double[][] p = new double[][]{
         {0.1, 0.02, 1.0, 28.0, 18.0, 74.0},
         {0.95, 0.1, 1.0, 66.0, 32.0, 140.0},
         {0.15, 0.42, 1.0, 104.0, 44.0, 196.0},
         {0.9, 0.46, 1.2, 226.0, 62.0, 150.0},
         {0.35, 0.72, 1.1, 255.0, 112.0, 98.0},
         {1.0, 0.86, 1.0, 255.0, 176.0, 104.0},
         {0.0, 0.98, 1.0, 88.0, 36.0, 168.0}
      };
      each(img, (x, y, c) -> {
         double u = x + 0.13 * Math.sin(y * 6.1 + 0.6) + 0.05 * Math.sin(y * 13.0 + x * 4.0);
         double v = y + 0.09 * Math.sin(x * 4.6 + 1.2 + y * 2.0);
         double sum = 0.0;
         double r = 0.0;
         double g = 0.0;
         double b = 0.0;

         for (double[] q : p) {
            double d = (u - q[0]) * (u - q[0]) * 0.55 + (v - q[1]) * (v - q[1]) * 1.5;
            double k = q[2] / Math.pow(d + 0.012, 1.7);
            sum += k;
            r += q[3] * k;
            g += q[4] * k;
            b += q[5] * k;
         }

         double fold = Math.sin((u * 1.4 + v * 2.2) * 5.5 + 1.1 * Math.sin(v * 5.0));
         double light = 1.0 + 0.13 * fold * soft(0.1, 0.6, y);
         c[0] = r / sum * light;
         c[1] = g / sum * light;
         c[2] = b / sum * light;
      });
   }

   private static void dunes(Graphics2D g) {
      g.setPaint(
         new LinearGradientPaint(
            0.0F, 0.0F, 0.0F, 640.0F, new float[]{0.0F, 0.55F, 1.0F}, new Color[]{new Color(3033725), new Color(13208218), new Color(16765601)}
         )
      );
      g.fillRect(0, 0, 540, 1170);
      g.setPaint(
         new RadialGradientPaint(370.0F, 470.0F, 260.0F, new float[]{0.0F, 1.0F}, new Color[]{new Color(255, 240, 205, 150), new Color(255, 230, 190, 0)})
      );
      g.fillRect(0, 0, 540, 1170);
      Ui.fill(g, Ui.circle(370.0, 470.0, 58.0), new Color(16774108));
      int[][] tone = new int[][]{{15313287, 13205362}, {14256748, 10902620}, {12544598, 8273740}, {9717578, 5581376}, {6171713, 3020592}};

      for (int i = 0; i < 5; i++) {
         double base = 560 + i * 118;
         double k = 1.0 + i * 0.35;
         Path2D p = new Double();
         Path2D lee = new Double();
         p.moveTo(0.0, 1170.0);
         double px = 60 + i * 197 % 400;

         for (int x = 0; x <= 540; x += 6) {
            p.lineTo(x, crest(x, base, k, i));
         }

         p.lineTo(540.0, 1170.0);
         p.closePath();
         Ui.fill(g, p, Ui.down(base - 70.0, new Color(tone[i][0]), base + 260.0, new Color(tone[i][1])));
         lee.moveTo(px, crest(px, base, k, i));

         for (double x = px; x <= 540.0; x += 6.0) {
            lee.lineTo(x, crest(x, base, k, i));
         }

         lee.lineTo(540.0, 1170.0);
         lee.curveTo(388.8, base + 330.0, px + 120.0, base + 190.0, px, crest(px, base, k, i));
         lee.closePath();
         Ui.fill(g, lee, Ui.down(base - 40.0, Ui.alpha(new Color(tone[i][1]), 0.75), base + 260.0, Ui.alpha(new Color(tone[i][1]), 0.1)));
      }
   }

   private static double crest(double x, double base, double k, int i) {
      return base + 46.0 * Math.sin(x / 150.0 / Math.sqrt(k) + i * 2.3) + 22.0 * Math.sin(x / 71.0 + i * 1.1);
   }

   private static void night(BufferedImage img, Graphics2D g) {
      each(img, (xx, yx, c) -> {
         double r = 7.0 + 14.0 * yx;
         double gr = 12.0 + 34.0 * yx;
         double b = 34.0 + 52.0 * yx;

         for (int ix = 0; ix < 3; ix++) {
            double mid = 0.3 + ix * 0.13 + 0.075 * Math.sin(xx * (3.4 + ix) + ix * 1.7) + 0.02 * Math.sin(xx * 13.0 + ix * 3);
            double d = mid - yx;
            double a = d < 0.0 ? Math.exp(d * 42.0) : Math.exp(-d * (6.5 + ix));
            a *= 0.5 + 0.28 * Math.sin(xx * 21.0 + 3.2 * Math.sin(xx * 6.0 + ix) + ix * 2) + 0.2 * Math.sin(xx * 5.5 + ix * 2.4);
            r += a * (ix == 2 ? 118 : 26 + ix * 20);
            gr += a * (ix == 2 ? 84 : 205 - ix * 30);
            b += a * (ix == 2 ? 190 : 138 + ix * 24);
         }

         c[0] = r;
         c[1] = gr;
         c[2] = b;
      });
      Random rnd = new Random(5L);

      for (int i = 0; i < 150; i++) {
         double y = Math.pow(rnd.nextDouble(), 1.5) * 760.0;
         Ui.fill(g, Ui.circle(rnd.nextDouble() * 540.0, y, 0.5 + Math.pow(rnd.nextDouble(), 4.0) * 1.6), new Color(255, 255, 255, 60 + rnd.nextInt(150)));
      }

      int[] tone = new int[]{1782608, 1122874, 528158};

      for (int i = 0; i < 3; i++) {
         Random q = new Random(40 + i);
         Path2D p = new Double();
         p.moveTo(0.0, 1170.0);
         double x = -40.0;
         double y = 800 + i * 105;

         for (boolean peak = true; x < 620.0; peak = !peak) {
            p.lineTo(x, y + (peak ? -70 - q.nextInt(90) : 10 + q.nextInt(36)));
            x += 34 + q.nextInt(52);
         }

         p.lineTo(540.0, 1170.0);
         p.closePath();
         Ui.fill(g, p, Ui.down(y - 150.0, new Color(tone[i]), y + 240.0, Ui.mix(new Color(tone[i]), Color.BLACK, 0.45)));
      }
   }

   private static void silk(BufferedImage img) {
      each(img, (x, y, c) -> {
         double v = y * 2.17;
         double a = x * 1.1 + 0.55 * Math.sin(v * 1.9 + 0.5) + 0.16 * Math.sin(v * 4.1 + x * 3.0);
         double s = a * 4.2 + v * 0.9;
         double fold = s - Math.floor(s);
         double shade = Math.pow(fold, 1.5);
         double edge = Math.exp(-(1.0 - fold) * 26.0);
         double t = Math.clamp(0.5 + 0.5 * Math.sin(Math.floor(s) * 1.3 + y * 2.4), 0.0, 1.0);
         double dark = 0.24 + 0.76 * shade;
         c[0] = (14.0 + 34.0 * t) * dark + 120.0 * edge;
         c[1] = (74.0 + 92.0 * t) * dark + 130.0 * edge;
         c[2] = (190.0 + 52.0 * t) * dark + 60.0 * edge;
      });
   }

   private static void cubes(Graphics2D g) {
      double s = 78.0;
      double w = s * Math.sqrt(3.0) / 2.0;

      for (int row = -1; row < 1170.0 / (s * 1.5) + 2.0; row++) {
         for (int col = -1; col < 540.0 / (2.0 * w) + 2.0; col++) {
            double x = col * 2 * w + (row % 2 == 0 ? 0.0 : w);
            double y = row * s * 1.5;
            double t = Math.clamp(y / 1170.0 + (x / 540.0 - 0.5) * 0.3, 0.0, 1.0);
            int h = Math.floorMod(row * 31 + col * 17 + row * col * 7, 9);
            Color base = t < 0.5 ? Ui.mix(new Color(8378569), new Color(2920358), t * 2.0) : Ui.mix(new Color(2920358), new Color(1912675), t * 2.0 - 1.0);
            if (h == 4) {
               base = Ui.mix(base, new Color(16757626), 0.75);
            }

            double[][] f = new double[][]{
               {x, y - s, x + w, y - s / 2.0, x, y, x - w, y - s / 2.0},
               {x - w, y - s / 2.0, x, y, x, y + s, x - w, y + s / 2.0},
               {x + w, y - s / 2.0, x, y, x, y + s, x + w, y + s / 2.0}
            };

            for (int i = 0; i < 3; i++) {
               Path2D p = new Double();
               p.moveTo(f[i][0], f[i][1]);

               for (int k = 2; k < 8; k += 2) {
                  p.lineTo(f[i][k], f[i][k + 1]);
               }

               p.closePath();
               Color c = i == 0 ? Ui.mix(base, Color.WHITE, 0.2) : (i == 1 ? base : Ui.mix(base, new Color(660016), 0.34));
               Paint q = new GradientPaint((float)x, (float)(y - s), Ui.mix(c, Color.WHITE, 0.05), (float)x, (float)(y + s), Ui.mix(c, new Color(660016), 0.12));
               Ui.fill(g, p, q);
               g.setStroke(new BasicStroke(0.8F));
               g.draw(p);
            }
         }
      }
   }

   private static void blossom(Graphics2D g) {
      g.setPaint(
         new LinearGradientPaint(
            0.0F, 0.0F, 0.0F, 1170.0F, new float[]{0.0F, 0.45F, 1.0F}, new Color[]{new Color(3877470), new Color(12149903), new Color(16765135)}
         )
      );
      g.fillRect(0, 0, 540, 1170);
      g.setPaint(
         new RadialGradientPaint(
            180.0F,
            640.0F,
            330.0F,
            new float[]{0.0F, 0.45F, 1.0F},
            new Color[]{new Color(255, 236, 224, 150), new Color(255, 214, 214, 70), new Color(255, 200, 210, 0)}
         )
      );
      g.fillRect(0, 0, 540, 1170);
      Ui.fill(g, Ui.circle(180.0, 640.0, 128.0), Ui.down(512.0, new Color(16774378), 768.0, new Color(16764873)));
      Color[] hill = new Color[]{new Color(15178414), new Color(11887754), new Color(5977190)};

      for (int i = 0; i < 3; i++) {
         Path2D p = new Double();
         p.moveTo(0.0, 1170.0);

         for (int x = 0; x <= 540; x += 6) {
            p.lineTo(x, 800 + i * 95 + 40.0 * Math.sin(x / (120.0 + i * 25) + i * 2.4) + 14.0 * Math.sin(x / 47.0 + i));
         }

         p.lineTo(540.0, 1170.0);
         p.closePath();
         Ui.fill(g, p, Ui.down(760 + i * 95, hill[i], 1010 + i * 95, Ui.mix(hill[i], new Color(3877470), 0.35)));
      }

      g.setColor(new Color(2824760));
      double[][] b = new double[][]{
         {560.0, 250.0, 430.0, 330.0, 300.0, 330.0, 14.0},
         {430.0, 306.0, 380.0, 380.0, 300.0, 420.0, 7.0},
         {500.0, 285.0, 440.0, 230.0, 380.0, 215.0, 7.0},
         {330.0, 331.0, 260.0, 330.0, 200.0, 370.0, 5.0}
      };

      for (double[] q : b) {
         g.setStroke(new BasicStroke((float)q[6], 1, 1));
         g.draw(new java.awt.geom.QuadCurve2D.Double(q[0], q[1], q[2], q[3], q[4], q[5]));
      }

      Random r = new Random(12L);

      for (double[] q : b) {
         for (int i = 0; i < 9; i++) {
            double t = 0.25 + 0.75 * i / 8.0;
            double x = (1.0 - t) * (1.0 - t) * q[0] + 2.0 * t * (1.0 - t) * q[2] + t * t * q[4];
            double y = (1.0 - t) * (1.0 - t) * q[1] + 2.0 * t * (1.0 - t) * q[3] + t * t * q[5];
            flower(g, x + r.nextInt(44) - 22.0, y + r.nextInt(44) - 22.0, 13 + r.nextInt(13), r.nextDouble() * 6.0, r.nextDouble());
         }
      }

      for (int i = 0; i < 26; i++) {
         petal(
            g,
            r.nextDouble() * 540.0,
            380.0 + r.nextDouble() * 740.0,
            7.0 + r.nextDouble() * 8.0,
            r.nextDouble() * 6.3,
            new Color(255, 205 + r.nextInt(40), 222, 150 + r.nextInt(90))
         );
      }
   }

   private static void flower(Graphics2D g, double x, double y, double size, double turn, double tone) {
      for (int i = 0; i < 5; i++) {
         double a = turn + i * Math.PI * 2.0 / 5.0;
         petal(
            g,
            x + Math.cos(a) * size * 0.62,
            y + Math.sin(a) * size * 0.62,
            size * 0.62,
            a,
            Ui.mix(new Color(16770796), new Color(16752574), tone * 0.8 + i * 0.03)
         );
      }

      Ui.fill(g, Ui.circle(x, y, size * 0.2), new Color(14239870));
   }

   private static void petal(Graphics2D g, double x, double y, double size, double turn, Color c) {
      AffineTransform old = g.getTransform();
      g.translate(x, y);
      g.rotate(turn);
      Path2D p = new Double();
      p.moveTo(-size, 0.0);
      p.curveTo(-size * 0.4, -size * 0.95, size * 0.8, -size * 0.85, size, -size * 0.16);
      p.lineTo(size * 0.78, 0.0);
      p.lineTo(size, size * 0.16);
      p.curveTo(size * 0.8, size * 0.85, -size * 0.4, size * 0.95, -size, 0.0);
      p.closePath();
      Ui.fill(g, p, c);
      g.setTransform(old);
   }

   private interface Field {
      void at(double var1, double var3, double[] var5);
   }
}
