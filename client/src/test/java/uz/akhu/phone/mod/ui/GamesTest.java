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
