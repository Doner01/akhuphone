package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;

/** The microphone and the voices of friends. */
final class VoicePage {
   static final String SLIDE = "slide.";
   private static final double LEFT = 62.0;
   private static final double LONG = 416.0;
   private final Phone phone;
   private boolean tests;
   private double shown;

   VoicePage(Phone phone) {
      this.phone = phone;
   }

   void leave() {
      if (this.tests) {
         this.tests = false;
         this.phone.host.testMic(false);
      }
   }

   static int value(Host host, String key) {
      int standard = key.equals("gate") ? 50 : 100;
      try {
         return Math.clamp(Integer.parseInt(host.get(key, String.valueOf(standard))), 0, most(key));
      } catch (NumberFormatException e) {
         return standard;
      }
   }

   private static int most(String key) {
      return key.equals("gate") ? 100 : 200;
   }

   /** The mouse holds the knob of this slider. */
   void slide(String id, int x) {
      String key = id.substring(SLIDE.length());
      int most = most(key);
      int value = Math.clamp(Math.round((x - LEFT) / LONG * most), 0, most);
      // So the normal value is easy to find again.
      int normal = key.equals("gate") ? 50 : 100;
      this.phone.host.set(key, String.valueOf(Math.abs(value - normal) <= most / 50 ? normal : value));
   }

   void draw(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      double top = 138.0 - this.phone.scroll;
      double y = this.phone.card(g, "Microphone", top, 440.0);
      double now = this.phone.host.micLevel();
      if (now < 0.0) {
         // A call took the microphone, or it could not be opened.
         this.shown = 0.0;
      } else {
         this.shown = Math.max(now, this.shown - 0.05);
         this.phone.wake(50);
      }

      int gate = value(this.phone.host, "gate");
      boolean loud = now >= 0.0 && this.shown * 100.0 > gate;
      this.slider(g, "Sensitivity", "gate", now < 0.0 ? "" : Words.of(loud ? "Friends hear you" : "Too quiet"), y, this.shown, loud ? Ui.GREEN : Ui.GREY);
      Ui.text(g, Ui.fit(Words.of("Only sounds past the dot are sent"), 0, 18.5, 440.0), 48.0, y + 100.0, 0, 18.5, Ui.GREY, 0);
      line(g, y + 119.0);
      this.volume(g, "Microphone volume", "micvolume", y + 120.0);
      line(g, y + 207.0);
      this.phone.toggle(g, "Remove noise", "Fans and humming are taken out", "clean", "on", y + 208.0);
      line(g, y + 291.0);
      boolean call = this.phone.host.call() != null;
      this.tests &= !call;
      int s = this.phone.hot("testmic", 48.0, y + 308.0, 444.0, 60.0, () -> this.phone.click(() -> {
         this.tests = !this.tests && !call;
         this.phone.host.testMic(this.tests);
         this.phone.wake(50);
      }));
      boolean on = this.tests;
      Ui.raise(g, Ui.round(48.0, y + 308.0, 444.0, 60.0, 30.0), call ? Ui.GREY : (on ? Ui.RED : Ui.BLUE), s == 2 ? 1.0 : 3.0);
      Ui.text(g, Ui.fit(Words.of(on ? "Stop the test" : "Test the microphone"), 1, 22.0, 400.0), 270.0, y + 346.0, 1, 22.0, Color.WHITE, 1);
      Ui.text(g, Ui.fit(Words.of(call ? "Not during a call" : "You hear yourself. Use headphones."), 0, 18.5, 440.0), 270.0, y + 408.0, 0, 18.5, Ui.GREY, 1);
      if (this.tests) {
         this.phone.wake(100);
      }

      y = this.phone.card(g, "Voices of friends", y + 470.0, 88.0);
      this.volume(g, "Voice volume", "volume", y);
      y = this.phone.devices(g, "Microphone", "microphone", "No microphone found", this.phone.host.microphones(), y + 118.0);
      y = this.phone.devices(g, "Speaker or headphones", "output", "No speaker found", this.phone.host.speakers(), y + 30.0);
      this.phone.lines(g, y - top + 80.0, 134.0, 960.0);
      this.phone.title(g, "Voice and microphone", Ui.PAPER);
      this.phone.foot(g, Ui.PAPER);
   }

   private void volume(Graphics2D g, String name, String key, double y) {
      this.slider(g, name, key, value(this.phone.host, key) + "%", y, value(this.phone.host, key) / 200.0, Ui.BLUE);
   }

   private void slider(Graphics2D g, String name, String key, String right, double y, double full, Color colour) {
      Ui.text(g, Words.of(name), 48.0, y + 34.0, 1, 23.0, Ui.INK, 0);
      Ui.text(g, right, 492.0, y + 34.0, 1, 19.0, Ui.GREY, 2);
      int s = this.phone.hot(SLIDE + key, LEFT - 18.0, y + 44.0, LONG + 36.0, 38.0, null);
      double x = LEFT + LONG * value(this.phone.host, key) / most(key);
      Color track = Ui.night ? new Color(0x56565E) : new Color(14013916);
      Ui.asIs(() -> Ui.sink(g, Ui.round(LEFT, y + 58.5, LONG, 9.0, 4.5), track));
      if (full > 0.0) {
         Ui.fill(g, Ui.round(LEFT, y + 58.5, Math.max(9.0, LONG * full), 9.0, 4.5), colour);
      }

      Shape knob = Ui.circle(x, y + 63.0, s > 0 ? 16.0 : 14.0);
      Ui.asIs(() -> Ui.raise(g, knob, new Color(0xF4F4F6), 3.0));
   }

   private static void line(Graphics2D g, double y) {
      Ui.fill(g, new Rectangle2D.Double(48.0, y, 464.0, 1.0), Ui.LINE);
   }
}
