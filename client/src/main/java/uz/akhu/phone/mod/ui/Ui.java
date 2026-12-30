package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D.Double;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Ui {
   static final int REGULAR = 0;
   static final int MEDIUM = 1;
   static final int SEMI = 2;
   static final int LEFT = 0;
   static final int CENTER = 1;
   static final int RIGHT = 2;
   static final Color BLUE = new Color(686847);
   static final Color GREEN = new Color(3196762);
   static final Color RED = new Color(16726832);
   static final Color INK = new Color(1118484);
   static final Color GREY = new Color(7171444);
   static final Color LINE = new Color(14606051);
   static final Color SOFT = new Color(15329773);
   static final Color PAPER = new Color(15987703);
   /** A card that lies on PAPER. */
   static final Color CARD = new Color(16777214);
   private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
   private static final Font[] BASE = new Font[]{load("regular"), load("medium"), load("semibold")};
   private static final Map<Long, Font> FONTS = new HashMap<>();
   static boolean block = false;
   private static final Font BLOCK = load("monocraft").deriveFont(100.0F);
   private static final double UNIT = BLOCK.createGlyphVector(FRC, "H").getVisualBounds().getHeight() / 7.0;
   /** How far fat block letters are drawn twice. A whole pixel would fill the holes of 0, M and B. */
   private static final double BOLD = 0.5;
   private static final Map<Integer, Ui.Letter> LETTERS = new HashMap<>();
   private static BufferedImage emoji;
   private static final Map<String, Integer> EMOJI = new HashMap<>();
   private static final Set<Integer> STARTS = new HashSet<>();
   private static final String[] GLYPHS = new String[Emoji.NAMES.length];
   private static final Map<String, List<int[]>> SEGMENTS = new HashMap<>(512);

   static {
      loadEmoji();
   }

   private static void loadEmoji() {
      try (InputStream in = Ui.class.getResourceAsStream("/assets/akhuphone/emoji.png")) {
         if (in != null) {
            emoji = ImageIO.read(in);
         }
      } catch (IOException var2) {
         emoji = null;
      }

      for (int i = 0; i < Emoji.NAMES.length; i++) {
         StringBuilder s = new StringBuilder();

         for (String part : Emoji.NAMES[i].split("-")) {
            s.appendCodePoint(Integer.parseInt(part, 16));
         }

         GLYPHS[i] = s.toString();
         STARTS.add(s.codePointAt(0));
         EMOJI.put(plain(GLYPHS[i]), i);
      }
   }

   /** The same emoji without the "show as picture" mark and without a skin tone. */
   private static String plain(String s) {
      return s.codePoints()
         .filter(c -> c != 0xFE0F && !tone(c))
         .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
         .toString();
   }

   private static boolean tone(int c) {
      return c >= 0x1F3FB && c <= 0x1F3FF;
   }

   /** Where the sign that starts at i ends: a letter, or a whole emoji with all its parts. */
   static int after(String s, int i) {
      if (i >= s.length()) {
         return s.length();
      }

      int end = i + Character.charCount(s.codePointAt(i));

      while (end < s.length()) {
         int n = s.codePointAt(end);
         if (n == 0xFE0F || tone(n)) {
            end += Character.charCount(n);
         } else if (n == 0x200D && end + 1 < s.length()) {
            end += 1 + Character.charCount(s.codePointAt(end + 1));
         } else {
            break;
         }
      }

      return end;
   }

   /** Where the sign that ends at i starts. */
   static int before(String s, int i) {
      int at = 0;

      while (after(s, at) < i) {
         at = after(s, at);
      }

      return at;
   }

   static String emojiGlyph(int cell) {
      return GLYPHS[cell];
   }

   static double emojiWidth(double size) {
      return size * 1.26;
   }

   static void emoji(Graphics2D g, int cell, double x, double y, double size) {
      if (emoji == null || cell < 0) {
         return;
      }

      double h = size * 1.12;
      double w = size * 1.12;
      double sx = cell % Emoji.COLS * (double)Emoji.CELL;
      double sy = cell / Emoji.COLS * (double)Emoji.CELL;
      Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.drawImage(
         emoji,
         (int)Math.round(x),
         (int)Math.round(y - h * 0.92),
         (int)Math.round(x + w),
         (int)Math.round(y + h * 0.08),
         (int)sx,
         (int)sy,
         (int)sx + Emoji.CELL,
         (int)sy + Emoji.CELL,
         null
      );
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
   }

   private static List<int[]> segments(String s) {
      List<int[]> out = new ArrayList<>();
      int i = 0;
      int at = 0;

      while (i < s.length()) {
         int end = after(s, i);
         if (STARTS.contains(s.codePointAt(i)) && EMOJI.containsKey(plain(s.substring(i, end)))) {
            if (i > at) {
               out.add(new int[]{0, at, i});
            }

            out.add(new int[]{1, i, end});
            at = end;
         }

         i = end;
      }

      if (at < s.length()) {
         out.add(new int[]{0, at, s.length()});
      }

      return out;
   }

   private static List<int[]> cached(String s) {
      List<int[]> all = SEGMENTS.get(s);
      if (all == null) {
         if (SEGMENTS.size() > 512) {
            SEGMENTS.clear();
         }

         SEGMENTS.put(s, all = segments(s));
      }

      return all;
   }

   private Ui() {
   }

   private static Font load(String name) {
      try {
         Font var2;
         try (InputStream in = Ui.class.getResourceAsStream("/assets/akhuphone/font/" + (name.equals("monocraft") ? "" : "inter-") + name + ".ttf")) {
            var2 = Font.createFont(0, in);
         }

         return var2;
      } catch (Exception var6) {
         return new Font("SansSerif", name.equals("regular") ? 0 : 1, 12);
      }
   }

   static Font font(int weight, double size) {
      return FONTS.computeIfAbsent(
         weight * 100000L + Math.round(size * 10.0),
         k -> BASE[weight]
            .deriveFont(
               Map.of(
                  TextAttribute.SIZE,
                  (float)size,
                  TextAttribute.KERNING,
                  TextAttribute.KERNING_ON,
                  TextAttribute.TRACKING,
                  size > 60.0 ? -0.035F : (size > 30.0 ? -0.02F : -0.008F)
               )
            )
      );
   }

   static Graphics2D graphics(BufferedImage img) {
      Graphics2D g = img.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      return g;
   }

   /** For a whole screen: pages are made for 540 x 960 and drawn as sharp as the picture is big. */
   static Graphics2D page(BufferedImage img) {
      Graphics2D g = graphics(img);
      g.scale(img.getWidth() / 540.0, img.getHeight() / 960.0);
      return g;
   }

   static Color alpha(Color c, double a) {
      return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int)Math.round(c.getAlpha() * Math.clamp(a, 0.0, 1.0)));
   }

   static Color mix(Color a, Color b, double t) {
      t = Math.clamp(t, 0.0, 1.0);
      return new Color(
         (int)Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
         (int)Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
         (int)Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t)
      );
   }

   private static List<Object[]> runs(String s, Font f) {
      List<Object[]> out = new ArrayList<>();
      int at = 0;

      while (at < s.length()) {
         boolean own = f.canDisplay(s.codePointAt(at));
         int end = at;

         while (end < s.length() && f.canDisplay(s.codePointAt(end)) == own) {
            end += Character.charCount(s.codePointAt(end));
         }

         out.add(new Object[]{s.substring(at, end), own ? f : new Font("Dialog", 0, 1).deriveFont(f.getSize2D())});
         at = end;
      }

      return out;
   }

   private static double unit(double size) {
      double u = size / 11.75;
      return u < 3.0 ? Math.round(u * 2.0) / 2.0 : Math.round(u);
   }

   private static Shape strong(Shape s) {
      Area a = new Area(s);
      a.add(new Area(new BasicStroke(0.22F, 2, 0).createStrokedShape(s)));
      return a;
   }

   private static Ui.Letter letter(int c) {
      return LETTERS.computeIfAbsent(c, k -> {
         if (c == 32) {
            return new Ui.Letter(null, 4.0);
         } else if (c != 105 && c != 108) {
            boolean own = BLOCK.canDisplay(c);
            Shape s = (own ? BLOCK : new Font("Dialog", 0, 100)).createGlyphVector(FRC, Character.toString(c)).getOutline();
            Rectangle2D b = s.getBounds2D();
            double k1 = own ? 1.0 / UNIT : 0.085;
            AffineTransform t = AffineTransform.getScaleInstance(k1, k1);
            t.translate(-b.getX(), 0.0);
            return new Ui.Letter(strong(t.createTransformedShape(s)), (double)(Math.max(1L, Math.round(b.getWidth() * k1)) + 1L));
         } else {
            Area a = new Area(c == 105 ? new Rectangle(0, -7, 1, 1) : new Rectangle(0, -7, 1, 6));
            a.add(new Area(c == 105 ? new Rectangle(0, -5, 1, 5) : new Rectangle(1, -1, 1, 1)));
            return new Ui.Letter(strong(a), c == 105 ? 2.0 : 3.0);
         }
      });
   }

   static double width(String s, int weight, double size) {
      double w = 0.0;

      for (int[] seg : cached(s)) {
         if (seg[0] == 1) {
            w += emojiWidth(size);
            continue;
         }

         String part = s.substring(seg[1], seg[2]);
         if (block) {
            w += part.codePoints().mapToDouble(c -> letter(c).step + (weight == 2 ? BOLD : 0.0)).sum() * unit(size);
         } else {
            Font f = font(weight, size);
            if (f.canDisplayUpTo(part) < 0) {
               w += f.getStringBounds(part, FRC).getWidth();
            } else {
               for (Object[] r : runs(part, f)) {
                  w += ((Font)r[1]).getStringBounds((String)r[0], FRC).getWidth();
               }
            }
         }
      }

      return w;
   }

   /** While true the phone lies on its side, so icons and centred texts turn in their places. */
   static boolean tilt;

   static void text(Graphics2D g, String s, double x, double y, int weight, double size, Color colour, int align) {
      if (tilt && align == 1) {
         tilt = false;
         AffineTransform old = g.getTransform();
         g.rotate(Math.PI / 2.0, x, y - size * 0.36);
         text(g, s, x, y, weight, size, colour, align);
         g.setTransform(old);
         tilt = true;
         return;
      }

      Color c = ink(colour);
      if (drawn != null) {
         drawn.add(s);
      }

      if (!s.isEmpty()) {
         double total = width(s, weight, size);
         double at = align == 1 ? x - total / 2.0 : (align == 2 ? x - total : x);
         if (spans != null) {
            spans.add(new Ui.Span(s, at, at + total));
         }

         for (int[] seg : cached(s)) {
            String part = s.substring(seg[1], seg[2]);
            if (seg[0] == 1) {
               // In the middle of the capital letters, not above them.
               double cap = block ? 7.0 * unit(size) : size * 0.727;
               emoji(g, EMOJI.get(plain(part)), at + size * 0.07, y - cap / 2.0 + size * 0.47, size);
               at += emojiWidth(size);
            } else if (!part.isEmpty()) {
               g.setColor(c);
               if (block) {
                  double p = unit(size);
                  at = Math.round(at);
                  double yy = Math.round(y);

                  for (int k : part.codePoints().toArray()) {
                     Ui.Letter l = letter(k);
                     AffineTransform t = new AffineTransform(p, 0.0, 0.0, p, at, yy);
                     if (l.shape != null) {
                        g.fill(t.createTransformedShape(l.shape));
                        if (weight == 2) {
                           t.translate(BOLD, 0.0);
                           g.fill(t.createTransformedShape(l.shape));
                        }
                     }

                     at += (l.step + (weight == 2 ? BOLD : 0.0)) * p;
                  }
               } else {
                  for (Object[] r : runs(part, font(weight, size))) {
                     g.setFont((Font)r[1]);
                     g.drawString((String)r[0], (float)at, (float)y);
                     at += ((Font)r[1]).getStringBounds((String)r[0], FRC).getWidth();
                  }
               }
            }
         }
      }
   }

   static String fit(String s, int weight, double size, double max) {
      s = s.replace('\n', ' ');
      if (width(s, weight, size) <= max) {
         return s;
      } else {
         int n = s.length();

         while (n > 0 && width(s.substring(0, n).stripTrailing() + "…", weight, size) > max) {
            n = before(s, n);
         }

         return s.substring(0, n).stripTrailing() + "…";
      }
   }

   static List<int[]> wrap(String s, int weight, double size, double max) {
      List<int[]> out = new ArrayList<>();
      int start = 0;
      int space = -1;
      int i = 0;

      while (i < s.length()) {
         int c = s.codePointAt(i);
         int next = after(s, i);
         if (c == 10) {
            out.add(new int[]{start, i});
            start = next;
            space = -1;
         } else if (c == 32) {
            space = next;
         } else if (i > start && width(s.substring(start, next), weight, size) > max) {
            int cut = space > start ? space : i;
            out.add(new int[]{start, cut});
            start = cut;
            space = -1;
            continue;
         }

         i = next;
      }

      out.add(new int[]{start, s.length()});
      return out;
   }

   static Shape round(double x, double y, double w, double h, double r) {
      return new Double(x, y, w, h, r * 2.0, r * 2.0);
   }

   static Shape circle(double cx, double cy, double r) {
      return new java.awt.geom.Ellipse2D.Double(cx - r, cy - r, r * 2.0, r * 2.0);
   }

   static Shape squircle(double cx, double cy, double size) {
      Path2D p = new java.awt.geom.Path2D.Double();

      for (int i = 0; i < 120; i++) {
         double a = i * Math.PI / 60.0;
         double c = Math.cos(a);
         double s = Math.sin(a);
         double x = cx + Math.signum(c) * Math.pow(Math.abs(c), 0.42) * size / 2.0;
         double y = cy + Math.signum(s) * Math.pow(Math.abs(s), 0.42) * size / 2.0;
         if (i == 0) {
            p.moveTo(x, y);
         } else {
            p.lineTo(x, y);
         }
      }

      p.closePath();
      return p;
   }

   /** While true, papers become dark and inks light. Colours like blue or red stay. */
   static boolean night;
   /** Tests can put a set here to see every text that is drawn. */
   static Set<String> drawn;
   /** And here where every text begins and ends, from left to right. */
   static List<Ui.Span> spans;

   record Span(String text, double from, double to) {
   }

   private static boolean neutral(Color c) {
      int most = Math.max(c.getRed(), Math.max(c.getGreen(), c.getBlue()));
      return most - Math.min(c.getRed(), Math.min(c.getGreen(), c.getBlue())) < 40;
   }

   private static double bright(Color c) {
      return (c.getRed() * 0.3 + c.getGreen() * 0.59 + c.getBlue() * 0.11) / 255.0;
   }

   private static Color grey(double k, int alpha) {
      int v = (int)Math.round(Math.clamp(k, 0.0, 1.0) * 255.0);
      return new Color(v, v, Math.min(255, v + 5), alpha);
   }

   /** The colour of a surface, for the day or the night. */
   static Color paper(Color c) {
      if (!night || !neutral(c)) {
         return c;
      } else if (c.equals(PAPER)) {
         return grey(0.045, 255);
      } else if (c.equals(CARD)) {
         return grey(0.13, 255);
      } else if (bright(c) > 0.6) {
         return grey(0.075 + (1.0 - bright(c)) * 0.95, c.getAlpha());
      } else {
         return c.getAlpha() < 128 ? new Color(255, 255, 255, Math.min(255, c.getAlpha() * 3 / 2)) : c;
      }
   }

   /** The colour of a text or an icon, for the day or the night. */
   static Color ink(Color c) {
      return !night || !neutral(c) || bright(c) > 0.62 ? c : grey(0.96 - bright(c) * 0.6, c.getAlpha());
   }

   /** Draws something whose colours are right already. */
   static void asIs(Runnable what) {
      boolean before = night;
      night = false;
      try {
         what.run();
      } finally {
         night = before;
      }
   }

   static void fill(Graphics2D g, Shape s, Paint c) {
      g.setPaint(c instanceof Color plain ? paper(plain) : c);
      g.fill(s);
   }

   /**
    * A surface that stands out. The light comes from above: a soft shadow lies below it, the colour gets a little darker
    * on the way down, and the upper edge is bright. "lift" is how far it stands out.
    */
   static void raise(Graphics2D g, Shape s, Color colour, double lift) {
      Color c = paper(colour);
      if (s instanceof java.awt.geom.RoundRectangle2D || s instanceof java.awt.geom.Ellipse2D) {
         Rectangle2D b = s.getBounds2D();
         double r = s instanceof java.awt.geom.RoundRectangle2D round ? round.getArcWidth() : -1.0;
         once(g, "raise " + r + " " + c.getRGB() + " " + lift + " " + night, b.getX(), b.getY(), b.getWidth(), b.getHeight(), lift * 2.0 + 2.0,
            on -> lift(on, r < 0.0 ? new java.awt.geom.Ellipse2D.Double(0.0, 0.0, b.getWidth(), b.getHeight()) : new Double(0.0, 0.0, b.getWidth(), b.getHeight(), r, r), c, lift));
      } else {
         lift(g, s, c, lift);
      }
   }

   private static final long MOST = 7_000_000L;
   private static long kept;
   private static final java.util.LinkedHashMap<String, BufferedImage> MADE = new java.util.LinkedHashMap<>(64, 0.75F, true);

   /**
    * Draws something that looks the same every time. It is made once, with 0, 0 as its upper left corner, and copied
    * after that, so shadows and lights cost nothing when a page moves.
    */
   static void once(Graphics2D g, String what, double x, double y, double w, double h, double around, java.util.function.Consumer<Graphics2D> how) {
      AffineTransform at = g.getTransform();
      double k = at.getScaleX();
      if (at.getShearX() != 0.0 || at.getShearY() != 0.0 || k <= 0.0 || k != at.getScaleY() || w * h * k * k > MOST / 3.0) {
         g.translate(x, y);
         how.accept(g);
         g.setTransform(at);
         return;
      }

      String key = what + " " + (float)w + " " + (float)h + " " + (float)k;
      int edge = (int)Math.ceil(around * k);
      BufferedImage made = MADE.get(key);
      if (made == null) {
         made = new BufferedImage((int)Math.ceil(w * k) + edge * 2 + 1, (int)Math.ceil(h * k) + edge * 2 + 1, BufferedImage.TYPE_INT_ARGB_PRE);
         Graphics2D on = graphics(made);
         on.translate(edge, edge);
         on.scale(k, k);
         how.accept(on);
         on.dispose();
         MADE.put(key, made);
         kept += (long)made.getWidth() * made.getHeight();
         java.util.Iterator<BufferedImage> old = MADE.values().iterator();
         while (kept > MOST && old.hasNext()) {
            BufferedImage gone = old.next();
            if (gone != made) {
               old.remove();
               kept -= (long)gone.getWidth() * gone.getHeight();
            }
         }
      }

      g.setTransform(new AffineTransform());
      g.drawImage(made, (int)Math.round(at.getTranslateX() + x * k) - edge, (int)Math.round(at.getTranslateY() + y * k) - edge, null);
      g.setTransform(at);
   }

   private static void lift(Graphics2D g, Shape s, Color c, double lift) {
      if (c.getAlpha() > 235) {
         under(g, s, lift);
      }

      Rectangle2D b = s.getBounds2D();
      boolean white = bright(c) > 0.9;
      Color top = mix(c, Color.WHITE, white ? 0.6 : (bright(c) < 0.3 ? 0.055 : 0.14));
      Color low = white ? mix(c, new Color(0xE2E4EE), 0.3) : mix(c, Color.BLACK, 0.09);
      g.setPaint(down(b.getY(), new Color(top.getRed(), top.getGreen(), top.getBlue(), c.getAlpha()), b.getMaxY(), new Color(low.getRed(), low.getGreen(), low.getBlue(), c.getAlpha())));
      g.fill(s);
      if (!white) {
         edge(g, s, bright(c) < 0.3 ? 46 : 105);
      }
   }

   /** The soft shadow below something. */
   static void under(Graphics2D g, Shape s, double lift) {
      AffineTransform old = g.getTransform();
      g.translate(0.0, lift * 0.6);
      for (int i = 3; i > 0; i--) {
         g.setColor(new Color(0, 0, 0, night ? 38 : 13));
         g.setStroke(new BasicStroke((float)(lift * i * 0.75), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
         g.draw(s);
      }

      g.setTransform(old);
   }

   /** The light on the upper edge of something. */
   static void edge(Graphics2D g, Shape s, int alpha) {
      Rectangle2D b = s.getBounds2D();
      g.setStroke(new BasicStroke(1.3F));
      g.setPaint(down(b.getY(), new Color(255, 255, 255, alpha), b.getY() + Math.min(b.getHeight() * 0.55, 26.0), new Color(255, 255, 255, 0)));
      g.draw(s);
   }

   /** A surface that lies deeper: the upper edge throws a shadow into it. */
   static void sink(Graphics2D g, Shape s, Color colour) {
      fill(g, s, colour);
      double y = s.getBounds2D().getY();
      g.setPaint(down(y, new Color(0, 0, 0, night ? 80 : 30), y + 9.0, new Color(0, 0, 0, 0)));
      g.fill(s);
   }

   static void shadow(Graphics2D g, Shape s, double size, double strength) {
      for (int i = 6; i > 0; i--) {
         g.setColor(new Color(0, 0, 0, (int)Math.round(255.0 * strength / 6.0)));
         g.setStroke(new BasicStroke((float)(size * i / 3.0), 1, 1));
         g.translate(0.0, size / 4.0);
         g.draw(s);
         g.translate(0.0, -size / 4.0);
      }
   }

   static GradientPaint down(double y0, Color a, double y1, Color b) {
      return new GradientPaint(0.0F, (float)y0, a, 0.0F, (float)y1, b);
   }

   static BufferedImage cover(BufferedImage src, int w, int h) {
      double k = Math.max((double)w / src.getWidth(), (double)h / src.getHeight());
      BufferedImage at = src;
      int cw = (int)Math.min((long)src.getWidth(), Math.round(w / k));
      int ch = (int)Math.min((long)src.getHeight(), Math.round(h / k));
      int x = (src.getWidth() - cw) / 2;

      int y;
      for (y = (src.getHeight() - ch) / 2; cw > w * 2 && ch > h * 2; ch /= 2) {
         at = draw(at, x, y, cw, ch, cw / 2, ch / 2);
         y = 0;
         x = 0;
         cw /= 2;
      }

      return draw(at, x, y, cw, ch, w, h);
   }

   private static BufferedImage draw(BufferedImage src, int x, int y, int cw, int ch, int w, int h) {
      BufferedImage out = new BufferedImage(w, h, 3);
      Graphics2D g = graphics(out);
      g.drawImage(src, 0, 0, w, h, x, y, x + cw, y + ch, null);
      g.dispose();
      return out;
   }

   static void picture(Graphics2D g, BufferedImage img, double x, double y, double w, double h, double r) {
      g.setPaint(new TexturePaint(img, new java.awt.geom.Rectangle2D.Double(x, y, w, h)));
      g.fill(round(x, y, w, h, r));
   }

   static void face(Graphics2D g, BufferedImage face, String name, double x, double y, double size) {
      Shape s = new java.awt.geom.Ellipse2D.Double(x, y, size, size);
      if (face == null) {
         float hue = Math.floorMod(name.hashCode() * 31, 360) / 360.0F;
         once(g, "face " + hue + " " + night, x, y, size, size, 12.0, on -> {
            Shape round = new java.awt.geom.Ellipse2D.Double(0.0, 0.0, size, size);
            under(on, round, Math.min(4.0, size / 30.0 + 1.0));
            fill(on, round, new GradientPaint(0.0F, 0.0F, Color.getHSBColor(hue, 0.42F, 0.93F), 0.0F, (float)size, Color.getHSBColor(hue + 0.05F, 0.62F, 0.74F)));
            on.setPaint(down(0.0, new Color(255, 255, 255, 70), size * 0.5, new Color(255, 255, 255, 0)));
            on.fill(new java.awt.geom.Ellipse2D.Double(size * 0.12, size * 0.03, size * 0.76, size * 0.5));
            edge(on, round, 120);
         });
         text(g, name.isEmpty() ? "?" : name.substring(0, after(name, 0)).toUpperCase(java.util.Locale.ROOT), x + size / 2.0, y + size * 0.66, 2, size * 0.46, Color.WHITE, 1);
      } else {
         under(g, s, Math.min(4.0, size / 30.0 + 1.0));
         Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
         g.setPaint(new TexturePaint(face, new java.awt.geom.Rectangle2D.Double(x, y, size, size)));
         g.fill(s);
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
         g.setStroke(new BasicStroke(1.0F));
         g.setColor(new Color(0, 0, 0, 30));
         g.draw(s);
      }
   }

   private record Letter(Shape shape, double step) {
   }
}
