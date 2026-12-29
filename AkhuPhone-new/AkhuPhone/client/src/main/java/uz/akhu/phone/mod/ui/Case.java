package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.image.BufferedImage;

public final class Case {
   private static final int RED = 20;
   private static final int BLACK = 12;
   public static final int EDGE = 32;
   public static final int W = 604;
   public static final int H = 1024;

   private Case() {
   }

   public static BufferedImage front(int rgb) {
      Color c = new Color(rgb);
      BufferedImage img = new BufferedImage(604, 1024, 3);
      Graphics2D g = Ui.graphics(img);
      Shape hole = Ui.round(32.0, 32.0, 540.0, 960.0, 5.0);
      ring(g, Ui.round(0.0, 0.0, 604.0, 1024.0, 5.0), hole, Ui.down(0.0, Ui.mix(c, Color.WHITE, 0.05), 1024.0, Ui.mix(c, Color.BLACK, 0.05)));
      ring(g, Ui.round(20.0, 20.0, 564.0, 984.0, 4.0), hole, new Color(328966));
      g.dispose();
      return img;
   }

   public static BufferedImage side(int rgb) {
      BufferedImage img = new BufferedImage(604, 1024, 3);
      Graphics2D g = Ui.graphics(img);
      Color c = new Color(rgb);
      Ui.fill(g, Ui.round(0.0, 0.0, 604.0, 1024.0, 5.0), Ui.down(0.0, Ui.mix(c, Color.BLACK, 0.3), 1024.0, Ui.mix(c, Color.BLACK, 0.5)));
      g.dispose();
      return img;
   }

   private static void ring(Graphics2D g, Shape out, Shape hole, Paint p) {
      Area a = new Area(out);
      a.subtract(new Area(hole));
      Ui.fill(g, a, p);
   }
}
