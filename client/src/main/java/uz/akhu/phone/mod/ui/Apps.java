package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The screens of the small apps: recent calls, notes, the calculator and the games. */
final class Apps {
   private static final int NOTES = 20;
   private static final long STEP = 140L;
   private static final Color NIGHT = new Color(1184790);
   private static final Color KEY = new Color(3356220);
   private static final Color ORANGE = new Color(16749066);
   private final Phone phone;
   private final Calc calc = new Calc();
   private final Random random = new Random();
   private Snake snake;
   private boolean running;
   private long stepped;
   private Twenty twenty;
   private Blocks blocks;
   private boolean timing;
   private long started;
   private long counted;
   private long left;
   private long ends;

   Apps(Phone phone) {
      this.phone = phone;
   }

   static boolean game(String page) {
      return page.equals("snake") || page.equals("2048") || page.equals("blocks");
   }

   void draw(Graphics2D g, String page) {
      switch (page) {
         case "calls" -> this.calls(g);
         case "notes" -> this.notes(g);
         case "note" -> this.note(g);
         case "calc" -> this.calc(g);
         case "clock" -> this.clock(g);
         case "blocks" -> this.blocks(g);
         case "snake" -> this.snake(g);
         default -> this.twenty(g);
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
            Ui.text(g, what, 112.0, y + 69.0, 0, 19.5, Ui.GREY, 0);
            Ui.text(g, this.phone.ago(c.time()), 440.0, y + 53.0, 0, 19.0, Ui.GREY, 2);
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
            Ui.fill(g, Ui.round(20.0, y, 500.0, 84.0, 20.0), s > 0 ? Ui.SOFT : Ui.CARD);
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
      this.phone.button(g, "newnote", "write", 490.0, 100.0, 27.0, new Color(16770746), new Color(14257152), () -> {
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
      String s = f.s.toString();
      List<int[]> rows = Ui.wrap(s, 0, 23.5, 484.0);
      int row = 0;
      for (int i = 0; i < rows.size(); i++) {
         if (f.caret >= rows.get(i)[0]) {
            row = i;
         }
      }

      int show = 24;
      int first = Math.clamp(row - show + 1L, 0, Math.max(0, rows.size() - show));
      this.phone.hot("field", 0.0, 140.0, 540.0, 780.0, () -> this.phone.caret(f, rows, first, 28.0, 144.0, 31.0));

      for (int i = 0; i < Math.min(show, rows.size() - first); i++) {
         int[] r = rows.get(first + i);
         double y = 170.0 + i * 31.0;
         boolean head = r[0] <= s.length() && s.lastIndexOf('\n', Math.max(0, r[0] - 1)) < 0 && first + i == 0;
         Ui.text(g, s.substring(r[0], r[1]), 28.0, y, head ? 2 : 0, 23.5, Ui.INK, 0);
         if (first + i == row && this.phone.blink()) {
            double x = 28.0 + Ui.width(s.substring(r[0], Math.min(f.caret, r[1])), head ? 2 : 0, 23.5);
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(Math.round(x), y - 19.0, 2.0, 24.0), Ui.BLUE);
         }
      }

      if (s.isEmpty()) {
         Ui.text(g, Words.of("Write something"), 34.0, 170.0, 0, 23.5, new Color(8750477), 0);
      }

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

      Ui.text(g, this.calc.before(), 508.0, 226.0, 0, 28.0, new Color(10000540), 2);
      Ui.text(g, show, 508.0, 322.0, 0, size, Color.WHITE, 2);
      String keys = "cn%/789*456-123+b0.=";

      for (int i = 0; i < keys.length(); i++) {
         char key = keys.charAt(i);
         double cx = 81.0 + i % 4 * 126.0;
         double cy = 418.0 + i / 4 * 109.0;
         boolean op = i % 4 == 3;
         Color c = op ? ORANGE : (i < 3 ? new Color(10395300) : KEY);
         int s = this.phone.hot("key" + key, cx - 54.0, cy - 54.0, 108.0, 108.0, () -> this.phone.click(() -> this.calc.press(key)));
         Ui.fill(g, Ui.circle(cx, cy, s == 2 ? 48.0 : 51.0), s > 0 ? Ui.mix(c, Color.WHITE, 0.2) : c);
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

   // ---- games

   private int best(String game, int score) {
      int best;
      try {
         best = Integer.parseInt(this.phone.host.get("best." + game, "0"));
      } catch (NumberFormatException e) {
         best = 0;
      }

      if (score > best) {
         this.phone.host.set("best." + game, String.valueOf(score));
      }

      return Math.max(best, score);
   }

   /** Closing the phone stops the snake, so nobody loses while somebody attacks them. */
   void pause() {
      this.running = false;
   }

   private void snake(Graphics2D g) {
      paper(g, NIGHT);
      if (this.snake == null) {
         this.snake = new Snake(this.random);
      }

      if (this.running) {
         for (int i = 0; i < 3 && this.phone.now - this.stepped >= STEP; i++) {
            this.stepped += STEP;
            this.snake.step();
         }

         if (this.phone.now - this.stepped >= STEP) {
            this.stepped = this.phone.now;
         }

         this.running = !this.snake.over();
         this.phone.wake((int)Math.max(10L, STEP - this.phone.now + this.stepped));
      }

      double cell = 28.0;
      double left = 18.0;
      double top = 190.0;
      Ui.fill(g, Ui.round(left - 4.0, top - 4.0, Snake.W * cell + 8.0, Snake.H * cell + 8.0, 14.0), new Color(2369842));
      int food = this.snake.food();
      Ui.fill(g, Ui.circle(left + (food % Snake.W + 0.5) * cell, top + (food / Snake.W + 0.5) * cell, 10.0), Ui.RED);

      for (int p : this.snake.body()) {
         Color c = p == this.snake.head() ? new Color(9043849) : Ui.GREEN;
         Ui.fill(g, Ui.round(left + p % Snake.W * cell + 1.5, top + p / Snake.W * cell + 1.5, cell - 3.0, cell - 3.0, 8.0), c);
      }

      this.dark(g, "Snake");
      this.score(g, this.snake.score(), this.best("snake", this.snake.over() ? this.snake.score() : 0));
      if (!this.running) {
         boolean over = this.snake.over();
         this.board(g, over ? "Game over" : "Snake", over ? "Click to play again" : "Click to play", "Arrow keys, or drag with the mouse", () -> {
            if (this.snake.over()) {
               this.snake = new Snake(this.random);
            }

            this.running = true;
            this.stepped = this.phone.now;
         });
      }
   }

   private void score(Graphics2D g, int score, int best) {
      Ui.text(g, Words.of("Score %s", score), 24.0, 170.0, 1, 22.0, Color.WHITE, 0);
      Ui.text(g, Words.of("Best %s", best), 516.0, 170.0, 1, 22.0, new Color(10000540), 2);
   }

   private void board(Graphics2D g, String a, String b, String c, Runnable act) {
      this.phone.hot("play", 18.0, 190.0, 504.0, 700.0, () -> this.phone.click(act));
      Ui.fill(g, Ui.round(80.0, 400.0, 380.0, 170.0, 30.0), new Color(0, 0, 0, 200));
      Ui.text(g, Words.of(a), 270.0, 455.0, 2, 34.0, Color.WHITE, 1);
      Ui.text(g, Words.of(b), 270.0, 500.0, 1, 23.0, Ui.GREEN, 1);
      Ui.text(g, Ui.fit(Words.of(c), 0, 19.0, 360.0), 270.0, 538.0, 0, 19.0, new Color(12105916), 1);
   }

   private static Color tile(int value) {
      int[] colours = new int[]{3816510, 5194603, 6968207, 13076548, 14379067, 15425855, 15882286, 13413416, 12556075, 11174955, 9727526, 7035902};
      return new Color(value == 0 ? 2895667 : colours[Math.min(colours.length - 1, Integer.numberOfTrailingZeros(value))]);
   }

   private void twenty(Graphics2D g) {
      paper(g, NIGHT);
      if (this.twenty == null) {
         this.twenty = new Twenty(this.random);
      }

      for (int y = 0; y < 4; y++) {
         for (int x = 0; x < 4; x++) {
            int value = this.twenty.at(x, y);
            double cx = 18.0 + x * 128.0;
            double cy = 240.0 + y * 128.0;
            Ui.fill(g, Ui.round(cx, cy, 120.0, 120.0, 18.0), tile(value));
            if (value > 0) {
               String s = String.valueOf(value);
               double size = s.length() < 3 ? 52.0 : (s.length() == 3 ? 42.0 : (s.length() == 4 ? 34.0 : 27.0));
               Ui.text(g, s, cx + 60.0, cy + 60.0 + size * 0.36, 2, size, Color.WHITE, 1);
            }
         }
      }

      this.dark(g, "2048");
      this.score(g, this.twenty.score(), this.best("2048", this.twenty.score()));
      if (this.twenty.over()) {
         this.board(g, "Game over", "Click to play again", "", () -> this.twenty = new Twenty(this.random));
      } else {
         Ui.text(g, Words.of("Arrow keys, or drag with the mouse"), 270.0, 800.0, 0, 20.0, new Color(10000540), 1);
         this.pillButton(g, "new2048", "New game", 170.0, 826.0, 200.0, KEY, () -> {
            if (this.phone.sure.equals("2048")) {
               this.phone.sure = "";
               this.twenty = new Twenty(this.random);
            } else {
               this.phone.sure = "2048";
               this.phone.note("Click again to start a new game.");
            }
         });
      }
   }

   private void blocks(Graphics2D g) {
      paper(g, NIGHT);
      if (this.blocks == null) {
         this.blocks = new Blocks(this.random);
      }

      if (this.running) {
         if (this.phone.now - this.stepped >= this.blocks.pace()) {
            this.stepped = this.phone.now;
            this.blocks.fall();
         }

         this.running = !this.blocks.over();
         this.phone.wake((int)Math.max(10L, this.blocks.pace() - this.phone.now + this.stepped));
      }

      double cell = 39.0;
      double left = 75.0;
      double top = 190.0;
      this.phone.hot("turnblock", left, top, Blocks.W * cell, Blocks.H * cell, this.blocks::turn);
      Ui.fill(g, Ui.round(left - 4.0, top - 4.0, Blocks.W * cell + 8.0, Blocks.H * cell + 8.0, 12.0), new Color(2369842));
      int[] colours = new int[]{0, 5230079, 16763215, 11893759, 16749066, 4886745, 16735840, 5232490};
      for (int y = 0; y < Blocks.H; y++) {
         for (int x = 0; x < Blocks.W; x++) {
            int kind = this.blocks.at(x, y);
            if (kind > 0) {
               Color c = new Color(colours[kind]);
               Ui.fill(g, Ui.round(left + x * cell + 1.5, top + y * cell + 1.5, cell - 3.0, cell - 3.0, 8.0), Ui.down(top + y * cell, Ui.mix(c, Color.WHITE, 0.18), top + y * cell + cell, c));
            }
         }
      }

      this.dark(g, "Blocks");
      this.score(g, this.blocks.score(), this.best("blocks", this.blocks.over() ? this.blocks.score() : 0));
      if (!this.running) {
         boolean over = this.blocks.over();
         this.board(g, over ? "Game over" : "Blocks", over ? "Click to play again" : "Click to play", "Arrow keys, or drag with the mouse", () -> {
            if (this.blocks.over()) {
               this.blocks = new Blocks(this.random);
            }

            this.running = true;
            this.stepped = this.phone.now;
         });
      }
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

   private void pillButton(Graphics2D g, String id, String label, double x, double y, double w, Color c, Runnable act) {
      int s = this.phone.hot(id, x, y, w, 62.0, () -> this.phone.click(act));
      Ui.fill(g, Ui.round(x, y, w, 62.0, 31.0), s > 0 ? Ui.mix(c, Color.WHITE, 0.15) : c);
      Ui.text(g, Ui.fit(Words.of(label), 1, 22.0, w - 20.0), x + w / 2.0, y + 39.0, 1, 22.0, Color.WHITE, 1);
   }

   private void clock(Graphics2D g) {
      paper(g, NIGHT);
      long now = this.phone.now;
      Ui.text(g, Words.of("Stopwatch"), 28.0, 186.0, 2, 22.0, new Color(10000540), 0);
      Ui.fill(g, Ui.round(20.0, 204.0, 500.0, 270.0, 30.0), new Color(2369842));
      long passed = this.counted + (this.timing ? now - this.started : 0L);
      Ui.text(g, span(passed, true), 270.0, 330.0, 1, 88.0, Color.WHITE, 1);
      this.pillButton(g, "watch", this.timing ? "Stop" : "Start", 40.0, 388.0, 222.0, this.timing ? Ui.RED : Ui.GREEN, () -> {
         if (this.timing) {
            this.counted += this.phone.now - this.started;
         }

         this.timing = !this.timing;
         this.started = this.phone.now;
      });
      this.pillButton(g, "watchreset", "Reset", 278.0, 388.0, 222.0, KEY, () -> {
         this.timing = false;
         this.counted = 0L;
      });
      Ui.text(g, Words.of("Timer"), 28.0, 532.0, 2, 22.0, new Color(10000540), 0);
      Ui.fill(g, Ui.round(20.0, 550.0, 500.0, 344.0, 30.0), new Color(2369842));
      boolean on = this.ends > 0L;
      long rest = on ? Math.max(0L, this.ends - now) : this.left;
      Ui.text(g, span(rest + (on ? 999L : 0L), false), 270.0, 666.0, 1, 88.0, on ? ORANGE : Color.WHITE, 1);
      int[] more = new int[]{10, 60, 300, 600};
      String[] names = new String[]{"+0:10", "+1:00", "+5:00", "+10:00"};
      for (int i = 0; i < 4; i++) {
         long add = more[i] * 1000L;
         this.pillButton(g, "add" + i, names[i], 40.0 + i * 117.0, 716.0, 109.0, KEY, () -> {
            long most = 24L * 3600L * 1000L;
            if (this.ends > 0L) {
               this.ends = Math.min(this.ends + add, this.phone.now + most);
            } else {
               this.left = Math.min(this.left + add, most);
            }
         });
      }

      this.pillButton(g, "timer", on ? "Stop" : "Start", 40.0, 806.0, 222.0, on ? Ui.RED : Ui.GREEN, () -> {
         if (this.ends > 0L) {
            this.left = Math.max(0L, this.ends - this.phone.now);
            this.ends = 0L;
         } else if (this.left > 0L) {
            this.ends = this.phone.now + this.left;
         } else {
            this.phone.note("Set a time first.");
         }
      });
      this.pillButton(g, "timerreset", "Reset", 278.0, 806.0, 222.0, KEY, () -> {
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

   /** Arrow keys and drags. Returns whether this page wanted them. */
   boolean steer(String page, int dx, int dy) {
      if (page.equals("snake") && this.snake != null) {
         if (this.running) {
            this.snake.turn(dx, dy);
         }

         return true;
      } else if (page.equals("blocks") && this.blocks != null) {
         if (this.running) {
            if (dx != 0) {
               this.blocks.side(dx);
            } else if (dy < 0) {
               this.blocks.turn();
            } else {
               this.blocks.fall();
               this.stepped = this.phone.now;
            }
         }

         return true;
      } else if (page.equals("2048") && this.twenty != null) {
         this.twenty.move(dx, dy);
         return true;
      } else {
         return false;
      }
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
