package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** The ringing tones, made of the note blocks of the game, and the page to choose one for everybody or for one friend. */
public final class Tones {
   /** Milliseconds between two rounds of a tone. */
   public static final int PAUSE = 1400;
   private static final int ROW = 68;
   private static final int REST = -1;
   private static final Tone[] ALL = new Tone[]{
      new Tone("bell", "Bell", "bell", 200, 19, 23, 19, 23, 19, 23),
      new Tone("chime", "Chime", "chime", 190, 12, 16, 19, 24, 19, 16),
      new Tone("harp", "Harp", "harp", 170, 7, 12, 16, 19, 16, 12, 7),
      new Tone("pling", "Pling", "pling", 140, 17, 17, REST, 17, 17, REST, 22),
      new Tone("bit", "Retro", "bit", 110, 12, 17, 21, 24, 21, 17, 12, 17, 21, 24),
      new Tone("xylophone", "Xylophone", "xylophone", 130, 12, 14, 16, 19, 21, 19, 16, 14, 12),
      new Tone("flute", "Flute", "flute", 260, 14, 18, 21, 18, 14),
      new Tone("banjo", "Banjo", "banjo", 120, 7, 11, 14, 19, 14, 11, 7, 11, 14, 19)
   };
   private final Phone phone;

   /** A note is a click of a note block, from 0 to 24, or a rest. */
   public record Tone(String id, String name, String sound, int each, int... notes) {
   }

   Tones(Phone phone) {
      this.phone = phone;
   }

   public static Tone byId(String id) {
      for (Tone tone : ALL) {
         if (tone.id.equals(id)) {
            return tone;
         }
      }

      return ALL[0];
   }

   /** The tone of this caller: their own, or else the one for everybody. */
   public static Tone of(Host host, String caller) {
      String own = host.get("ring." + caller, "");
      return byId(own.isEmpty() ? host.get("ring", "bell") : own);
   }

   /** How the tone of this friend is called on the profile. */
   static String chosen(Host host, String friend) {
      return Words.of(friend.isEmpty() || !host.get("ring." + friend, "").isEmpty() ? of(host, friend).name : "As for everybody");
   }

   void draw(Graphics2D g) {
      String who = this.phone.page.arg();
      String key = who.isEmpty() ? "ring" : "ring." + who;
      String now = this.phone.host.get(key, who.isEmpty() ? "bell" : "");
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      double y = 150.0 - this.phone.scroll;
      double top = y;
      Ui.text(g, Ui.fit(who.isEmpty() ? Words.of("For all calls") : Words.of("When %s calls", this.phone.who(who)[0]), 1, 20.0, 450.0), 44.0, y + 22.0, 1, 20.0, Ui.GREY, 0);
      y += 38.0;
      int rows = ALL.length + (who.isEmpty() ? 0 : 1);
      FriendPages.card(g, y, rows * ROW);
      if (!who.isEmpty()) {
         this.row(g, "tonenone", "As for everybody", now.isEmpty(), y, true, () -> {
            this.phone.host.set(key, "");
            this.phone.host.tone(this.phone.host.get("ring", "bell"));
         });
         y += ROW;
      }

      for (int i = 0; i < ALL.length; i++) {
         Tone tone = ALL[i];
         this.row(g, "tone" + tone.id, tone.name, tone.id.equals(now), y, i < ALL.length - 1, () -> {
            this.phone.host.set(key, tone.id);
            this.phone.host.tone(tone.id);
         });
         y += ROW;
      }

      boolean silent = !this.phone.host.get("sound", "on").equals("on") || this.phone.host.get("quiet", "off").equals("on");
      if (silent) {
         Ui.text(g, Ui.fit(Words.of("The sounds of the phone are off now."), 0, 19.0, 480.0), 270.0, y + 36.0, 0, 19.0, Ui.GREY, 1);
      }

      this.phone.lines(g, y - top + 76.0, 134.0, 960.0);
      this.phone.title(g, "Ringing tone", Ui.PAPER);
      this.phone.foot(g, Ui.PAPER);
   }

   private void row(Graphics2D g, String id, String label, boolean on, double y, boolean line, Runnable act) {
      if (y > 60.0 && y < 960.0) {
         int s = this.phone.hot(id, 24.0, y, 492.0, ROW, () -> this.phone.click(act));
         if (s > 0) {
            Ui.fill(g, Ui.round(28.0, y + 4.0, 484.0, 60.0, 20.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
         }

         Icons.draw(g, "music", 61.0, y + 34.0, 26.0, on ? Ui.BLUE : Ui.GREY);
         Ui.text(g, Ui.fit(Words.of(label), 1, 22.0, 350.0), 98.0, y + 42.0, 1, 22.0, Ui.INK, 0);
         if (on) {
            Icons.draw(g, "check", 480.0, y + 34.0, 25.0, Ui.BLUE);
         }

         if (line) {
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(98.0, y + 67.0, 418.0, 1.0), Ui.LINE);
         }
      }
   }
}
