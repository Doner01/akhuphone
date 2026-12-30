package uz.akhu.phone.mod.ui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** The calculator, without its looks. Keys: 0-9 . + - * / = % n (plus or minus) c (clear) b (one back). */
final class Calc {
   private static final int DIGITS = 12;
   private String show = "0";
   private BigDecimal left;
   private char op;
   private boolean fresh = true;
   /** The number was worked out by a key, so the next digit starts a new one, but it still counts as the second number. */
   private boolean done;
   private boolean bad;

   String show() {
      return this.bad ? "Error" : this.show;
   }

   /** The first number and what will be done with it, or an empty text. */
   String before() {
      return this.left == null ? "" : text(this.left) + " " + sign(this.op);
   }

   /** How many full shulker boxes, stacks and single items a whole number of items makes, or null when that says nothing new. */
   int[] stacks() {
      if (this.bad || !this.show.matches("\\d{2,9}")) {
         return null;
      }

      int n = Integer.parseInt(this.show);
      return n < 64 ? null : new int[]{n / 1728, n % 1728 / 64, n % 64};
   }

   static String sign(char op) {
      return switch (op) {
         case '*' -> "×";
         case '/' -> "÷";
         case '-' -> "−";
         default -> String.valueOf(op);
      };
   }

   void press(char key) {
      if (this.bad && key != 'c') {
         return;
      }

      switch (key) {
         case '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> {
            if (this.fresh || this.done || this.show.equals("0")) {
               this.show = "";
            }

            if (this.show.chars().filter(Character::isDigit).count() < DIGITS) {
               this.show = this.show + key;
            }

            this.fresh = false;
            this.done = false;
         }
         case '.' -> {
            this.show = this.fresh || this.done ? "0." : (this.show.contains(".") ? this.show : this.show + ".");
            this.fresh = false;
            this.done = false;
         }
         case '+', '-', '*', '/' -> {
            if (this.left != null && !this.fresh) {
               this.count();
            }

            if (!this.bad) {
               this.left = new BigDecimal(this.show);
               this.op = key;
               this.fresh = true;
               this.done = false;
            }
         }
         case '=' -> {
            if (this.left != null) {
               this.count();
               this.left = null;
               this.fresh = true;
               this.done = false;
            }
         }
         case '%' -> {
            this.show = text(new BigDecimal(this.show).movePointLeft(2));
            this.fresh = false;
            this.done = true;
         }
         case 'n' -> {
            // A number that is still being typed keeps its last zeros and its point.
            if (!this.show.equals("0")) {
               this.show = this.show.startsWith("-") ? this.show.substring(1) : "-" + this.show;
            }

            this.done = this.done || this.fresh;
            this.fresh = false;
         }
         case 'b' -> {
            boolean last = this.fresh || this.show.length() <= 1 || this.show.length() == 2 && this.show.startsWith("-") || this.show.contains("E");
            this.show = last ? "0" : this.show.substring(0, this.show.length() - 1);
            if (this.show.equals("-0")) {
               this.show = "0";
            }

            this.fresh = false;
            this.done = false;
         }
         case 'c' -> {
            this.show = "0";
            this.left = null;
            this.fresh = true;
            this.done = false;
            this.bad = false;
         }
         default -> {
         }
      }
   }

   private void count() {
      BigDecimal right = new BigDecimal(this.show);
      if (this.op == '/' && right.signum() == 0) {
         this.bad = true;
      } else {
         BigDecimal value = switch (this.op) {
            case '+' -> this.left.add(right);
            case '-' -> this.left.subtract(right);
            case '*' -> this.left.multiply(right);
            default -> this.left.divide(right, MathContext.DECIMAL64);
         };
         this.bad = value.precision() - value.scale() > 99;
         this.show = this.bad ? "0" : text(value);
      }
   }

   private static String text(BigDecimal value) {
      BigDecimal round = value.round(new MathContext(DIGITS, RoundingMode.HALF_UP)).stripTrailingZeros();
      if (round.signum() == 0) {
         return "0";
      } else {
         String plain = round.toPlainString();
         return plain.length() <= DIGITS + 4 ? plain : round.round(new MathContext(8)).toString();
      }
   }
}
