package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.Arc2D.Double;

final class Icons {
   private Icons() {
   }

   static void draw(Graphics2D g0, String name, double cx, double cy, double size, Color colour) {
      Color c = Ui.ink(colour);
      Graphics2D g = (Graphics2D)g0.create();
      if (Ui.tilt) {
         g.rotate(Math.PI / 2.0, cx, cy);
      }

      g.translate(cx - size / 2.0, cy - size / 2.0);
      g.scale(size / 24.0, size / 24.0);
      g.setColor(c);
      pen(g, 2.0);
      switch (name) {
         case "phone":
            g.rotate(Math.toRadians(-135.0), 12.0, 12.0);
            handset(g);
            break;
         case "end":
            handset(g);
            break;
         case "video": {
            g.fill(Ui.round(1.5, 5.5, 14.0, 13.0, 3.6));
            Path2D p = path(17.0, 10.2, 21.2, 7.2, 21.2, 16.8, 17.0, 13.8);
            g.fill(p);
            pen(g, 1.6);
            g.draw(p);
            break;
         }
         case "camera":
         case "flip": {
            Area a = new Area(Ui.round(1.5, 6.0, 21.0, 14.5, 3.6));
            a.add(new Area(new BasicStroke(2.0F, 1, 1).createStrokedShape(path(8.6, 4.6, 15.4, 4.6, 17.0, 8.0, 7.0, 8.0))));
            a.add(new Area(path(8.6, 4.6, 15.4, 4.6, 17.0, 8.0, 7.0, 8.0)));
            if (name.equals("camera")) {
               a.subtract(new Area(Ui.circle(12.0, 13.2, 4.9)));
               a.add(new Area(Ui.circle(12.0, 13.2, 3.2)));
               g.fill(a);
            } else {
               Stroke s = new BasicStroke(1.7F, 1, 1);

               for (int i = 0; i < 2; i++) {
                  a.subtract(new Area(s.createStrokedShape(new Double(7.9, 9.1, 8.2, 8.2, 20.0, 130.0, 0))));
                  a.subtract(new Area(path(6.1, 12.2, 10.6, 12.6, 7.4, 8.9)));
                  a.transform(AffineTransform.getRotateInstance(Math.PI, 12.0, 13.2));
               }

               g.fill(a);
            }
            break;
         }
         case "message": {
            Area a = new Area(new java.awt.geom.Ellipse2D.Double(1.8, 2.8, 20.4, 16.8));
            Path2D p = new java.awt.geom.Path2D.Double();
            p.moveTo(4.4, 14.5);
            p.quadTo(5.2, 19.4, 2.9, 21.4);
            p.quadTo(7.6, 21.4, 10.4, 18.6);
            p.closePath();
            a.add(new Area(p));
            g.fill(a);
            break;
         }
         case "dots":
            boolean tilt = Ui.tilt;
            Ui.tilt = false;
            draw(g, "message", 12.0, 12.0, 24.0, c);
            Ui.tilt = tilt;
            g.setColor(new Color(2472016));

            for (int i = -1; i < 2; i++) {
               g.fill(Ui.circle(12.0 + i * 4.7, 11.2, 1.45));
            }
            break;
         case "gear": {
            Area a = new Area(Ui.circle(12.0, 12.0, 7.6));

            for (int i = 0; i < 8; i++) {
               Area t = new Area(Ui.round(10.0, 1.6, 4.0, 6.0, 1.3));
               t.transform(AffineTransform.getRotateInstance(i * Math.PI / 4.0, 12.0, 12.0));
               a.add(t);
            }

            a.subtract(new Area(Ui.circle(12.0, 12.0, 3.5)));
            g.fill(a);
            break;
         }
         case "person":
         case "people":
            boolean two = name.equals("people");
            if (two) {
               g.setColor(Ui.alpha(c, 0.6));
               g.fill(Ui.circle(16.8, 8.6, 3.2));
               g.fill(new Double(10.6, 13.6, 12.4, 12.4, 0.0, 180.0, 1));
               g.setColor(c);
            }

            double x = two ? 9.0 : 12.0;
            g.fill(Ui.circle(x, 7.6, 4.0));
            g.fill(new Double(x - 7.8, 13.0, 15.6, 15.6, 0.0, 180.0, 1));
            break;
         case "picture":
            g.draw(Ui.round(2.5, 4.0, 19.0, 16.0, 3.6));
            g.fill(Ui.circle(8.0, 9.2, 1.8));
            g.draw(open(3.4, 17.0, 8.8, 12.9, 12.2, 15.8, 16.2, 11.4, 20.8, 15.8));
            break;
         case "mic":
         case "micoff":
            g.fill(Ui.round(8.6, 2.0, 6.8, 12.0, 3.4));
            g.draw(new Double(5.0, 4.4, 14.0, 13.6, 180.0, 180.0, 0));
            g.draw(open(12.0, 18.2, 12.0, 21.6));
            g.draw(open(8.6, 21.8, 15.4, 21.8));
            if (name.equals("micoff")) {
               slash(g);
            }
            break;
         case "speaker":
         case "speakeroff": {
            Path2D p = path(3.0, 9.4, 6.6, 9.4, 11.4, 5.0, 11.4, 19.0, 6.6, 14.6, 3.0, 14.6);
            g.fill(p);
            pen(g, 1.4);
            g.draw(p);
            pen(g, 2.0);
            g.draw(new Double(9.4, 8.2, 7.6, 7.6, -50.0, 100.0, 0));
            g.draw(new Double(6.2, 4.4, 15.2, 15.2, -50.0, 100.0, 0));
            if (name.equals("speakeroff")) {
               slash(g);
            }
            break;
         }
         case "bell":
         case "belloff": {
            Path2D p = new java.awt.geom.Path2D.Double();
            p.moveTo(12.0, 2.6);
            p.curveTo(16.6, 2.6, 18.0, 6.0, 18.2, 9.6);
            p.curveTo(18.4, 13.4, 19.4, 14.6, 20.6, 16.4);
            p.lineTo(3.4, 16.4);
            p.curveTo(4.6, 14.6, 5.6, 13.4, 5.8, 9.6);
            p.curveTo(6.0, 6.0, 7.4, 2.6, 12.0, 2.6);
            g.fill(p);
            pen(g, 1.2);
            g.draw(p);
            g.fill(new Double(9.2, 15.6, 5.6, 5.8, 180.0, 180.0, 1));
            if (name.equals("belloff")) {
               slash(g);
            }
            break;
         }
         case "lock":
            g.fill(Ui.round(4.6, 10.4, 14.8, 11.0, 3.0));
            g.draw(new Double(7.8, 3.0, 8.4, 9.0, 0.0, 180.0, 0));
            g.draw(open(7.8, 7.6, 7.8, 11.0));
            g.draw(open(16.2, 7.6, 16.2, 11.0));
            break;
         case "back":
            pen(g, 2.6);
            g.draw(open(15.4, 3.6, 7.4, 12.0, 15.4, 20.4));
            break;
         case "next":
            pen(g, 2.4);
            g.draw(open(8.6, 4.6, 15.8, 12.0, 8.6, 19.4));
            break;
         case "up":
            pen(g, 2.8);
            g.draw(open(12.0, 20.0, 12.0, 4.4));
            g.draw(open(5.4, 11.0, 12.0, 4.4, 18.6, 11.0));
            break;
         case "check":
            pen(g, 2.8);
            g.draw(open(4.4, 12.6, 9.8, 18.0, 19.6, 6.6));
            break;
         case "pin": {
            Area a = new Area(Ui.circle(12.0, 9.4, 7.2));
            a.add(new Area(path(5.6, 12.6, 18.4, 12.6, 12.0, 22.0, 12.0, 22.0)));
            a.subtract(new Area(Ui.circle(12.0, 9.4, 2.9)));
            g.fill(a);
            break;
         }
         case "star": {
            Path2D p = new java.awt.geom.Path2D.Double();
            for (int i = 0; i < 10; i++) {
               double a = Math.PI * (i / 5.0 - 0.5);
               double r = i % 2 == 0 ? 10.0 : 4.6;
               if (i == 0) {
                  p.moveTo(12.0 + r * Math.cos(a), 12.6 + r * Math.sin(a));
               } else {
                  p.lineTo(12.0 + r * Math.cos(a), 12.6 + r * Math.sin(a));
               }
            }

            p.closePath();
            g.fill(p);
            break;
         }
         case "grid":
            pen(g, 1.9);
            g.draw(Ui.round(3.0, 3.0, 18.0, 18.0, 3.4));
            g.draw(open(9.0, 3.4, 9.0, 20.6));
            g.draw(open(15.0, 3.4, 15.0, 20.6));
            g.draw(open(3.4, 9.0, 20.6, 9.0));
            g.draw(open(3.4, 15.0, 20.6, 15.0));
            break;
         case "magic":
            pen(g, 1.8);
            g.draw(Ui.circle(12.0, 8.4, 5.6));
            g.draw(Ui.circle(8.4, 14.8, 5.6));
            g.draw(Ui.circle(15.6, 14.8, 5.6));
            break;
         case "save":
            pen(g, 2.4);
            g.draw(open(12.0, 3.6, 12.0, 14.6));
            g.draw(open(7.2, 10.0, 12.0, 14.8, 16.8, 10.0));
            g.draw(open(4.0, 16.0, 4.0, 20.4, 20.0, 20.4, 20.0, 16.0));
            break;
         case "rotate":
            pen(g, 2.0);
            g.draw(Ui.round(2.6, 8.4, 8.6, 13.2, 2.2));
            g.draw(new java.awt.geom.Arc2D.Double(6.6, 5.0, 13.0, 15.0, 0.0, 92.0, 0));
            g.fill(path(16.2, 12.0, 23.0, 12.0, 19.6, 16.6, 19.6, 16.6));
            break;
         case "play":
            g.fill(path(6.5, 3.6, 20.6, 12.0, 6.5, 20.4, 6.5, 12.0));
            break;
         case "stop":
            g.fill(Ui.round(5.0, 5.0, 14.0, 14.0, 3.0));
            break;
         case "dot":
            g.fill(Ui.circle(12.0, 12.0, 7.0));
            break;
         case "clock":
            pen(g, 2.4);
            g.draw(Ui.circle(12.0, 12.0, 9.4));
            g.draw(open(12.0, 6.6, 12.0, 12.0, 16.0, 14.4));
            break;
         case "games":
            g.fill(Ui.round(1.5, 6.5, 21.0, 11.5, 5.7));
            g.fill(Ui.circle(5.4, 15.6, 3.7));
            g.fill(Ui.circle(18.6, 15.6, 3.7));
            g.setComposite(java.awt.AlphaComposite.DstOut);
            g.fill(Ui.round(4.8, 10.9, 5.8, 1.9, 0.6));
            g.fill(Ui.round(6.75, 8.95, 1.9, 5.8, 0.6));
            g.fill(Ui.circle(15.4, 13.2, 1.25));
            g.fill(Ui.circle(18.2, 10.6, 1.25));
            g.setComposite(java.awt.AlphaComposite.SrcOver);
            break;
         case "bricks":
            g.fill(Ui.round(2.0, 13.0, 6.2, 6.2, 1.5));
            g.fill(Ui.round(8.9, 13.0, 6.2, 6.2, 1.5));
            g.fill(Ui.round(15.8, 13.0, 6.2, 6.2, 1.5));
            g.fill(Ui.round(8.9, 6.1, 6.2, 6.2, 1.5));
            break;
         case "calc":
            for (int i = 0; i < 9; i++) {
               g.fill(Ui.circle(5.0 + i % 3 * 7.0, 5.0 + i / 3 * 7.0, 2.5));
            }
            break;
         case "snake":
            pen(g, 3.6);
            g.draw(open(4.0, 19.0, 12.0, 19.0, 12.0, 12.0, 5.0, 12.0, 5.0, 5.0, 14.0, 5.0));
            g.fill(Ui.circle(19.6, 5.0, 2.4));
            break;
         case "tiles":
            g.fill(Ui.round(2.5, 2.5, 8.6, 8.6, 2.2));
            g.fill(Ui.round(12.9, 12.9, 8.6, 8.6, 2.2));
            g.setColor(Ui.alpha(c, 0.55));
            g.fill(Ui.round(12.9, 2.5, 8.6, 8.6, 2.2));
            g.fill(Ui.round(2.5, 12.9, 8.6, 8.6, 2.2));
            break;
         case "reset": {
            pen(g, 2.6);
            g.draw(new Double(4.0, 4.4, 16.0, 16.0, 60.0, 290.0, 0));
            g.fill(path(11.4, 0.8, 18.4, 4.9, 11.6, 9.4, 11.4, 5.0));
            break;
         }
         case "copy":
            pen(g, 2.1);
            g.draw(Ui.round(8.6, 8.2, 12.0, 13.0, 2.8));
            g.draw(open(15.6, 4.6, 14.6, 3.2, 5.6, 3.2, 3.6, 5.2, 3.6, 15.0, 5.0, 16.4));
            break;
         case "more":
            for (int i = -1; i < 2; i++) {
               g.fill(Ui.circle(12.0 + i * 6.6, 12.0, 2.3));
            }
            break;
         case "reply":
         case "forward": {
            if (name.equals("forward")) {
               g.translate(24.0, 0.0);
               g.scale(-1.0, 1.0);
            }

            pen(g, 2.4);
            g.draw(open(9.4, 4.8, 3.4, 10.6, 9.4, 16.4));
            Path2D p = open(4.4, 10.6, 13.0, 10.6);
            p.curveTo(18.4, 10.6, 20.8, 13.6, 20.8, 19.4);
            g.draw(p);
            break;
         }
         case "map":
            pen(g, 2.0);
            g.draw(path(2.6, 6.2, 8.8, 3.6, 15.2, 6.2, 21.4, 3.6, 21.4, 17.8, 15.2, 20.4, 8.8, 17.8, 2.6, 20.4));
            g.draw(open(8.8, 4.0, 8.8, 17.4));
            g.draw(open(15.2, 6.6, 15.2, 20.0));
            break;
         case "news":
            g.draw(Ui.round(3.0, 4.0, 18.0, 16.4, 3.2));
            g.fill(Ui.round(6.4, 7.6, 5.4, 5.2, 1.0));
            g.draw(open(14.8, 8.4, 17.6, 8.4));
            g.draw(open(14.8, 12.2, 17.6, 12.2));
            g.draw(open(6.8, 16.4, 17.6, 16.4));
            break;
         case "globe":
            pen(g, 1.9);
            g.draw(Ui.circle(12.0, 12.0, 9.2));
            g.draw(new java.awt.geom.Ellipse2D.Double(7.8, 2.8, 8.4, 18.4));
            g.draw(open(3.6, 9.0, 20.4, 9.0));
            g.draw(open(3.6, 15.0, 20.4, 15.0));
            break;
         case "insta":
            pen(g, 2.1);
            g.draw(Ui.round(3.2, 3.2, 17.6, 17.6, 5.2));
            g.draw(Ui.circle(12.0, 12.0, 4.1));
            g.fill(Ui.circle(16.9, 7.1, 1.3));
            break;
         case "reload":
            pen(g, 2.2);
            g.draw(new java.awt.geom.Arc2D.Double(4.4, 4.4, 15.2, 15.2, 40.0, 290.0, 0));
            g.fill(path(20.6, 3.6, 20.6, 10.4, 13.8, 10.4));
            break;
         case "flag":
            pen(g, 2.4);
            g.draw(open(5.4, 3.4, 5.4, 21.0));
            g.fill(path(6.4, 4.0, 20.2, 4.0, 16.6, 8.8, 20.2, 13.6, 6.4, 13.6));
            break;
         case "music":
            pen(g, 2.2);
            g.draw(open(9.2, 17.6, 9.2, 5.4, 19.4, 3.4, 19.4, 15.6));
            g.fill(new java.awt.geom.Ellipse2D.Double(3.4, 14.8, 6.8, 5.6));
            g.fill(new java.awt.geom.Ellipse2D.Double(13.6, 12.8, 6.8, 5.6));
            break;
         case "skull": {
            Area a = new Area(new java.awt.geom.Ellipse2D.Double(3.0, 2.4, 18.0, 15.0));
            a.add(new Area(Ui.round(7.4, 13.0, 9.2, 8.4, 1.8)));
            a.subtract(new Area(Ui.circle(8.4, 10.4, 2.3)));
            a.subtract(new Area(Ui.circle(15.6, 10.4, 2.3)));
            a.subtract(new Area(new Rectangle2D.Double(10.0, 17.6, 1.0, 4.0)));
            a.subtract(new Area(new Rectangle2D.Double(13.0, 17.6, 1.0, 4.0)));
            g.fill(a);
            break;
         }
         case "target":
            pen(g, 2.0);
            g.draw(Ui.circle(12.0, 12.0, 6.6));
            g.fill(Ui.circle(12.0, 12.0, 2.6));
            g.draw(open(12.0, 1.8, 12.0, 5.4));
            g.draw(open(12.0, 18.6, 12.0, 22.2));
            g.draw(open(1.8, 12.0, 5.4, 12.0));
            g.draw(open(18.6, 12.0, 22.2, 12.0));
            break;
         case "minus":
            pen(g, 2.4);
            g.draw(open(4.0, 12.0, 20.0, 12.0));
            break;
         case "list":
            pen(g, 2.4);
            for (int i = 0; i < 3; i++) {
               g.fill(Ui.circle(4.4, 6.0 + i * 6.0, 1.5));
               g.draw(open(9.0, 6.0 + i * 6.0, 20.4, 6.0 + i * 6.0));
            }
            break;
         case "plus":
            pen(g, 2.4);
            g.draw(open(12.0, 4.0, 12.0, 20.0));
            g.draw(open(4.0, 12.0, 20.0, 12.0));
            break;
         case "close":
            pen(g, 2.4);
            g.draw(open(5.4, 5.4, 18.6, 18.6));
            g.draw(open(18.6, 5.4, 5.4, 18.6));
            break;
         case "search":
            pen(g, 2.2);
            g.draw(Ui.circle(10.4, 10.4, 6.6));
            g.draw(open(15.4, 15.4, 20.6, 20.6));
            break;
         case "write":
            g.draw(open(12.6, 4.0, 6.6, 4.0, 4.0, 6.6, 4.0, 17.4, 6.6, 20.0, 17.4, 20.0, 20.0, 17.4, 20.0, 11.4));
            pen(g, 3.0);
            g.draw(open(10.4, 13.6, 19.6, 4.4));
            break;
         case "trash":
            g.draw(open(4.0, 6.4, 20.0, 6.4));
            g.draw(open(9.0, 6.0, 9.6, 3.0, 14.4, 3.0, 15.0, 6.0));
            g.draw(open(5.8, 6.6, 6.8, 21.0, 17.2, 21.0, 18.2, 6.6));
            g.draw(open(10.0, 10.4, 10.2, 17.0));
            g.draw(open(14.0, 10.4, 13.8, 17.0));
            break;
         case "smile":
            g.draw(Ui.circle(12.0, 12.0, 9.4));
            g.fill(Ui.circle(8.6, 9.6, 1.5));
            g.fill(Ui.circle(15.4, 9.6, 1.5));
            g.draw(new Double(7.0, 7.6, 10.0, 9.6, 200.0, 140.0, 0));
            break;
         case "case":
            pen(g, 2.6);
            g.draw(Ui.round(6.0, 2.4, 12.0, 19.2, 2.2));
            g.fill(Ui.round(10.0, 17.2, 4.0, 1.8, 0.9));
            break;
         case "send": {
            Path2D p = path(3.0, 11.0, 21.0, 3.0, 14.0, 21.0, 11.0, 13.4);
            g.fill(p);
            pen(g, 1.6);
            g.draw(p);
            break;
         }
         case "brush": {
            pen(g, 3.4);
            g.draw(open(20.0, 4.0, 12.4, 12.2));
            Path2D p = new java.awt.geom.Path2D.Double();
            p.moveTo(10.8, 12.4);
            p.curveTo(5.0, 11.6, 6.6, 18.4, 2.6, 20.2);
            p.curveTo(8.0, 22.6, 14.0, 20.4, 12.6, 14.2);
            p.closePath();
            g.fill(p);
            break;
         }
         default:
            throw new IllegalArgumentException(name);
      }

      g.dispose();
   }

   private static void pen(Graphics2D g, double w) {
      g.setStroke(new BasicStroke((float)w, 1, 1));
   }

   private static Path2D open(double... p) {
      Path2D out = new java.awt.geom.Path2D.Double();
      out.moveTo(p[0], p[1]);

      for (int i = 2; i < p.length; i += 2) {
         out.lineTo(p[i], p[i + 1]);
      }

      return out;
   }

   private static Path2D path(double... p) {
      Path2D out = open(p);
      out.closePath();
      return out;
   }

   private static void handset(Graphics2D g) {
      Area a = new Area(new BasicStroke(4.4F, 0, 1).createStrokedShape(new Double(0.6, 9.6, 22.8, 17.0, 32.0, 116.0, 0)));

      for (int s = -1; s < 2; s += 2) {
         Area end = new Area(Ui.round(12.0 + s * 8.1 - 3.0, 10.6, 6.0, 6.4, 1.9));
         end.transform(AffineTransform.getRotateInstance(Math.toRadians(s * 12), 12.0 + s * 8.1, 13.8));
         a.add(end);
      }

      g.fill(a);
   }

   private static void slash(Graphics2D g) {
      pen(g, 2.2);
      g.draw(open(3.4, 3.0, 20.6, 21.4));
   }
}
