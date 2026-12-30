package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** The Games app: the list of games, their screens, and the keys and mouse for them. */
final class Games {
   /** Page, name, and what to do in it. */
   private static final String[][] ALL = new String[][]{
      {"snake", "Snake", "Arrow keys, or drag with the mouse"},
      {"blocks", "Blocks", "Arrows move and turn, Space drops"},
      {"bee", "Flappy Bee", "Click or press Space to fly"},
      {"slime", "Slime Jump", "Steer with the mouse or the arrows"},
      {"mines", "Creeper Mines", "Find every creeper without clicking on one"},
      {"breaker", "Brick Breaker", "Move the mouse, click to shoot"},
      {"2048", "2048", "Arrow keys, or drag with the mouse"}
   };
   private static final double SLICE = 0.008;
   /** After a loss the player first sees what happened. */
   private static final long LOOK = 650L;
   private static final Color GLASS = new Color(0, 0, 0, 70);
   private final Phone phone;
   final Random random = new Random();
   private final List<double[]> sparks = new ArrayList<>();
   private final Set<Phone.Key> held = EnumSet.noneOf(Phone.Key.class);
   private Snake snake;
   private Blocks blocks;
   private Bee bee;
   private Jump jump;
   private Mines mines;
   private Breaker breaker;
   private Twenty twenty;
   private int[] tiles = new int[16];
   private final long[] changed = new long[16];
   private boolean running;
   private boolean begun;
   private long stepped;
   private long last;
   private double rest;
   private long overAt;
   private long landed;
   private boolean keys;
   private int mouse = -1;
   private int fromX;
   private int fromY;
   private boolean moved;
   private boolean flags;
   private long digging;
   private int seconds;
   private int[] rows = new int[0];
   private long rowsAt;

   Games(Phone phone) {
      this.phone = phone;
   }

   static boolean is(String page) {
      for (String[] game : ALL) {
         if (game[0].equals(page)) {
            return true;
         }
      }

      return false;
   }

   /** Whether the keys for walking belong to the game now. */
   boolean plays() {
      return this.running;
   }

   /** Closing the phone stops the game, so nobody loses while somebody attacks them. */
   void pause() {
      this.running = false;
      this.held.clear();
   }

   /** Each game starts with its own card, also when another one was played before. */
   void enter() {
      this.pause();
      this.sparks.clear();
      this.begun = false;
      this.overAt = 0L;
      this.rows = new int[0];
      this.keys = false;
      this.mouse = -1;
   }

   void draw(Graphics2D g, String page) {
      this.clockwork(page);
      switch (page) {
         case "games" -> this.list(g);
         case "snake" -> this.snake(g);
         case "blocks" -> this.blocks(g);
         case "bee" -> this.bee(g);
         case "slime" -> this.slime(g);
         case "mines" -> this.mines(g);
         case "breaker" -> this.breaker(g);
         default -> this.twenty(g);
      }
   }

   // ---- time

   private boolean over(String page) {
      return switch (page) {
         case "snake" -> this.snake != null && this.snake.over();
         case "blocks" -> this.blocks != null && this.blocks.over();
         case "bee" -> this.bee != null && this.bee.over();
         case "slime" -> this.jump != null && this.jump.over();
         case "mines" -> this.mines != null && this.mines.over();
         case "breaker" -> this.breaker != null && this.breaker.over();
         case "2048" -> this.twenty != null && this.twenty.over();
         default -> false;
      };
   }

   private void fresh(String page) {
      switch (page) {
         case "snake" -> this.snake = new Snake(this.random);
         case "blocks" -> this.blocks = new Blocks(this.random);
         case "bee" -> this.bee = new Bee(this.random);
         case "slime" -> this.jump = new Jump(this.random);
         case "mines" -> {
            this.mines = new Mines(this.random);
            this.seconds = 0;
         }
         case "breaker" -> this.breaker = new Breaker(this.random);
         default -> {
            this.twenty = new Twenty(this.random);
            this.tiles = new int[16];
         }
      }

      this.overAt = 0L;
      this.sparks.clear();
   }

   /** Moves the game on. Small equal steps, so it runs the same on every computer. */
   private void clockwork(String page) {
      long now = this.phone.now;
      long passed = Math.clamp(now - this.last, 0L, 60L);
      this.last = now;
      int at = this.phone.mouse();
      if (at >= 0 && at != this.mouse) {
         this.keys = this.keys && this.mouse >= 0 && Math.abs(at - this.mouse) < 6;
         this.mouse = at;
      }

      this.rest += passed / 1000.0;
      while (this.rest >= SLICE) {
         this.rest -= SLICE;
         for (double[] s : this.sparks) {
            s[0] += s[2] * SLICE;
            s[1] += s[3] * SLICE;
            s[3] += 900.0 * SLICE;
            s[4] -= SLICE;
         }

         if (this.running || this.over(page) && page.equals("bee")) {
            this.slice(page);
         }
      }

      this.sparks.removeIf(s -> s[4] <= 0.0);
      if (this.running && page.equals("snake")) {
         this.steps(this.snake.pace(), () -> {
            int[] ate = new int[]{this.snake.food(), this.snake.gold()};
            this.snake.step();
            if (this.snake.ate()) {
               this.phone.host.sound("eat");
               boolean gold = this.snake.head() == ate[1];
               this.burst(23.0 + (this.snake.head() % Snake.W + 0.5) * 38.0, 190.0 + (this.snake.head() / Snake.W + 0.5) * 38.0, gold ? new Color(0xFFC928) : new Color(0xE8352E), 9);
            }
         });
      } else if (this.running && page.equals("blocks")) {
         this.steps(this.blocks.pace(), this::fall);
      } else if (this.running && page.equals("mines") && this.mines.started()) {
         this.digging += passed;
         this.seconds = (int)(this.digging / 1000L);
      }

      if (this.over(page) && this.overAt == 0L) {
         this.overAt = now;
         boolean won = page.equals("mines") && this.mines.won();
         if (this.begun) {
            this.phone.host.sound(won ? "win" : "crash");
         }

         this.running = false;
      }

      boolean moves = this.running && !page.equals("2048") && !page.equals("mines");
      if (moves || !this.sparks.isEmpty() || this.over(page) && now - this.overAt <= LOOK + 300L) {
         this.phone.wake(16);
      } else if (this.running && page.equals("mines")) {
         this.phone.wake(200);
      }
   }

   private void steps(long pace, Runnable step) {
      for (int i = 0; i < 3 && this.phone.now - this.stepped >= pace; i++) {
         this.stepped += pace;
         step.run();
      }

      if (this.phone.now - this.stepped >= pace) {
         this.stepped = this.phone.now;
      }
   }

   private int way() {
      return (this.held.contains(Phone.Key.RIGHT) ? 1 : 0) - (this.held.contains(Phone.Key.LEFT) ? 1 : 0);
   }

   private double aim() {
      return this.keys || this.mouse < 0 ? -1.0 : this.mouse;
   }

   private void slice(String page) {
      switch (page) {
         case "bee" -> {
            if (this.bee.step(SLICE)) {
               this.phone.host.sound("point");
            }
         }
         case "slime" -> {
            char hit = this.jump.step(SLICE, this.way(), this.aim());
            if (hit != 0) {
               this.landed = this.phone.now;
               this.phone.host.sound(hit == 's' ? "spring" : (hit == 'b' ? "break" : "hop"));
            }
         }
         case "breaker" -> {
            int lives = this.breaker.lives();
            char what = this.breaker.step(SLICE, this.way(), this.aim());
            for (double[] b : this.breaker.broken()) {
               this.burst(b[0], b[1], GameArt.ORES[(int)b[2] % GameArt.ORES.length], 7);
            }

            if (what == 'b') {
               this.phone.host.sound("break");
            } else if (what == 'g') {
               this.phone.host.sound("eat");
            } else if (what == 'w') {
               this.phone.host.sound("win");
            } else if (what == 'l' && lives > 1) {
               this.phone.host.sound("lose");
            }
         }
         default -> {
         }
      }
   }

   private void fall() {
      int before = this.blocks.lines();
      if (!this.blocks.fall()) {
         this.landed(before);
      }
   }

   private void landed(int before) {
      int[] gone = this.blocks.gone();
      if (gone.length > 0) {
         this.rows = gone;
         this.rowsAt = this.phone.now;
         this.phone.host.sound(gone.length == 4 ? "win" : "point");
         for (int row : gone) {
            for (int x = 0; x < Blocks.W; x++) {
               this.burst(22.0 + (x + 0.5) * 35.0, 160.0 + (row + 0.5) * 35.0, GameArt.ORES[(x + row) % 7], 2);
            }
         }
      } else {
         this.phone.host.sound("land");
      }

      if (this.blocks.level() > before / 10 + 1) {
         this.phone.note(Words.of("Level %s", this.blocks.level()));
      }
   }

   private void burst(double x, double y, Color c, int n) {
      for (int i = 0; i < n && this.sparks.size() < 160; i++) {
         double a = this.random.nextDouble() * Math.PI * 2.0;
         double v = 90.0 + this.random.nextDouble() * 220.0;
         this.sparks.add(new double[]{x, y, Math.cos(a) * v, Math.sin(a) * v - 120.0, 0.35 + this.random.nextDouble() * 0.3, c.getRGB(), 5.0 + this.random.nextDouble() * 6.0});
      }
   }

   private void sparks(Graphics2D g) {
      for (double[] s : this.sparks) {
         GameArt.put(g, GameArt.box(s[0] - s[6] / 2.0, s[1] - s[6] / 2.0, s[6], s[6]), Ui.alpha(new Color((int)s[5]), Math.min(1.0, s[4] * 4.0)));
      }
   }

   // ---- keys and mouse

   void key(String page, Phone.Key k, boolean down) {
      if (!down) {
         this.held.remove(k);
         return;
      }

      boolean first = this.held.add(k);
      if (!this.running) {
         if ((k == Phone.Key.ENTER || k == Phone.Key.SPACE) && first && this.asks(page)) {
            this.play(page);
         }

         return;
      }

      int dx = k == Phone.Key.RIGHT ? 1 : (k == Phone.Key.LEFT ? -1 : 0);
      int dy = k == Phone.Key.DOWN ? 1 : (k == Phone.Key.UP ? -1 : 0);
      this.keys |= dx != 0;
      switch (page) {
         case "snake" -> {
            if (dx != 0 || dy != 0) {
               this.snake.turn(dx, dy);
            }
         }
         case "blocks" -> {
            if (dx != 0) {
               this.blocks.side(dx);
            } else if (k == Phone.Key.UP && first) {
               this.blocks.turn();
            } else if (k == Phone.Key.DOWN) {
               this.fall();
               this.stepped = this.phone.now;
            } else if (k == Phone.Key.SPACE && first) {
               this.drop();
            } else if (k == Phone.Key.ENTER && first) {
               this.blocks.keep();
            }
         }
         case "bee" -> {
            if (first && (k == Phone.Key.SPACE || k == Phone.Key.UP || k == Phone.Key.ENTER)) {
               this.flap();
            }
         }
         case "breaker" -> {
            if (k == Phone.Key.SPACE || k == Phone.Key.UP || k == Phone.Key.ENTER) {
               this.breaker.shoot();
            }
         }
         case "mines" -> {
            if (k == Phone.Key.SPACE && first) {
               this.flags = !this.flags;
            }
         }
         case "2048" -> {
            if (dx != 0 || dy != 0) {
               this.push(dx, dy);
            }
         }
         default -> {
         }
      }
   }

   private void drop() {
      int before = this.blocks.lines();
      this.blocks.drop();
      this.landed(before);
      this.stepped = this.phone.now;
   }

   private void flap() {
      this.bee.flap();
      this.phone.host.sound("flap");
   }

   private void push(int dx, int dy) {
      if (this.twenty.move(dx, dy)) {
         this.phone.host.sound("land");
      }
   }

   void press(String page, int x, int y) {
      this.fromX = x;
      this.fromY = y;
      this.moved = false;
      this.keys = false;
      if (this.running && page.equals("bee")) {
         this.flap();
      } else if (this.running && page.equals("breaker")) {
         this.breaker.shoot();
      }
   }

   void drag(String page, int x, int y) {
      if (!this.running) {
         return;
      }

      int dx = x - this.fromX;
      int dy = y - this.fromY;
      if (page.equals("blocks")) {
         while (Math.abs(x - this.fromX) >= 35 && Math.abs(dx) > Math.abs(dy)) {
            int to = Integer.signum(x - this.fromX);
            this.blocks.side(to);
            this.fromX += to * 35;
            this.fromY = y;
            this.moved = true;
         }
      } else if (page.equals("snake") && Math.max(Math.abs(dx), Math.abs(dy)) > 26) {
         boolean flat = Math.abs(dx) > Math.abs(dy);
         this.snake.turn(flat ? Integer.signum(dx) : 0, flat ? 0 : Integer.signum(dy));
         this.fromX = x;
         this.fromY = y;
      }
   }

   void release(String page, int x, int y) {
      if (!this.running) {
         return;
      }

      int dx = x - this.fromX;
      int dy = y - this.fromY;
      boolean far = Math.max(Math.abs(dx), Math.abs(dy)) > 30;
      if (page.equals("blocks")) {
         if (far && dy > 60 && dy > Math.abs(dx)) {
            this.drop();
         } else if (!far && !this.moved) {
            this.blocks.turn();
         }
      } else if (page.equals("2048") && far) {
         boolean flat = Math.abs(dx) > Math.abs(dy);
         this.push(flat ? Integer.signum(dx) : 0, flat ? 0 : Integer.signum(dy));
      } else if (page.equals("mines") && !far) {
         int at = cell(x, y);
         if (at >= 0) {
            this.dig(at);
         }
      }
   }

   private void dig(int at) {
      if (this.flags && !this.mines.isOpen(at)) {
         this.mines.flag(at);
         this.phone.host.sound("click");
      } else {
         this.mines.open(at);
         this.phone.host.sound("break");
      }
   }

   // ---- what all games share

   private boolean asks(String page) {
      return !this.running && (!this.over(page) || this.phone.now - this.overAt > LOOK || !this.begun);
   }

   private void play(String page) {
      if (this.over(page)) {
         this.fresh(page);
      }

      if (page.equals("mines") && !this.mines.started()) {
         this.digging = 0L;
      }

      this.begun = true;
      this.running = true;
      this.stepped = this.last = this.phone.now;
      if (page.equals("bee") && this.bee.far() == 0.0) {
         this.flap();
      }
   }

   private int best(String game, int score) {
      int best = 0;
      try {
         best = Integer.parseInt(this.phone.host.get("best2." + game, "0"));
      } catch (NumberFormatException e) {
         // A damaged number only loses the record.
      }

      boolean better = game.equals("mines") ? score > 0 && (best == 0 || score < best) : score > best;
      if (better) {
         this.phone.host.set("best2." + game, String.valueOf(score));
         best = score;
      }
      this.phone.host.leaderScore(game, best);
      return best;
   }

   private static String shown(String game, int best) {
      return best == 0 ? "–" : (game.equals("mines") ? time(best) : String.valueOf(best));
   }

   private static String time(int s) {
      return "%d:%02d".formatted(s / 60, s % 60);
   }

   private void head(Graphics2D g, String score, int best, String game) {
      this.phone.button(g, "back", "back", 42.0, 100.0, 25.0, GLASS, Color.WHITE, this.phone::back);
      if (!Ui.block) {
         Ui.text(g, score, 270.0, 119.0, 2, 50.0, new Color(0, 0, 0, 80), 1);
      }

      Ui.text(g, score, 270.0, 116.0, 2, 50.0, Color.WHITE, 1);
      String s = shown(game, best);
      double w = Ui.width(s, 2, 21.0) + 63.0;
      GameArt.put(g, Ui.round(520.0 - w, 80.0, w, 40.0, 20.0), GLASS);
      GameArt.cup(g, 520.0 - w + 25.0, 100.0, 25.0);
      Ui.text(g, s, 504.0, 107.5, 2, 21.0, Color.WHITE, 2);
      this.phone.signs(g);
      this.phone.bar(g, Color.WHITE);
   }

   /** The card before a game, in a pause, and after the end. */
   private void card(Graphics2D g, String page, String result) {
      if (!this.asks(page)) {
         return;
      }

      String[] game = java.util.Arrays.stream(ALL).filter(a -> a[0].equals(page)).findFirst().orElseThrow();
      boolean over = this.over(page);
      boolean won = over && page.equals("mines") && this.mines.won();
      GameArt.put(g, GameArt.box(0.0, 0.0, 540.0, 960.0), new Color(8, 10, 20, 105));
      int s = this.phone.hot("play", 20.0, 140.0, 500.0, 790.0, () -> this.phone.click(() -> this.play(page)));
      Shape paper = Ui.round(65.0, 330.0, 410.0, 322.0, 38.0);
      Ui.shadow(g, paper, 9.0, 0.22);
      Ui.raise(g, paper, new Color(0x2A2F42), 3.0);
      this.picture(g, page, 270.0, 330.0, 116.0);
      String title = won ? "You won" : (over && this.begun ? "Game over" : (this.begun ? "Pause" : game[1]));
      Ui.text(g, Ui.fit(Words.of(title), 2, 36.0, 370.0), 270.0, 438.0, 2, 36.0, Color.WHITE, 1);
      if (over && this.begun) {
         Ui.text(g, result, 270.0, 496.0, 2, 46.0, new Color(0xFFC928), 1);
         Ui.text(g, Words.of("Best %s", shown(page, this.best(page, 0))), 270.0, 530.0, 0, 20.0, new Color(0xA9B0C4), 1);
      } else {
         List<int[]> lines = Ui.wrap(Words.of(game[2]), 0, 21.0, 350.0);
         String hint = Words.of(game[2]);
         for (int i = 0; i < lines.size(); i++) {
            Ui.text(g, hint.substring(lines.get(i)[0], lines.get(i)[1]).strip(), 270.0, 480.0 + i * 28.0, 0, 21.0, new Color(0xC3C9DA), 1);
         }
      }

      Shape round = Ui.circle(270.0, 590.0, s == 1 ? 38.0 : 36.0);
      if (s == 2) {
         Ui.sink(g, round, Ui.GREEN);
      } else {
         Ui.raise(g, round, s == 1 ? Ui.mix(Ui.GREEN, Color.WHITE, 0.1) : Ui.GREEN, 4.0);
      }

      boolean again = over && this.begun;
      Icons.draw(g, again ? "reset" : "play", again ? 270.0 : 273.0, 590.0, 38.0, Color.WHITE);
   }

   // ---- the list of games

   private static Color[] colours(String page) {
      return switch (page) {
         case "snake" -> new Color[]{new Color(0x9BD04E), new Color(0x4E9A34)};
         case "blocks" -> new Color[]{new Color(0x4A4FA8), new Color(0x23254F)};
         case "bee" -> new Color[]{new Color(0x7FD3F7), new Color(0x3F9BDD)};
         case "slime" -> new Color[]{new Color(0xB8A6FF), new Color(0x6A5AD8)};
         case "mines" -> new Color[]{new Color(0xC79A6B), new Color(0x7C5433)};
         case "breaker" -> new Color[]{new Color(0x33415F), new Color(0x141A2C)};
         default -> new Color[]{new Color(0xF6B26B), new Color(0xDD6F3B)};
      };
   }

   /** The icon of a game. */
   void picture(Graphics2D g, String page, double cx, double cy, double size) {
      Ui.once(g, "game " + page + " " + Ui.block, cx - size / 2.0, cy - size / 2.0, size, size, 14.0, on -> this.paint(on, page, size / 2.0, size / 2.0, size));
   }

   private void paint(Graphics2D g, String page, double cx, double cy, double size) {
      AffineTransform old = g.getTransform();
      Shape clip = g.getClip();
      g.translate(cx, cy);
      g.scale(size / 100.0, size / 100.0);
      Shape q = Ui.squircle(0.0, 0.0, 100.0);
      Color[] c = colours(page);
      Ui.shadow(g, q, 5.0, 0.13);
      g.setPaint(Ui.down(-50.0, Ui.mix(c[0], Color.WHITE, 0.1), 50.0, c[1]));
      g.fill(q);
      g.clip(q);
      switch (page) {
         case "snake" -> {
            GameArt.snake(g, List.of(new double[]{14.0, -14.0}, new double[]{-22.0, -14.0}, new double[]{-22.0, 20.0}, new double[]{26.0, 20.0}), 19.0, 1.0, 0.0, false);
            GameArt.apple(g, 38.0, -13.0, 8.0, false);
         }
         case "blocks" -> {
            int[][] at = new int[][]{{-2, 1, 0}, {-1, 1, 0}, {0, 1, 5}, {1, 1, 5}, {-2, 0, 0}, {-1, 0, 1}, {1, 0, 5}, {0, -1, 6}, {0, -2, 6}, {-1, -1, 6}};
            for (int[] b : at) {
               GameArt.ore(g, b[2], b[0] * 20.0, b[1] * 20.0 + 2.0, 20.0, 20.0);
            }
         }
         case "bee" -> {
            GameArt.cloud(g, -48.0, 12.0, 20.0, 170);
            GameArt.bee(g, 2.0, 4.0, 24.0, -0.18, 0.3);
         }
         case "slime" -> {
            GameArt.put(g, Ui.round(-30.0, 27.0, 60.0, 11.0, 5.0), new Color(0x57C04B));
            GameArt.slime(g, 0.0, 22.0, 23.0, 1.0, 0.4);
         }
         case "mines" -> GameArt.creeper(g, -30.0, -30.0, 60.0);
         case "breaker" -> {
            for (int i = 0; i < 6; i++) {
               GameArt.ore(g, i / 3 == 0 ? 5 - i : i - 2, -39.0 + i % 3 * 26.0, -32.0 + i / 3 * 15.0, 26.0, 15.0);
            }

            GameArt.put(g, Ui.circle(12.0, 12.0, 6.0), Color.WHITE);
            GameArt.put(g, Ui.round(-22.0, 27.0, 44.0, 8.0, 4.0), new Color(0x6FD6FF));
         }
         default -> {
            GameArt.put(g, Ui.round(-34.0, -34.0, 32.0, 32.0, 6.0), new Color(0xFFF1DC));
            GameArt.put(g, Ui.round(2.0, -34.0, 32.0, 32.0, 6.0), new Color(0xFFE08A));
            GameArt.put(g, Ui.round(-34.0, 2.0, 32.0, 32.0, 6.0), new Color(0xF9845F));
            GameArt.put(g, Ui.round(2.0, 2.0, 32.0, 32.0, 6.0), new Color(0xE24B3B));
            String[] n = new String[]{"2", "0", "4", "8"};
            for (int i = 0; i < 4; i++) {
               Ui.text(g, n[i], -18.0 + i % 2 * 36.0, -10.0 + i / 2 * 36.0, 2, 22.0, i < 2 ? new Color(0x6B4A2C) : Color.WHITE, 1);
            }
         }
      }

      g.setClip(clip);
      g.setStroke(new BasicStroke(1.6F));
      g.setPaint(Ui.down(0.0, new Color(0, 0, 0, 0), 50.0, new Color(0, 0, 0, 80)));
      g.draw(q);
      Ui.edge(g, q, 190);
      g.setTransform(old);
   }

   private void list(Graphics2D g) {
      GameArt.back(g, "games", on -> {
         on.setPaint(Ui.down(0.0, new Color(0x2B2F55), 960.0, new Color(0x11131F)));
         on.fillRect(0, 0, 540, 960);
      });
      double y = 146.0 - this.phone.scroll;
      double high = 196.0;
      for (int i = 0; i < ALL.length; i++) {
         String page = ALL[i][0];
         boolean wide = i == ALL.length - 1 && i % 2 == 0;
         double x = 20.0 + i % 2 * 256.0;
         double top = y + i / 2 * (high + 12.0);
         double w = wide ? 500.0 : 244.0;
         double h = wide ? 112.0 : high;
         if (top < 960.0 && top + h > 60.0) {
            int s = this.phone.hot("game" + page, x, top, w, h, () -> this.phone.click(() -> this.phone.go(page, "", "zoom")));
            Color card = s == 2 ? new Color(0x2E3252) : (s == 1 ? new Color(0x4A5078) : new Color(0x3B4066));
            Ui.raise(g, Ui.round(x, top, w, h, 30.0), card, 4.0);
            double px = wide ? x + 74.0 : x + w / 2.0;
            this.picture(g, page, px, wide ? top + h / 2.0 : top + 66.0, wide ? 84.0 : 90.0);
            String name = Ui.fit(Words.of(ALL[i][1]), 2, 23.0, w - 20.0);
            String best = shown(page, this.best(page, 0));
            double tx = wide ? x + 146.0 : x + w / 2.0;
            double ty = wide ? top + 53.0 : top + 143.0;
            Ui.text(g, name, tx, ty, 2, 23.0, Color.WHITE, wide ? 0 : 1);
            double bw = Ui.width(best, 1, 19.0) + 28.0;
            double bx = wide ? tx : tx - bw / 2.0;
            GameArt.cup(g, bx + 9.0, ty + 25.0, 19.0);
            Ui.text(g, best, bx + 28.0, ty + 32.0, 1, 19.0, new Color(0xB4BAD2), 0);
         }
      }

      this.phone.lines(g, 3 * (high + 12.0) + 112.0 + 60.0, 134.0, 960.0);
      Shape clip = g.getClip();
      g.clip(GameArt.box(0.0, 0.0, 540.0, 134.0));
      GameArt.back(g, "games", on -> {
      });
      g.setClip(clip);
      this.phone.button(g, "back", "back", 42.0, 100.0, 25.0, new Color(255, 255, 255, 26), Color.WHITE, this.phone::back);
      Ui.text(g, Words.of("Games"), 82.0, 112.0, 2, 34.0, Color.WHITE, 0);
      this.phone.hot("leaders", 464, 72, 56, 56, () -> this.phone.click(() -> this.phone.go("leaders", "snake", "push")));
      GameArt.cup(g, 492, 100, 32);
      this.phone.tip("leaders", LeaderWords.t("Leaderboard"), 492, 100);
      this.phone.signs(g);
      this.phone.bar(g, Color.WHITE);
   }

   // ---- the games

   private void snake(Graphics2D g) {
      if (this.snake == null) {
         this.fresh("snake");
      }

      double cell = 38.0;
      double left = 23.0;
      double top = 190.0;
      GameArt.back(g, "snake", on -> {
         on.setPaint(Ui.down(0.0, new Color(0x5B9A3C), 960.0, new Color(0x35682A)));
         on.fillRect(0, 0, 540, 960);
         GameArt.put(on, Ui.round(left - 9.0, top - 9.0, Snake.W * cell + 18.0, Snake.H * cell + 18.0, 20.0), new Color(0x2C5722));
         for (int i = 0; i < Snake.W * Snake.H; i++) {
            GameArt.put(on, GameArt.box(left + i % Snake.W * cell, top + i / Snake.W * cell, cell, cell), (i % Snake.W + i / Snake.W) % 2 == 0 ? new Color(0xABDB57) : new Color(0xA0D14C));
         }
      });
      double beat = 1.0 + 0.07 * Math.sin(this.phone.now / 180.0);
      int food = this.snake.food();
      if (food >= 0) {
         GameArt.apple(g, left + (food % Snake.W + 0.5) * cell, top + (food / Snake.W + 0.55) * cell, 13.0 * beat, false);
      }

      int gold = this.snake.gold();
      if (gold >= 0) {
         double x = left + (gold % Snake.W + 0.5) * cell;
         double y = top + (gold / Snake.W + 0.55) * cell;
         GameArt.apple(g, x, y, 14.0 * beat, true);
         GameArt.put(g, Ui.round(170.0, 868.0, 200.0, 10.0, 5.0), GLASS);
         GameArt.put(g, Ui.round(170.0, 868.0, Math.max(10.0, 200.0 * this.snake.goldLeft()), 10.0, 5.0), new Color(0xFFC928));
      }

      boolean over = this.snake.over();
      double f = over ? 1.0 : Math.clamp((this.phone.now - this.stepped) / (double)this.snake.pace(), 0.0, 1.0);
      if (!this.running && !over) {
         f = 1.0;
      }

      List<double[]> way = new ArrayList<>();
      for (int p : this.snake.body()) {
         way.add(new double[]{left + (p % Snake.W + 0.5) * cell, top + (p / Snake.W + 0.5) * cell});
      }

      double[] head = way.getFirst();
      double[] second = way.get(1);
      double[] end = way.getLast();
      double[] was = new double[]{left + (this.snake.left() % Snake.W + 0.5) * cell, top + (this.snake.left() / Snake.W + 0.5) * cell};
      way.set(0, new double[]{second[0] + (head[0] - second[0]) * f, second[1] + (head[1] - second[1]) * f});
      way.add(new double[]{was[0] + (end[0] - was[0]) * f, was[1] + (end[1] - was[1]) * f});
      GameArt.snake(g, way, cell * 0.74, head[0] - second[0], head[1] - second[1], over);
      this.sparks(g);
      this.card(g, "snake", String.valueOf(this.snake.score()));
      this.head(g, String.valueOf(this.snake.score()), this.best("snake", this.snake.score()), "snake");
   }

   private void blocks(Graphics2D g) {
      if (this.blocks == null) {
         this.fresh("blocks");
      }

      double cell = 35.0;
      double left = 22.0;
      double top = 160.0;
      GameArt.back(g, "blocks", on -> {
         on.setPaint(Ui.down(0.0, new Color(0x3B3F86), 960.0, new Color(0x15162E)));
         on.fillRect(0, 0, 540, 960);
         GameArt.put(on, Ui.round(left - 6.0, top - 6.0, Blocks.W * cell + 12.0, Blocks.H * cell + 12.0, 14.0), new Color(0x0D0E1E));
         for (int i = 0; i < Blocks.W * Blocks.H; i++) {
            GameArt.put(on, GameArt.box(left + i % Blocks.W * cell + 0.7, top + i / Blocks.W * cell + 0.7, cell - 1.4, cell - 1.4), new Color(255, 255, 255, (i % Blocks.W + i / Blocks.W) % 2 == 0 ? 13 : 8));
         }
      });
      for (int i = 0; i < Blocks.W * Blocks.H; i++) {
         int kind = this.blocks.at(i % Blocks.W, i / Blocks.W);
         if (kind > 0) {
            GameArt.ore(g, kind - 1, left + i % Blocks.W * cell, top + i / Blocks.W * cell, cell, cell);
         }
      }

      if (!this.blocks.over()) {
         Color c = GameArt.ORES[this.blocks.kind()];
         int[] ghost = this.blocks.piece(this.blocks.ghost());
         g.setStroke(new BasicStroke(2.4F));
         for (int i = 0; i < 8; i += 2) {
            if (ghost[i + 1] >= 0) {
               Shape s = Ui.round(left + ghost[i] * cell + 2.5, top + ghost[i + 1] * cell + 2.5, cell - 5.0, cell - 5.0, 4.0);
               GameArt.put(g, s, Ui.alpha(c, 0.16));
               g.setColor(Ui.alpha(c, 0.75));
               g.draw(s);
            }
         }

         int[] piece = this.blocks.piece(this.blocks.row());
         for (int i = 0; i < 8; i += 2) {
            if (piece[i + 1] >= 0) {
               GameArt.ore(g, this.blocks.kind(), left + piece[i] * cell, top + piece[i + 1] * cell, cell, cell);
            }
         }
      }

      long since = this.phone.now - this.rowsAt;
      if (since < 260L) {
         for (int row : this.rows) {
            GameArt.put(g, GameArt.box(left, top + row * cell, Blocks.W * cell, cell), new Color(255, 255, 255, (int)(210.0 * (1.0 - since / 260.0))));
         }
      }

      this.side(g, "Next", 154.0, this.blocks.next());
      this.side(g, "Hold", 316.0, this.blocks.kept());
      if (this.running) {
         this.phone.hot("keepblock", 390.0, 316.0, 130.0, 148.0, () -> this.phone.click(this.blocks::keep));
      }

      this.number(g, "Level", 478.0, this.blocks.level());
      this.number(g, "Lines", 586.0, this.blocks.lines());
      this.sparks(g);
      this.card(g, "blocks", String.valueOf(this.blocks.score()));
      this.head(g, String.valueOf(this.blocks.score()), this.best("blocks", this.blocks.score()), "blocks");
   }

   private void side(Graphics2D g, String name, double y, int kind) {
      Ui.sink(g, Ui.round(390.0, y, 130.0, 148.0, 20.0), new Color(0, 0, 0, 80));
      Ui.text(g, Ui.fit(Words.of(name), 1, 18.0, 116.0), 455.0, y + 30.0, 1, 18.0, new Color(0xB4B9E6), 1);
      if (kind >= 0) {
         int[] s = Blocks.SHAPES[kind];
         double cx = 0.0;
         double cy = 0.0;
         for (int i = 0; i < 8; i += 2) {
            cx = Math.max(cx, s[i] + 1);
            cy = Math.max(cy, s[i + 1] + 1);
         }

         double least = kind == 1 ? 0.0 : -1.0;
         double each = 26.0;
         for (int i = 0; i < 8; i += 2) {
            GameArt.ore(g, kind, 455.0 + (s[i] - (cx + least) / 2.0) * each, y + 90.0 + (s[i + 1] - cy / 2.0) * each, each, each);
         }
      }
   }

   private void number(Graphics2D g, String name, double y, int value) {
      Ui.sink(g, Ui.round(390.0, y, 130.0, 94.0, 20.0), new Color(0, 0, 0, 80));
      Ui.text(g, Ui.fit(Words.of(name), 1, 18.0, 116.0), 455.0, y + 30.0, 1, 18.0, new Color(0xB4B9E6), 1);
      Ui.text(g, String.valueOf(value), 455.0, y + 74.0, 2, 34.0, Color.WHITE, 1);
   }

   private void bee(Graphics2D g) {
      if (this.bee == null) {
         this.fresh("bee");
      }

      double far = this.bee.far();
      GameArt.back(g, "bee", on -> {
         on.setPaint(Ui.down(0.0, new Color(0x4FB4EE), 850.0, new Color(0xCDEFFB)));
         on.fillRect(0, 0, 540, 960);
         GameArt.put(on, GameArt.box(400.0, 180.0, 74.0, 74.0), new Color(0xFFF4B0));
         GameArt.put(on, GameArt.box(388.0, 168.0, 98.0, 98.0), new Color(255, 244, 176, 80));
      });
      for (int i = 0; i < 4; i++) {
         double x = Math.floorMod((long)(i * 230.0 - far * 0.12 * (1.0 + i % 2 * 0.4)), 900L) - 180.0;
         GameArt.cloud(g, x, 190.0 + i * 97.0 % 260.0, 46.0 + i % 3 * 14.0, 170);
      }

      this.hills(g, far * 0.25, 740.0, 60.0, new Color(0x9BD58B));
      this.hills(g, far * 0.45 + 200.0, 800.0, 42.0, new Color(0x74BE62));
      for (double[] log : this.bee.logs()) {
         double high = log[1] - log[2] / 2.0;
         double low = log[1] + log[2] / 2.0;
         this.trunk(g, log[0], -20.0, high, false);
         this.trunk(g, log[0], low, Bee.GROUND, true);
      }

      GameArt.put(g, GameArt.box(0.0, Bee.GROUND, 540.0, 110.0), new Color(0x8A5D3B));
      double shift = far % 36.0;
      for (int i = -1; i < 17; i++) {
         double x = i * 36.0 - shift;
         GameArt.put(g, GameArt.box(x, Bee.GROUND, 18.5, 22.0), new Color(0x6DBB45));
         GameArt.put(g, GameArt.box(x + 18.0, Bee.GROUND, 18.5, 16.0), new Color(0x7CCB52));
         GameArt.put(g, GameArt.box(x + 6.0, Bee.GROUND + 44.0, 9.0, 9.0), new Color(0x744B2E));
         GameArt.put(g, GameArt.box(x + 24.0, Bee.GROUND + 72.0, 9.0, 9.0), new Color(0x9B6C47));
      }

      double angle = Math.clamp(this.bee.speed() / 900.0, -0.45, 1.1);
      double idle = this.running || this.bee.over() ? 0.0 : Math.sin(this.phone.now / 260.0) * 6.0;
      GameArt.bee(g, Bee.X, this.bee.y() + idle, 21.0, angle, this.bee.over() ? 0.0 : Math.sin(this.phone.now / 28.0));
      this.sparks(g);
      this.card(g, "bee", String.valueOf(this.bee.score()));
      this.head(g, String.valueOf(this.bee.score()), this.best("bee", this.bee.score()), "bee");
   }

   private void hills(Graphics2D g, double shift, double y, double high, Color c) {
      Path2D p = new Path2D.Double();
      p.moveTo(0.0, Bee.GROUND);
      for (int x = 0; x <= 540; x += 18) {
         double at = (x + shift) / 90.0;
         p.lineTo(x, y - Math.sin(at) * high * 0.6 - Math.sin(at * 0.37 + 1.0) * high * 0.5);
      }

      p.lineTo(540.0, Bee.GROUND);
      p.closePath();
      GameArt.put(g, p, c);
   }

   private void trunk(Graphics2D g, double x, double from, double to, boolean up) {
      g.setPaint(GameArt.across(x, new Color(0x8D6239), x + Bee.WIDE, new Color(0x5F3F24)));
      g.fill(GameArt.box(x + 6.0, from, Bee.WIDE - 12.0, to - from));
      for (int i = 0; i < 4; i++) {
         GameArt.put(g, GameArt.box(x + 14.0 + i * 16.0, from, 4.0, to - from), new Color(60, 36, 18, 70));
      }

      double y = up ? from : to - 34.0;
      GameArt.put(g, Ui.round(x - 2.0, y, Bee.WIDE + 4.0, 34.0, 8.0), new Color(0x3F8F35));
      GameArt.put(g, Ui.round(x + 2.0, y + 3.0, Bee.WIDE - 4.0, 13.0, 5.0), new Color(0x62B64F));
   }

   private void slime(Graphics2D g) {
      if (this.jump == null) {
         this.fresh("slime");
      }

      double low = this.jump.low();
      double high = Math.clamp(low / 11000.0, 0.0, 1.0);
      g.setPaint(Ui.down(0.0, Ui.mix(new Color(0x6FB7F2), new Color(0x0A0B26), high), 960.0, Ui.mix(new Color(0xE4D4FF), new Color(0x3A2A78), high)));
      g.fillRect(0, 0, 540, 960);
      for (int i = 0; i < 22 && high > 0.15; i++) {
         double y = Math.floorMod((long)(i * 171L + low * 0.05), 960L);
         GameArt.put(g, GameArt.box(i * 97 % 540, y, 3.0 + i % 3, 3.0 + i % 3), new Color(255, 255, 255, (int)(200.0 * Math.min(1.0, (high - 0.15) * 2.5))));
      }

      for (int i = 0; i < 4; i++) {
         double y = Math.floorMod((long)(i * 270L + low * 0.3), 1100L) - 90.0;
         GameArt.cloud(g, i * 173 % 400 - 30.0, y, 58.0 + i % 2 * 20.0, (int)(120.0 * (1.0 - high)) + 15);
      }

      double floor = 900.0;
      for (Jump.Step s : this.jump.steps()) {
         double y = floor - (s.y - low);
         if (s.gone || y < -40.0 || y > 1000.0) {
            continue;
         }

         Color c = s.kind == 'm' ? new Color(0x4AA7E8) : (s.kind == 'b' ? new Color(0xA9794F) : new Color(0x5BC24A));
         GameArt.put(g, Ui.round(s.x, y + 4.0, Jump.WIDE, 17.0, 8.0), new Color(0, 0, 0, 45));
         GameArt.put(g, Ui.round(s.x, y, Jump.WIDE, 17.0, 8.0), s.kind == 'g' || s.kind == 's' ? new Color(0x8A5D3B) : Ui.mix(c, Color.BLACK, 0.25));
         GameArt.put(g, Ui.round(s.x, y, Jump.WIDE, 10.0, 5.0), c);
         if (s.kind == 'b') {
            g.setStroke(new BasicStroke(2.5F));
            g.setColor(new Color(0x5B3B22));
            g.draw(new java.awt.geom.Line2D.Double(s.x + 40.0, y, s.x + 50.0, y + 8.0));
            g.draw(new java.awt.geom.Line2D.Double(s.x + 50.0, y + 8.0, s.x + 43.0, y + 17.0));
         } else if (s.kind == 's') {
            GameArt.put(g, Ui.round(s.x + Jump.WIDE / 2.0 - 17.0, y - 13.0, 34.0, 14.0, 4.0), new Color(0x58D05A));
            GameArt.put(g, Ui.round(s.x + Jump.WIDE / 2.0 - 17.0, y - 13.0, 34.0, 6.0, 3.0), new Color(0xA8F2A0));
         }
      }

      double since = (this.phone.now - this.landed) / 1000.0;
      double squash = this.running && since < 0.22 ? 0.72 + 0.4 * Math.sin(Math.min(1.0, since / 0.22) * Math.PI * 0.5) : 1.0 + Math.clamp(this.jump.speed() / 5200.0, -0.04, 0.12);
      GameArt.slime(g, this.jump.x(), floor - (this.jump.y() - low), Jump.R, squash, Math.clamp(this.jump.side() / 420.0, -1.0, 1.0));
      this.sparks(g);
      this.card(g, "slime", String.valueOf(this.jump.score()));
      this.head(g, String.valueOf(this.jump.score()), this.best("slime", this.jump.score()), "slime");
   }

   private static final double MINE = 55.0;
   private static final double MINES_X = 22.5;
   private static final double MINES_Y = 166.0;

   private static int cell(int x, int y) {
      int cx = (int)Math.floor((x - MINES_X) / MINE);
      int cy = (int)Math.floor((y - MINES_Y) / MINE);
      return cx < 0 || cy < 0 || cx >= Mines.W || cy >= Mines.H ? -1 : cx + cy * Mines.W;
   }

   private void mines(Graphics2D g) {
      if (this.mines == null) {
         this.fresh("mines");
      }

      GameArt.back(g, "mines", on -> {
         on.setPaint(Ui.down(0.0, new Color(0x7A5636), 960.0, new Color(0x3F2A19)));
         on.fillRect(0, 0, 540, 960);
         GameArt.put(on, Ui.round(MINES_X - 8.0, MINES_Y - 8.0, Mines.W * MINE + 16.0, Mines.H * MINE + 16.0, 16.0), new Color(0x2E1D10));
      });
      Color[] numbers = new Color[]{null, new Color(0x2F6BE0), new Color(0x2B8A3A), new Color(0xD43A2F), new Color(0x6B3FB8), new Color(0xA8551C), new Color(0x148A8A), new Color(0x222222), new Color(0x666666)};
      int[] at = this.phone.pointer();
      int over = this.running ? cell(at[0], at[1]) : -1;
      for (int i = 0; i < Mines.W * Mines.H; i++) {
         double x = MINES_X + i % Mines.W * MINE;
         double y = MINES_Y + i / Mines.W * MINE;
         boolean even = (i % Mines.W + i / Mines.W) % 2 == 0;
         boolean open = this.mines.isOpen(i);
         if (open) {
            GameArt.put(g, GameArt.box(x, y, MINE + 0.3, MINE + 0.3), even ? new Color(0xE2C49A) : new Color(0xD8B88B));
            int near = this.mines.near(i);
            if (near > 0) {
               Ui.text(g, String.valueOf(near), x + MINE / 2.0, y + 39.0, 2, 32.0, numbers[near], 1);
            }
         } else {
            Color c = even ? new Color(0x8FD157) : new Color(0x84C64D);
            GameArt.put(g, GameArt.box(x, y, MINE + 0.3, MINE + 0.3), i == over ? Ui.mix(c, Color.WHITE, 0.28) : c);
            GameArt.put(g, GameArt.box(x, y + MINE - 5.0, MINE, 5.0), new Color(0, 0, 0, 24));
            GameArt.put(g, GameArt.box(x + 9.0 + i * 13 % 25, y + 11.0 + i * 7 % 21, 6.0, 6.0), new Color(255, 255, 255, 46));
            if (this.mines.over() && this.mines.creeper(i) && !this.mines.flagged(i)) {
               GameArt.creeper(g, x + 8.0, y + 8.0, MINE - 16.0);
            } else if (this.mines.flagged(i)) {
               GameArt.flag(g, x + MINE / 2.0, y + MINE / 2.0, 36.0);
               if (this.mines.over() && !this.mines.creeper(i)) {
                  Icons.draw(g, "close", x + MINE / 2.0, y + MINE / 2.0, 34.0, Color.BLACK);
               }
            }
         }
      }

      if (this.running) {
         this.choice(g, "digmode", "Dig", 22.0, !this.flags, () -> this.flags = false);
         this.choice(g, "flagmode", "Flag", 275.0, this.flags, () -> this.flags = true);
         Ui.text(g, Ui.fit(Words.of("%s creepers left. Space changes the tool.", Math.max(0, Mines.CREEPERS - this.mines.flags())), 0, 19.0, 500.0), 270.0, 900.0, 0, 19.0, new Color(0xE9D3B5), 1);
      }

      this.sparks(g);
      this.card(g, "mines", time(this.seconds));
      this.head(g, time(this.seconds), this.best("mines", this.mines.won() ? Math.max(1, this.seconds) : 0), "mines");
   }

   private void choice(Graphics2D g, String id, String label, double x, boolean on, Runnable act) {
      int s = this.phone.hot(id, x, 794.0, 243.0, 66.0, () -> this.phone.click(act));
      if (on) {
         Ui.raise(g, Ui.round(x, 794.0, 243.0, 66.0, 22.0), new Color(0xF0DAB8), 3.0);
      } else {
         Ui.sink(g, Ui.round(x, 794.0, 243.0, 66.0, 22.0), new Color(0, 0, 0, s > 0 ? 110 : 80));
      }

      Color ink = on ? new Color(0x3F2A19) : new Color(0xE9D3B5);
      String name = Ui.fit(Words.of(label), 2, 24.0, 150.0);
      double w = Ui.width(name, 2, 24.0) + 44.0;
      double left = x + (243.0 - w) / 2.0;
      if (id.equals("flagmode")) {
         GameArt.flag(g, left + 14.0, 827.0, 30.0);
      } else {
         g.setStroke(new BasicStroke(5.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         g.setColor(new Color(0x9A6B40));
         g.draw(new java.awt.geom.Line2D.Double(left + 2.0, 840.0, left + 18.0, 822.0));
         GameArt.put(g, Ui.round(left + 14.0, 811.0, 14.0, 16.0, 5.0), new Color(0x4AD6CE));
      }

      Ui.text(g, name, left + 44.0, 835.0, 2, 24.0, ink, 0);
   }

   private void breaker(Graphics2D g) {
      if (this.breaker == null) {
         this.fresh("breaker");
      }

      GameArt.back(g, "breaker", on -> {
         on.setPaint(Ui.down(0.0, new Color(0x2A3657), 960.0, new Color(0x0C1020)));
         on.fillRect(0, 0, 540, 960);
         Random r = new Random(4L);
         for (int i = 0; i < 60; i++) {
            double s = 3.0 + r.nextInt(3);
            GameArt.put(on, GameArt.box(r.nextInt(540), 150 + r.nextInt(780), s, s), new Color(255, 255, 255, 12 + r.nextInt(30)));
         }

         GameArt.put(on, GameArt.box(0.0, 144.0, 540.0, 6.0), new Color(0x46557F));
         GameArt.put(on, GameArt.box(0.0, 144.0, 8.0, 800.0), new Color(0x46557F));
         GameArt.put(on, GameArt.box(532.0, 144.0, 8.0, 800.0), new Color(0x46557F));
      });
      for (int i = 0; i < Breaker.W * Breaker.H; i++) {
         if (this.breaker.hits(i) > 0) {
            double x = Breaker.LEFT + i % Breaker.W * Breaker.WIDE;
            double y = Breaker.TOP + i / Breaker.W * Breaker.HIGH;
            GameArt.ore(g, this.breaker.kind(i), x + 1.0, y + 1.0, Breaker.WIDE - 2.0, Breaker.HIGH - 2.0);
            if (this.breaker.hits(i) > 1) {
               g.setStroke(new BasicStroke(3.5F));
               g.setColor(new Color(255, 255, 255, 210));
               g.draw(GameArt.box(x + 3.0, y + 3.0, Breaker.WIDE - 6.0, Breaker.HIGH - 6.0));
            }
         }
      }

      Color[] colours = new Color[]{new Color(0x3FA9F5), new Color(0xF9C82F), new Color(0xE8506A)};
      for (double[] gift : this.breaker.gifts()) {
         int kind = (int)gift[2];
         GameArt.put(g, Ui.round(gift[0] - 24.0, gift[1] - 14.0, 48.0, 28.0, 14.0), colours[kind]);
         if (kind == 0) {
            GameArt.put(g, Ui.round(gift[0] - 14.0, gift[1] - 3.0, 28.0, 6.0, 3.0), Color.WHITE);
         } else if (kind == 1) {
            GameArt.put(g, Ui.circle(gift[0] - 7.0, gift[1], 5.0), Color.WHITE);
            GameArt.put(g, Ui.circle(gift[0] + 7.0, gift[1], 5.0), Color.WHITE);
         } else {
            heart(g, gift[0], gift[1], 9.0, Color.WHITE);
         }
      }

      double half = this.breaker.paddle() / 2.0;
      double x = this.breaker.x();
      GameArt.put(g, Ui.round(x - half, Breaker.FLOOR + 5.0, half * 2.0, 18.0, 9.0), new Color(0, 0, 0, 70));
      g.setPaint(Ui.down(Breaker.FLOOR, new Color(0x9CE7FF), Breaker.FLOOR + 18.0, new Color(0x2F8FD8)));
      g.fill(Ui.round(x - half, Breaker.FLOOR, half * 2.0, 18.0, 9.0));
      for (double[] b : this.breaker.balls()) {
         GameArt.put(g, Ui.circle(b[0], b[1], Breaker.R + 4.0), new Color(255, 255, 255, 40));
         GameArt.put(g, Ui.circle(b[0], b[1], Breaker.R), Color.WHITE);
      }

      this.sparks(g);
      for (int i = 0; i < this.breaker.lives(); i++) {
         heart(g, 34.0 + i * 30.0, 906.0, 11.0, new Color(0xE8506A));
      }

      Ui.text(g, Words.of("Level %s", this.breaker.level()), 512.0, 913.0, 1, 20.0, new Color(0xA8B4D6), 2);
      if (this.running && this.breaker.held()) {
         Ui.text(g, Words.of("Click to shoot"), 270.0, 700.0, 1, 24.0, new Color(255, 255, 255, 190), 1);
      }

      this.card(g, "breaker", String.valueOf(this.breaker.score()));
      this.head(g, String.valueOf(this.breaker.score()), this.best("breaker", this.breaker.score()), "breaker");
   }

   private static void heart(Graphics2D g, double x, double y, double r, Color c) {
      Path2D p = new Path2D.Double();
      p.moveTo(x, y + r);
      p.curveTo(x - r * 2.2, y - r * 0.4, x - r * 0.9, y - r * 1.5, x, y - r * 0.4);
      p.curveTo(x + r * 0.9, y - r * 1.5, x + r * 2.2, y - r * 0.4, x, y + r);
      GameArt.put(g, p, c);
   }

   private static Color[] tile(int value) {
      int[] paper = new int[]{0xFFF4E3, 0xFFE7BF, 0xF9B878, 0xF79A5F, 0xF37B57, 0xEC5A3C, 0xF2CF5B, 0xEFC443, 0xEBB92C, 0x8FCB5B, 0x46B58A, 0x4E7FE0};
      int n = Integer.numberOfTrailingZeros(Math.max(2, value)) - 1;
      return new Color[]{new Color(paper[Math.min(paper.length - 1, n)]), n < 2 ? new Color(0x6F5A45) : Color.WHITE};
   }

   private void twenty(Graphics2D g) {
      if (this.twenty == null) {
         this.fresh("2048");
      }

      GameArt.back(g, "2048", on -> {
         on.setPaint(Ui.down(0.0, new Color(0xE9975A), 960.0, new Color(0xA94B32)));
         on.fillRect(0, 0, 540, 960);
         GameArt.put(on, Ui.round(20.0, 226.0, 500.0, 500.0, 26.0), new Color(92, 42, 26, 150));
         for (int i = 0; i < 16; i++) {
            Ui.sink(on, Ui.round(34.0 + i % 4 * 120.0, 240.0 + i / 4 * 120.0, 112.0, 112.0, 16.0), new Color(255, 255, 255, 34));
         }
      });
      boolean pops = false;
      for (int i = 0; i < 16; i++) {
         int value = this.twenty.at(i % 4, i / 4);
         if (value != this.tiles[i]) {
            this.tiles[i] = value;
            this.changed[i] = this.phone.now;
         }

         if (value > 0) {
            double t = Math.clamp((this.phone.now - this.changed[i]) / 150.0, 0.0, 1.0);
            pops |= t < 1.0;
            double k = t >= 1.0 ? 1.0 : 0.72 + 0.28 * t + 0.14 * Math.sin(t * Math.PI);
            double cx = 90.0 + i % 4 * 120.0;
            double cy = 296.0 + i / 4 * 120.0;
            double side = 112.0 * k;
            Color[] c = tile(value);
            Shape block = Ui.round(cx - side / 2.0, cy - side / 2.0, side, side - 5.0, 16.0);
            GameArt.put(g, Ui.round(cx - side / 2.0, cy - side / 2.0 + 5.0, side, side - 5.0, 16.0), Ui.mix(c[0], new Color(0x5A2A1A), 0.42));
            Ui.raise(g, block, c[0], 0.6);
            String s = String.valueOf(value);
            double size = (s.length() < 3 ? 54.0 : (s.length() == 3 ? 44.0 : (s.length() == 4 ? 34.0 : 27.0))) * k;
            Ui.text(g, s, cx, cy + size * 0.36, 2, size, c[1], 1);
         }
      }

      if (pops) {
         this.phone.wake(16);
      }

      if (this.running) {
         boolean sure = this.phone.sure.equals("2048");
         int s = this.phone.hot("new2048", 150.0, 790.0, 240.0, 62.0, () -> this.phone.click(() -> {
            if (this.phone.sure.equals("2048")) {
               this.phone.sure = "";
               this.fresh("2048");
            } else {
               this.phone.sure = "2048";
            }
         }));
         Ui.raise(g, Ui.round(150.0, 790.0, 240.0, 62.0, 31.0), sure ? Ui.RED : (s > 0 ? new Color(0x8E452F) : new Color(0x7A3826)), 3.0);
         String name = Ui.fit(Words.of(sure ? "Really?" : "New game"), 1, 22.0, 170.0);
         double w = Ui.width(name, 1, 22.0);
         Icons.draw(g, "reset", 252.0 - w / 2.0, 821.0, 26.0, Color.WHITE);
         Ui.text(g, name, 274.0 - w / 2.0, 829.0, 1, 22.0, Color.WHITE, 0);
      }

      this.card(g, "2048", String.valueOf(this.twenty.score()));
      this.head(g, String.valueOf(this.twenty.score()), this.best("2048", this.twenty.score()), "2048");
   }
}
