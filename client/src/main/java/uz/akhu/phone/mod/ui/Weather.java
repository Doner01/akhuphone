package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Area;

/** What the sky of the world does: the weather, the moon, and how long it stays light or dark. */
final class Weather {
   private static final long DAY = 24000L;
   /** From here to there a bed works without rain. */
   private static final long DUSK = 12542L;
   private static final long DAWN = 23460L;
   /** A minute of real time. */
   private static final long SOON = 1200L;
   private static final String[] MOONS = new String[]{
      "Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"
   };
   private static final Color LIGHT = new Color(0xFFD75E);
   private static final Color GREY = new Color(255, 255, 255, 190);
   private final Phone phone;
   private long before = -1L;

   Weather(Phone phone) {
      this.phone = phone;
   }

   static boolean night(long time) {
      long now = Math.floorMod(time, DAY);
      return now >= DUSK && now < DAWN;
   }

   /** Ticks until it gets dark, or light again. */
   static long left(long time) {
      return Math.floorMod((night(time) ? DAWN : DUSK) - time, DAY);
   }

   /** The clock of the world: a day starts at six. */
   static String clock(long time) {
      long now = Math.floorMod(time + 6000L, DAY);
      return "%02d:%02d".formatted(now / 1000L, now % 1000L * 60L / 1000L);
   }

   private static String until(long time) {
      long seconds = left(time) / 20L;
      return Words.of(night(time) ? "Morning in %s" : "Night in %s", "%d:%02d".formatted(seconds / 60L, seconds % 60L));
   }

   private static String name(String sky) {
      return Words.of(switch (sky) {
         case "rain" -> "Rain";
         case "snow" -> "Snow";
         case "storm" -> "Thunderstorm";
         case "cloud" -> "Clouds";
         case "none" -> "No weather here";
         default -> "Clear sky";
      });
   }

   /** True once, when one minute of light is left. A jump of the time, after a sleep or in another world, does not count. */
   boolean warns() {
      Host.Sky sky = this.phone.host.sky();
      long was = this.before;
      this.before = sky == null ? -1L : sky.time();
      if (sky == null || was < 0L || sky.time() <= was || sky.time() - was > 200L || !this.phone.host.get("nightwarning", "off").equals("on")) {
         return false;
      }

      return !night(was) && !night(sky.time()) && left(was) > SOON && left(sky.time()) <= SOON;
   }

   /** The strip on the home screen. */
   void strip(Graphics2D g) {
      Host.Sky sky = this.phone.host.sky();
      if (sky != null) {
         int s = this.phone.hot("weather", 28.0, 742.0, 484.0, 54.0, () -> this.phone.click(() -> this.phone.go("weather", "", "zoom")));
         this.phone.glass(g, Ui.round(28.0, 742.0, 484.0, 54.0, 27.0), new Color(255, 255, 255, s > 0 ? 70 : 46));
         picture(g, sky, 60.0, 769.0, 0.19);
         Ui.text(g, Ui.fit(name(sky.sky()), 1, 20.0, 190.0), 90.0, 776.0, 1, 20.0, Color.WHITE, 0);
         Ui.text(g, Ui.fit(until(sky.time()), 1, 20.0, 210.0), 488.0, 776.0, 1, 20.0, Color.WHITE, 2);
      }
   }

   void draw(Graphics2D g) {
      Host.Sky sky = this.phone.host.sky();
      boolean dark = sky == null || night(sky.time());
      boolean wet = sky != null && !sky.sky().equals("clear") && !sky.sky().equals("none");
      Color top = dark ? new Color(0x0B1230) : wet ? new Color(0x4A5A70) : new Color(0x2F7FD6);
      Color low = dark ? new Color(0x2C3566) : wet ? new Color(0x8494A8) : new Color(0x8CC8F5);
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.down(0.0, top, 960.0, low));
      if (sky == null) {
         Ui.text(g, Words.of("Enter a world to see its weather."), 270.0, 480.0, 1, 22.0, Color.WHITE, 1);
      } else {
         picture(g, sky, 270.0, 250.0, 1.0);
         Ui.text(g, clock(sky.time()), 270.0, 436.0, 1, 92.0, Color.WHITE, 1);
         Ui.text(g, name(sky.sky()), 270.0, 480.0, 1, 27.0, Color.WHITE, 1);
         String where = Words.of("Day %s", sky.time() / DAY) + (sky.place().isEmpty() ? "" : "  ·  " + sky.place());
         Ui.text(g, Ui.fit(where, 0, 21.0, 480.0), 270.0, 512.0, 0, 21.0, GREY, 1);
         card(g, 548.0, until(sky.time()), dark || sky.sky().equals("storm") ? "You can sleep in a bed now" : "Monsters come out in the dark");
         int moon = (int)Math.floorMod(sky.time() / DAY, 8L);
         card(g, 652.0, Words.of(MOONS[moon]), moon == 0 ? "Most slimes in the swamps" : moon == 4 ? "No slimes in the swamps" : "Full moon brings the most slimes");
      }

      boolean on = this.phone.host.get("nightwarning", "off").equals("on");
      int s = this.phone.hot("nightwarning", 24.0, 756.0, 492.0, 90.0, () -> this.phone.click(() -> this.phone.host.set("nightwarning", on ? "off" : "on")));
      card(g, 756.0, Words.of("Night warning"), "A banner one minute before dark");
      if (s > 0) {
         Ui.fill(g, Ui.round(24.0, 756.0, 492.0, 90.0, 24.0), new Color(255, 255, 255, 20));
      }

      Phone.knob(g, on, 782.0);
      this.phone.title(g, Words.of("Weather"), top, Color.WHITE);
      Icons.draw(g, "back", 30.0, 100.0, 32.0, Color.WHITE);
      this.phone.bar(g, Color.WHITE);
      this.phone.wake(500);
   }

   private static void card(Graphics2D g, double y, String a, String b) {
      Ui.fill(g, Ui.round(24.0, y, 492.0, 90.0, 24.0), new Color(0, 0, 0, 60));
      Ui.text(g, a, 48.0, y + 39.0, 1, 24.0, Color.WHITE, 0);
      Ui.text(g, Ui.fit(Words.of(b), 0, 19.0, 440.0), 48.0, y + 68.0, 0, 19.0, GREY, 0);
   }

   private static void picture(Graphics2D g, Host.Sky sky, double x, double y, double size) {
      java.awt.geom.AffineTransform old = g.getTransform();
      g.translate(x, y);
      g.scale(size, size);
      boolean covered = !sky.sky().equals("clear") && !sky.sky().equals("none");
      if (covered) {
         g.translate(0.0, -14.0);
      }

      double sx = covered ? 42.0 : 0.0;
      double sy = covered ? -34.0 : 0.0;
      if (!night(sky.time())) {
         Ui.fill(g, Ui.circle(sx, sy, 78.0), new Color(255, 215, 94, 60));
         Ui.fill(g, Ui.circle(sx, sy, 58.0), LIGHT);
      } else {
         moon(g, (int)Math.floorMod(sky.time() / DAY, 8L), sx, sy);
      }

      if (covered) {
         Color cloud = new Color(sky.sky().equals("storm") ? 0xB9C2D0 : 0xF2F5FA);
         Area shape = new Area(Ui.round(-88.0, -6.0, 176.0, 56.0, 28.0));
         shape.add(new Area(Ui.circle(-34.0, -6.0, 38.0)));
         shape.add(new Area(Ui.circle(22.0, -16.0, 48.0)));
         Ui.fill(g, shape, cloud);
         for (int i = 0; i < 3 && !sky.sky().equals("cloud"); i++) {
            double at = -50.0 + i * 50.0;
            if (sky.sky().equals("snow")) {
               Ui.fill(g, Ui.circle(at, i == 1 ? 90.0 : 72.0, 9.0), Color.WHITE);
            } else if (i == 1 && sky.sky().equals("storm")) {
               java.awt.Polygon flash = new java.awt.Polygon(new int[]{8, -18, -2, -12, 22, 4, 16}, new int[]{54, 88, 88, 118, 78, 78, 54}, 7);
               Ui.fill(g, flash, LIGHT);
            } else {
               Ui.fill(g, Ui.round(at - 5.0, 62.0, 10.0, 34.0, 5.0), new Color(0x7FC4FF));
            }
         }
      }

      g.setTransform(old);
   }

   /** The light part of the moon. It wanes from the full one, which is the first. */
   private static void moon(Graphics2D g, int phase, double x, double y) {
      double r = 58.0;
      Ui.fill(g, Ui.circle(x, y, r), new Color(255, 255, 255, 40));
      if (phase == 4) {
         return;
      }

      Area light = new Area(Ui.circle(x, y, r));
      if (phase != 0) {
         boolean waning = phase < 4;
         Area half = new Area(new java.awt.geom.Rectangle2D.Double(waning ? x - r : x, y - r, r, r * 2.0));
         int from = waning ? phase : 8 - phase;
         double wide = from == 2 ? 0.0 : r * 0.6;
         Area middle = new Area(new java.awt.geom.Ellipse2D.Double(x - wide, y - r, wide * 2.0, r * 2.0));
         if (from == 1) {
            half.add(middle);
         } else {
            half.subtract(middle);
         }

         light.intersect(half);
      }

      Ui.fill(g, light, new Color(0xF4F1DE));
   }
}
