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
   private static final Color NONE = new Color(0, 0, 0, 0);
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
      this.phone.button(g, id, icon, x, 90.0, 19.0, on ? Color.WHITE : NONE, on ? Ui.INK : Color.WHITE, act);
   }

   /** What belongs to the picture and stays when the buttons go: the grid and the seconds of the timer. */
   void view(Graphics2D g) {
      if (this.phone.host.get("grid", "off").equals("on")) {
         for (int i = 1; i < 3; i++) {
            Ui.fill(g, new Rectangle(540 * i / 3 - 1, 0, 2, 960), new Color(255, 255, 255, 90));
            Ui.fill(g, new Rectangle(0, 960 * i / 3 - 1, 540, 2), new Color(255, 255, 255, 90));
         }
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

   /** The buttons at the top. Returns whether the filters are open. */
   boolean draw(Graphics2D g) {
      boolean grid = this.phone.host.get("grid", "off").equals("on");
      int timer = this.timer();
      this.tool(g, "rotate", "rotate", 362.0, this.phone.wide(), this.phone::rotate);
      this.tool(g, "timerset", "clock", 408.0, timer > 0, () -> this.phone.host.set("timer", timer == 0 ? "3" : (timer == 3 ? "10" : "0")));
      if (timer > 0) {
         Ui.text(g, String.valueOf(timer), 408.0, 127.0, 2, 16.0, Color.WHITE, 1);
      }

      this.tool(g, "grid", "grid", 454.0, grid, () -> this.phone.host.set("grid", grid ? "off" : "on"));
      this.tool(g, "filters", "magic", 500.0, this.open || !this.filter().equals("none"), () -> this.open = !this.open);
      if (this.open) {
         this.filters(g);
      }

      return this.open;
   }

   private void filters(Graphics2D g) {
      Ui.fill(g, Ui.round(98.0, 774.0, 344.0, 46.0, 23.0), new Color(20, 20, 24, 95));
      for (int i = 0; i < FILTERS.length; i++) {
         String name = (String)FILTERS[i][0];
         double x = 126.0 + i * 48.0;
         boolean on = name.equals(this.filter());
         int s = this.phone.hot("filter" + name, x - 24.0, 774.0, 48.0, 46.0, () -> this.phone.click(() -> this.phone.host.set("filter", name)));
         if (on) {
            Ui.fill(g, Ui.circle(x, 797.0, 19.0), Color.WHITE);
         }

         Ui.fill(g, Ui.circle(x, 797.0, s > 0 ? 17.0 : 15.5), Ui.down(781.0, new Color((Integer)FILTERS[i][2]), 813.0, new Color((Integer)FILTERS[i][3])));
         if (on && !Ui.tilt) {
            Ui.text(g, Words.of((String)FILTERS[i][1]), 270.0, 762.0, 1, 17.0, Color.WHITE, 1);
         }
      }
   }
}
