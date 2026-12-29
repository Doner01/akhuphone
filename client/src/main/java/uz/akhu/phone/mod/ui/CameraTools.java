package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** What the camera can do besides taking a picture: filters, the grid and the self-timer. */
final class CameraTools {
   /** The saved name, what the player reads, and two colours for the button. */
   private static final Object[][] FILTERS = new Object[][]{
      {"none", "Normal", 0x7FB3FF, 0x5C9A3B},
      {"vivid", "Vivid", 0xFF3B6B, 0x2B6BFF},
      {"warm", "Warm", 0xFFC46B, 0xE8743B},
      {"cold", "Cold", 0xA8E0FF, 0x3B6BC8},
      {"sepia", "Old photo look", 0xD9B98A, 0x7A5A34},
      {"mono", "Black and white", 0xE8E8E8, 0x333333},
      {"night", "Night", 0x3C4470, 0xB8D8A0}
   };
   private static final Color GLASS = new Color(20, 20, 24, 170);
   private final Phone phone;
   private boolean open;
   private long shootAt;

   CameraTools(Phone phone) {
      this.phone = phone;
   }

   private String filter() {
      return this.phone.host.get("filter", "none");
   }

   private int timer() {
      String saved = this.phone.host.get("timer", "0");
      return saved.equals("3") || saved.equals("10") ? Integer.parseInt(saved) : 0;
   }

   /** Nobody wants a picture taken after leaving the camera. */
   void stop() {
      this.shootAt = 0L;
   }

   /** The shutter: takes the picture now, starts the timer, or stops it. */
   void shutter() {
      if (this.shootAt > 0L) {
         this.shootAt = 0L;
      } else if (this.timer() == 0) {
         this.phone.shoot();
      } else {
         this.shootAt = this.phone.now + this.timer() * 1000L;
      }
   }

   private void tool(Graphics2D g, String id, String icon, double x, boolean on, Runnable act) {
      this.phone.button(g, id, icon, x, 96.0, 24.0, on ? Color.WHITE : GLASS, on ? Ui.INK : Color.WHITE, act);
   }

   void draw(Graphics2D g) {
      boolean grid = this.phone.host.get("grid", "off").equals("on");
      if (grid) {
         for (int i = 1; i < 3; i++) {
            Ui.fill(g, new Rectangle(540 * i / 3 - 1, 0, 2, 960), new Color(255, 255, 255, 90));
            Ui.fill(g, new Rectangle(0, 960 * i / 3 - 1, 540, 2), new Color(255, 255, 255, 90));
         }
      }

      int timer = this.timer();
      this.tool(g, "timerset", "clock", 382.0, timer > 0, () -> this.phone.host.set("timer", timer == 0 ? "3" : (timer == 3 ? "10" : "0")));
      if (timer > 0) {
         Ui.text(g, String.valueOf(timer), 382.0, 142.0, 2, 19.0, Color.WHITE, 1);
      }

      this.tool(g, "rotate", "rotate", 326.0, this.phone.wide(), this.phone::rotate);
      this.tool(g, "grid", "grid", 438.0, grid, () -> this.phone.host.set("grid", grid ? "off" : "on"));
      this.tool(g, "filters", "magic", 494.0, this.open || !this.filter().equals("none"), () -> this.open = !this.open);
      if (this.open) {
         this.filters(g);
      }

      if (this.shootAt > 0L) {
         long left = this.shootAt - this.phone.now;
         if (left <= 0L) {
            this.shootAt = 0L;
            this.phone.shoot();
         } else {
            double beat = left % 1000L / 1000.0;
            Ui.text(g, String.valueOf((left + 999L) / 1000L), 270.0, 480.0, 2, 150.0 + 50.0 * beat, new Color(255, 255, 255, 120 + (int)(130.0 * beat)), 1);
            this.phone.wake(33);
         }
      }
   }

   private void filters(Graphics2D g) {
      Ui.fill(g, Ui.round(20.0, 566.0, 500.0, 104.0, 28.0), GLASS);
      for (int i = 0; i < FILTERS.length; i++) {
         String name = (String)FILTERS[i][0];
         double x = 60.0 + i * 70.0;
         boolean on = name.equals(this.filter());
         int s = this.phone.hot("filter" + name, x - 34.0, 570.0, 68.0, 66.0, () -> this.phone.click(() -> this.phone.host.set("filter", name)));
         if (on) {
            Ui.fill(g, Ui.circle(x, 603.0, 28.0), Color.WHITE);
         }

         Ui.fill(g, Ui.circle(x, 603.0, s > 0 ? 25.0 : 23.5), Ui.down(580.0, new Color((Integer)FILTERS[i][2]), 626.0, new Color((Integer)FILTERS[i][3])));
         if (on && !Ui.tilt) {
            Ui.text(g, Words.of((String)FILTERS[i][1]), 270.0, 659.0, 1, 18.5, Color.WHITE, 1);
         }
      }
   }
}
