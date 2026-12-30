package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class GamesTest {
   private static String calc(String keys) {
      Calc calc = new Calc();
      keys.chars().forEach(c -> calc.press((char)c));
      return calc.show();
   }

   @Test
   void calculates() {
      assertEquals("0.3", calc("0.1+0.2="));
      assertEquals("20", calc("2+3*4="));
      assertEquals("0.333333333333", calc("1/3="));
      assertEquals("Error", calc("5/0="));
      assertEquals("7", calc("5/0=c7"));
      assertEquals("-5", calc("5n"));
      assertEquals("0.5", calc("50%"));
      assertEquals("12", calc("123b"));
      assertEquals("5", calc("2+3="));
      assertEquals("0", calc("b"));
      assertEquals("9", calc("4+5=="));
      calc("999999999999*999999999999=*999999999999=*999999999999=bb+1=%n.5=");
   }

   /** After % a digit was put behind the result, and a point behind a very big number stopped the calculator. */
   @Test
   void startsANewNumberAfterAResult() {
      assertEquals("3", calc("50%3"));
      assertEquals("0.7", calc("50%.7"));
      assertEquals("401", calc("200+50%*2="));
      assertEquals("7", calc("2+3=n7"));
      assertEquals("-53", calc("5n3"));
      assertEquals("-1.505", calc("1.50n5"));
      assertEquals("-0.05", calc("0.0n5"));
      assertEquals("5", calc("5nn"));
      assertEquals("0", calc("0n"));
      assertEquals("7", calc("5n.bb7"));
      assertEquals("0.5", calc("999999999999*999999999999=n.5+0="));
   }

   @Test
   void neverStops() {
      Random random = new Random(5L);
      Calc calc = new Calc();
      for (int i = 0; i < 300_000; i++) {
         calc.press("0123456789.+-*/=%nnb99999c".charAt(random.nextInt(i % 200 == 0 ? 26 : 25)));
         assertNotNull(calc.show());
         calc.before();
         calc.stacks();
      }
   }

   private static String stacks(String keys) {
      Calc calc = new Calc();
      keys.chars().forEach(c -> calc.press((char)c));
      return java.util.Arrays.toString(calc.stacks());
   }

   @Test
   void countsStacksAndShulkers() {
      assertEquals("[0, 15, 40]", stacks("1000"));
      assertEquals("[2, 3, 8]", stacks("3600+56="));
      assertEquals("[1, 0, 0]", stacks("27*64="));
      assertEquals("null", stacks("63"));
      assertEquals("null", stacks("100n"));
      assertEquals("null", stacks("100.5"));
      assertEquals("null", stacks("5/0="));
      assertEquals("null", stacks("999999999999"));
   }

   @Test
   void snakeEatsGrowsAndDies() {
      Snake snake = new Snake(new Random(1L));
      int before = 0;
      for (int ignored : snake.body()) {
         before++;
      }

      while (snake.head() / Snake.W != snake.food() / Snake.W || snake.head() % Snake.W > snake.food() % Snake.W) {
         snake.turn(0, snake.head() / Snake.W < Snake.H - 1 ? 1 : -1);
         snake.step();
         if (snake.over()) {
            break;
         }

         snake.turn(1, 0);
         snake.turn(-1, 0);
         snake.step();
         if (snake.over() || snake.score() > 0) {
            break;
         }
      }

      for (int i = 0; i < 60; i++) {
         snake.step();
      }

      assertTrue(snake.over());
      assertEquals(3, before);
   }

   @Test
   void snakeCannotTurnBackIntoItself() {
      Snake snake = new Snake(new Random(1L));
      int head = snake.head();
      snake.turn(-1, 0);
      snake.step();
      assertFalse(snake.over());
      assertEquals(head + 1, snake.head());
   }

   @Test
   void tilesJoinOnlyOnce() {
      Twenty game = new Twenty(new Random(1L), new int[]{2, 2, 4, 0, 2, 2, 2, 2, 0, 0, 0, 0, 0, 0, 0, 0});
      assertTrue(game.move(-1, 0));
      assertEquals(4, game.at(0, 0));
      assertEquals(4, game.at(1, 0));
      assertEquals(4, game.at(0, 1));
      assertEquals(4, game.at(1, 1));
      assertEquals(12, game.score());
      Twenty full = new Twenty(new Random(1L), new int[]{2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 2});
      assertTrue(full.over());
      assertFalse(full.move(1, 0));
   }

   @Test
   void blocksStackUpToTheTop() {
      Blocks blocks = new Blocks(new Random(3L));
      for (int i = 0; i < 5000 && !blocks.over(); i++) {
         blocks.turn();
         blocks.fall();
      }

      assertTrue(blocks.over());
   }

   @Test
   void fullRowsGoAway() {
      Random random = new Random(5L);
      int most = 0;
      for (int game = 0; game < 300; game++) {
         Blocks blocks = new Blocks(random);
         while (!blocks.over()) {
            int aim = random.nextInt(Blocks.W) - Blocks.W / 2;
            for (int i = 0; i < random.nextInt(4); i++) {
               blocks.turn();
            }

            for (int i = 0; i < Math.abs(aim); i++) {
               blocks.side(Integer.signum(aim));
            }

            while (blocks.fall()) {
            }
         }

         most = Math.max(most, blocks.score());
      }

      assertTrue(most >= 10);
   }

   @Test
   void allSevenBlocksComeInEveryBag() {
      Blocks blocks = new Blocks(new Random(8L));
      java.util.Set<Integer> seen = new java.util.HashSet<>();
      for (int i = 0; i < 7; i++) {
         seen.add(blocks.kind());
         blocks.drop();
      }

      assertEquals(7, seen.size());
   }

   @Test
   void aBlockIsPutAwayOnlyOnce() {
      Blocks blocks = new Blocks(new Random(8L));
      int first = blocks.kind();
      blocks.keep();
      int second = blocks.kind();
      assertEquals(first, blocks.kept());
      blocks.keep();
      assertEquals(second, blocks.kind(), "only one change for each block");
      blocks.drop();
      blocks.keep();
      assertEquals(first, blocks.kind());
   }

   /** The first step of the shortest way to a place, or null. */
   private static int[] way(Snake snake, int to) {
      int[] from = new int[Snake.W * Snake.H];
      java.util.Arrays.fill(from, -1);
      for (int p : snake.body()) {
         from[p] = -2;
      }

      java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>(java.util.List.of(to));
      from[to] = to;
      int head = snake.head();
      while (!todo.isEmpty()) {
         int at = todo.poll();
         for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int x = at % Snake.W + d[0];
            int y = at / Snake.W + d[1];
            int n = x + y * Snake.W;
            if (x >= 0 && y >= 0 && x < Snake.W && y < Snake.H) {
               if (n == head) {
                  return new int[]{-d[0], -d[1]};
               } else if (from[n] == -1) {
                  from[n] = at;
                  todo.add(n);
               }
            }
         }
      }

      return null;
   }

   @Test
   void aGoldenAppleComesAndGoes() {
      Snake snake = new Snake(new Random(2L));
      int steps = 0;
      while (snake.gold() < 0) {
         int[] to = way(snake, snake.food());
         assertNotNull(to);
         snake.turn(to[0], to[1]);
         snake.step();
         assertFalse(snake.over());
         assertTrue(++steps < 2000);
      }

      assertEquals(5, snake.score());
      int[] to;
      while (snake.gold() >= 0 && (to = way(snake, snake.gold())) != null) {
         snake.turn(to[0], to[1]);
         snake.step();
      }

      assertEquals(10, snake.score(), "a golden apple counts five");
   }

   @Test
   void aGoodBeeGetsThroughEveryGap() {
      for (long seed = 0L; seed < 20L; seed++) {
         Bee bee = new Bee(new Random(seed));
         for (int i = 0; i < 125 * 240 && bee.score() < 35; i++) {
            double[] next = bee.logs().stream().filter(l -> l[0] + Bee.WIDE > Bee.X - Bee.R).findFirst().orElseThrow();
            // Far from the trunk it aims at the next gap already.
            if (bee.y() > next[1] + 32.0 && bee.speed() > -150.0) {
               bee.flap();
            }

            bee.step(0.008);
            assertFalse(bee.over(), "seed " + seed + " score " + bee.score());
         }

         assertEquals(35, bee.score());
      }
   }

   @Test
   void theSlimeCanAlwaysGetHigher() {
      for (long seed = 0L; seed < 20L; seed++) {
         Jump jump = new Jump(new Random(seed));
         for (int i = 0; i < 125 * 200 && jump.score() < 600; i++) {
            // The highest step it can still come down on in time.
            Jump.Step to = jump.steps().stream().filter(s -> {
               double under = jump.speed() * jump.speed() + 3500.0 * (jump.y() - s.y);
               double time = under < 0.0 ? 0.0 : (jump.speed() + Math.sqrt(under)) / 1750.0;
               return !s.gone && s.kind != 'b' && under > 40000.0 && Math.abs(s.x + s.way * time + Jump.WIDE / 2.0 - jump.x()) < 480.0 * (time - 0.12);
            }).max(java.util.Comparator.comparingDouble(s -> s.y)).orElseGet(() -> jump.steps().stream().filter(s -> s.kind != 'b' && s.y < jump.y()).findFirst().orElse(null));
            jump.step(0.008, 0, to == null ? jump.x() : to.x + Jump.WIDE / 2.0);
            assertFalse(jump.over(), "seed " + seed + " score " + jump.score());
         }

         assertTrue(jump.score() >= 600, "seed " + seed + " got to " + jump.score());
      }
   }

   @Test
   void theFirstClickIsNeverACreeperAndEveryFieldCanBeWon() {
      for (long seed = 0L; seed < 300L; seed++) {
         Mines mines = new Mines(new Random(seed));
         mines.open((int)(seed % (Mines.W * Mines.H)));
         assertFalse(mines.lost());
         int creepers = 0;
         for (int i = 0; i < Mines.W * Mines.H; i++) {
            if (mines.creeper(i)) {
               mines.flag(i);
               creepers++;
            } else if (!mines.isOpen(i)) {
               mines.open(i);
            }
         }

         assertEquals(Mines.CREEPERS, creepers);
         assertTrue(mines.won());
      }

      Mines mines = new Mines(new Random(1L));
      mines.open(0);
      for (int i = 0; i < Mines.W * Mines.H; i++) {
         if (mines.creeper(i)) {
            mines.flag(i);
            mines.open(i);
            assertFalse(mines.lost(), "a flag protects");
            mines.flag(i);
            mines.open(i);
            assertTrue(mines.lost());
            break;
         }
      }
   }

   @Test
   void bricksCanAllBeBroken() {
      for (long seed = 0L; seed < 8L; seed++) {
         Breaker game = new Breaker(new Random(seed));
         Random hand = new Random(seed);
         double off = 0.0;
         for (int i = 0; i < 125 * 900 && game.level() < 5; i++) {
            game.shoot();
            double[] low = game.balls().stream().max(java.util.Comparator.comparingDouble(b -> b[1])).orElseThrow();
            if (i % 100 == 0) {
               off = (hand.nextDouble() - 0.5) * game.paddle() * 0.8;
            }

            game.step(0.008, 0, Math.max(0.0, low[0] + off));
            for (double[] b : game.balls()) {
               assertTrue(b[0] > 0.0 && b[0] < 540.0 && b[1] > 130.0, "the ball stays inside");
            }
         }

         assertEquals(3, game.lives() >= 3 ? 3 : game.lives());
         assertTrue(game.level() >= 5, "seed " + seed + " level " + game.level() + " score " + game.score());
      }
   }

   @Test
   void everyTranslationIsComplete() {
      Pattern hole = Pattern.compile("%s");
      for (String[][] table : new String[][][]{Words.TEXTS, Words.SENTENCES}) {
         for (String[] text : table) {
            assertEquals(3, text.length);
            for (String t : text) {
               assertFalse(t.isBlank(), text[0]);
               assertEquals(hole.matcher(text[0]).results().count(), hole.matcher(t).results().count(), text[0]);
            }
         }
      }

      Words.use("ru");
      assertEquals("Bob не в сети.", Words.said("Bob is not online."));
      assertEquals("Звонок 03:12", Words.said("Call 03:12"));
      Words.use("en");
      assertEquals("Bob is not online.", Words.said("Bob is not online."));
   }
}
