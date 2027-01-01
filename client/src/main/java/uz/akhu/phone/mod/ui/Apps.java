package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** The screens of the small apps: recent calls, notes, the calculator and the clock. */
final class Apps {
   private static final int NOTES = 20;
   private static final Color NIGHT = new Color(1184790);
   private static final Color KEY = new Color(3356220);
   private static final Color ORANGE = new Color(16749066);
   private final Phone phone;
   private final Calc calc = new Calc();
   private boolean timing;
   private long started;
   private long counted;
   private long left;
   private long ends;

   Apps(Phone phone) {
      this.phone = phone;
   }

   void draw(Graphics2D g, String page) {
      switch (page) {
         case "calls" -> this.calls(g);
         case "notes" -> this.notes(g);
         case "note" -> this.note(g);
         case "calc" -> this.calc(g);
         default -> this.clock(g);
      }
   }

   private static void paper(Graphics2D g, Color c) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), c);
   }

   // ---- recent calls

   private void calls(Graphics2D g) {
      paper(g, Color.WHITE);
      String why = this.phone.host.noExtras();
      List<Host.Recent> all = this.phone.host.calls();
      double y = 138.0 - this.phone.scroll;

      for (int i = 0; i < all.size(); i++) {
         Host.Recent c = all.get(i);
         if (y > 40.0 && y < 960.0) {
            boolean missed = !c.mine() && c.text().startsWith("Missed");
            int s = this.phone.hot("recent" + i, 0.0, y, 540.0, 90.0, () -> this.phone.click(() -> this.phone.dial(c.id(), false)));
            if (s > 0) {
               Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, y, 540.0, 90.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
            }

            Ui.face(g, this.phone.host.head(c.id()), c.name(), 28.0, y + 13.0, 64.0);
            if (c.online()) {
               Phone.online(g, 88.0, y + 74.0, Color.WHITE);
            }

            Ui.text(g, Ui.fit(c.name(), 2, 24.0, 250.0), 112.0, y + 41.0, 2, 24.0, missed ? Ui.RED : Ui.INK, 0);
            String what = c.text().startsWith("Call ") ? Words.of(c.mine() ? "You called, %s" : "Called you, %s", c.text().substring(5)) : Words.of(c.mine() && c.text().startsWith("Missed") ? "No answer" : c.text());
            String ago = this.phone.ago(c.time());
            Ui.text(g, Ui.fit(what, 0, 19.5, 312.0 - Ui.width(ago, 0, 19.0)), 112.0, y + 69.0, 0, 19.5, Ui.GREY, 0);
            Ui.text(g, ago, 440.0, y + 53.0, 0, 19.0, Ui.GREY, 2);
            this.phone.button(g, "again" + i, "phone", 486.0, y + 45.0, 26.0, new Color(15333613), new Color(2073928), () -> this.phone.dial(c.id(), false));
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(112.0, y + 89.0, 428.0, 1.0), Ui.LINE);
         }

         y += 90.0;
      }

      if (all.isEmpty()) {
         this.phone.empty(g, "phone", why == null ? "No calls yet" : "No calls here", why == null ? "Your calls appear here." : why);
      }

      this.phone.lines(g, all.size() * 90 + 60, 134.0, 960.0);
      this.phone.title(g, "Recents", Color.WHITE);
      this.phone.button(g, "dialpeople", "people", 490.0, 100.0, 27.0, new Color(15660287), Ui.BLUE, () -> this.phone.go("people", "", "push"));
      this.phone.foot(g, Color.WHITE);
   }

   // ---- notes

   private String saved(int i) {
      return this.phone.host.get("note." + i, "");
   }

   private void notes(Graphics2D g) {
      paper(g, Ui.PAPER);
      List<Integer> used = new ArrayList<>();
      int free = -1;
      for (int i = 0; i < NOTES; i++) {
         if (!this.saved(i).isBlank()) {
            used.add(i);
         } else if (free < 0) {
            free = i;
         }
      }

      double y = 150.0 - this.phone.scroll;
      for (int i : used) {
         if (y > 30.0 && y < 960.0) {
            int s = this.phone.hot("note" + i, 20.0, y, 500.0, 84.0, () -> this.phone.click(() -> this.phone.go("note", String.valueOf(i), "push")));
            Ui.raise(g, Ui.round(20.0, y, 500.0, 84.0, 20.0), s > 0 ? Ui.SOFT : Ui.CARD, 3.0);
            String[] parts = this.saved(i).strip().split("\n", 2);
            Ui.text(g, Ui.fit(parts[0], 2, 23.0, 455.0), 42.0, y + 37.0, 2, 23.0, Ui.INK, 0);
            String rest = parts.length > 1 ? parts[1].strip().replace('\n', ' ') : "";
            Ui.text(g, Ui.fit(rest.isEmpty() ? Words.of("No more text") : rest, 0, 20.0, 455.0), 42.0, y + 65.0, 0, 20.0, Ui.GREY, 0);
         }

         y += 96.0;
      }

      if (used.isEmpty()) {
         this.phone.empty(g, "write", "No notes yet", "Click the pen to write one.");
      }

      this.phone.lines(g, used.size() * 96 + 76, 134.0, 960.0);
      this.phone.title(g, "Notes", Ui.PAPER);
      int next = free;
      this.phone.button(g, "newnote", "write", 490.0, 100.0, 27.0, Ui.night ? new Color(0x3D3216) : new Color(16770746), Ui.night ? new Color(0xF2B632) : new Color(14257152), () -> {
         if (next < 0) {
            this.phone.note("You have " + NOTES + " notes. Delete one first.");
         } else {
            this.phone.go("note", String.valueOf(next), "push");
         }
      });
      this.phone.foot(g, Ui.PAPER);
   }

   void openNote(String i) {
      Phone.Field f = this.phone.field();
      f.s.setLength(0);
      f.s.append(this.phone.host.get("note." + i, ""));
      f.caret = f.s.length();
   }

   void saveNote(String i) {
      this.phone.host.set("note." + i, this.phone.field().s.toString().strip());
   }

   private void note(Graphics2D g) {
      paper(g, Color.WHITE);
      Phone.Field f = this.phone.field();
      this.phone.editor(g, "Write something", 140.0, 24, 28.0, 484.0, true);
      this.phone.title(g, "Note", Color.WHITE);
      this.phone.button(g, "delnote", "trash", 490.0, 100.0, 27.0, this.phone.sure.equals("note") ? Ui.RED : Ui.SOFT, this.phone.sure.equals("note") ? Color.WHITE : Ui.RED, () -> {
         if (this.phone.sure.equals("note")) {
            f.s.setLength(0);
            f.caret = 0;
            this.phone.back();
         } else {
            this.phone.sure = "note";
            this.phone.note("Click again to delete this note.");
         }
      });
      this.phone.foot(g, Color.WHITE);
   }

   // ---- calculator

   private void calc(Graphics2D g) {
      paper(g, NIGHT);
      String show = this.calc.show();
      double size = 92.0;
      while (Ui.width(show, 0, size) > 480.0) {
         size -= 4.0;
      }

      Ui.text(g, this.calc.before(), 508.0, 212.0, 0, 28.0, new Color(10000540), 2);
      Ui.text(g, show, 508.0, 308.0, 0, size, Color.WHITE, 2);
      int[] stacks = this.calc.stacks();
      if (stacks != null) {
         String[] names = {"Shulkers", "Stacks", "Items"};
         StringBuilder line = new StringBuilder();
         for (int i = 0; i < 3; i++) {
            if (stacks[i] > 0) {
               line.append(line.isEmpty() ? "" : "  ·  ").append(Words.of(names[i])).append(' ').append(stacks[i]);
            }
         }

         Ui.text(g, line.toString(), 508.0, 342.0, 0, 21.0, new Color(10000540), 2);
      }

      String keys = "cn%/789*456-123+b0.=";

      for (int i = 0; i < keys.length(); i++) {
         char key = keys.charAt(i);
         double cx = 81.0 + i % 4 * 126.0;
         double cy = 418.0 + i / 4 * 109.0;
         boolean op = i % 4 == 3;
         Color c = op ? ORANGE : (i < 3 ? new Color(10395300) : KEY);
         int s = this.phone.hot("key" + key, cx - 54.0, cy - 54.0, 108.0, 108.0, () -> this.phone.click(() -> this.calc.press(key)));
         if (s == 2) {
            Ui.sink(g, Ui.circle(cx, cy + 1.0, 49.0), c);
         } else {
            Ui.raise(g, Ui.circle(cx, cy, 51.0), s == 1 ? Ui.mix(c, Color.WHITE, 0.14) : c, 4.0);
         }

         Color ink = i < 3 ? Color.BLACK : Color.WHITE;
         if (key == 'b') {
            Icons.draw(g, "back", cx - 2.0, cy, 36.0, ink);
         } else {
            String label = key == 'c' ? "C" : (key == 'n' ? "±" : Calc.sign(key));
            Ui.text(g, label, cx, cy + 14.0, 1, 40.0, ink, 1);
         }
      }

      this.dark(g, "Calculator");
   }

   private void dark(Graphics2D g, String name) {
      this.phone.title(g, Words.of(name), NIGHT, Color.WHITE);
      this.phone.bar(g, Color.WHITE);
   }

   // ---- clock

   /** Whether the timer has just run out. */
   boolean rings(long now) {
      if (this.ends > 0L && now >= this.ends) {
         this.ends = 0L;
         this.left = 0L;
         return true;
      } else {
         return false;
      }
   }

   private static String span(long ms, boolean parts) {
      long s = ms / 1000L;
      String text = s >= 3600L ? "%d:%02d:%02d".formatted(s / 3600L, s / 60L % 60L, s % 60L) : "%02d:%02d".formatted(s / 60L, s % 60L);
      return parts ? text + ".%d".formatted(ms / 100L % 10L) : text;
   }

   /** With an icon, or with a text where no icon says it. */
   private void pillButton(Graphics2D g, String id, String icon, String label, double x, double y, double w, Color c, Runnable act) {
      int s = this.phone.hot(id, x, y, w, 62.0, () -> this.phone.click(act));
      if (s == 2) {
         Ui.sink(g, Ui.round(x, y, w, 62.0, 31.0), c);
      } else {
         Ui.raise(g, Ui.round(x, y, w, 62.0, 31.0), s == 1 ? Ui.mix(c, Color.WHITE, 0.12) : c, 3.0);
      }

      if (icon.isEmpty()) {
         Ui.text(g, Ui.fit(Words.of(label), 1, 22.0, w - 20.0), x + w / 2.0, y + 39.0, 1, 22.0, Color.WHITE, 1);
      } else {
         Icons.draw(g, icon, x + w / 2.0, y + 31.0, 32.0, Color.WHITE);
         this.phone.tip(id, label, x + w / 2.0, y);
      }
   }

   private void clock(Graphics2D g) {
      paper(g, NIGHT);
      long now = this.phone.now;
      Ui.text(g, Words.of("Stopwatch"), 28.0, 186.0, 2, 22.0, new Color(10000540), 0);
      Ui.raise(g, Ui.round(20.0, 204.0, 500.0, 270.0, 30.0), new Color(2369842), 4.0);
      long passed = this.counted + (this.timing ? now - this.started : 0L);
      Ui.text(g, span(passed, true), 270.0, 330.0, 1, 88.0, Color.WHITE, 1);
      this.pillButton(g, "watch", this.timing ? "stop" : "play", this.timing ? "Stop" : "Start", 40.0, 388.0, 222.0, this.timing ? Ui.RED : Ui.GREEN, () -> {
         if (this.timing) {
            this.counted += this.phone.now - this.started;
         }

         this.timing = !this.timing;
         this.started = this.phone.now;
      });
      this.pillButton(g, "watchreset", "reset", "Reset", 278.0, 388.0, 222.0, KEY, () -> {
         this.timing = false;
         this.counted = 0L;
      });
      Ui.text(g, Words.of("Timer"), 28.0, 532.0, 2, 22.0, new Color(10000540), 0);
      Ui.raise(g, Ui.round(20.0, 550.0, 500.0, 344.0, 30.0), new Color(2369842), 4.0);
      boolean on = this.ends > 0L;
      long rest = on ? Math.max(0L, this.ends - now) : this.left;
      Ui.text(g, span(rest + (on ? 999L : 0L), false), 270.0, 666.0, 1, 88.0, on ? ORANGE : Color.WHITE, 1);
      int[] more = new int[]{10, 60, 300, 600};
      String[] names = new String[]{"+0:10", "+1:00", "+5:00", "+10:00"};
      for (int i = 0; i < 4; i++) {
         long add = more[i] * 1000L;
         this.pillButton(g, "add" + i, "", names[i], 40.0 + i * 117.0, 716.0, 109.0, KEY, () -> {
            long most = 24L * 3600L * 1000L;
            if (this.ends > 0L) {
               this.ends = Math.min(this.ends + add, this.phone.now + most);
            } else {
               this.left = Math.min(this.left + add, most);
            }
         });
      }

      this.pillButton(g, "timer", on ? "stop" : "play", on ? "Stop" : "Start", 40.0, 806.0, 222.0, on ? Ui.RED : Ui.GREEN, () -> {
         if (this.ends > 0L) {
            this.left = Math.max(0L, this.ends - this.phone.now);
            this.ends = 0L;
         } else if (this.left > 0L) {
            this.ends = this.phone.now + this.left;
         } else {
            this.phone.note("Set a time first.");
         }
      });
      this.pillButton(g, "timerreset", "reset", "Reset", 278.0, 806.0, 222.0, KEY, () -> {
         this.ends = 0L;
         this.left = 0L;
      });
      if (this.timing) {
         this.phone.wake(100);
      } else if (on) {
         this.phone.wake(250);
      }

      this.dark(g, "Clock");
   }

   void type(String text) {
      text.chars().forEach(c -> {
         char key = c == ',' ? '.' : (char)c;
         if ("0123456789.+-*/=%".indexOf(key) >= 0) {
            this.calc.press(key);
         }
      });
   }

   void calcKey(Phone.Key k) {
      switch (k) {
         case ENTER -> this.calc.press('=');
         case BACKSPACE -> this.calc.press('b');
         case DELETE -> this.calc.press('c');
         default -> {
         }
      }
   }
}
