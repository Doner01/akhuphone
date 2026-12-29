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
   private boolean bad;

   String show() {
      return this.bad ? "Error" : this.show;
   }

   /** The first number and what will be done with it, or an empty text. */
   String before() {
      return this.left == null ? "" : text(this.left) + " " + sign(this.op);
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
            if (this.fresh || this.show.equals("0")) {
               this.show = "";
            }

            if (this.show.chars().filter(Character::isDigit).count() < DIGITS) {
               this.show = this.show + key;
            }

            this.fresh = false;
         }
         case '.' -> {
            this.show = this.fresh ? "0." : (this.show.contains(".") ? this.show : this.show + ".");
            this.fresh = false;
         }
         case '+', '-', '*', '/' -> {
            if (this.left != null && !this.fresh) {
               this.count();
            }

            if (!this.bad) {
               this.left = new BigDecimal(this.show);
               this.op = key;
               this.fresh = true;
            }
         }
         case '=' -> {
            if (this.left != null) {
               this.count();
               this.left = null;
               this.fresh = true;
            }
         }
         case '%' -> this.put(new BigDecimal(this.show).movePointLeft(2));
         case 'n' -> this.put(new BigDecimal(this.show).negate());
         case 'b' -> {
            boolean last = this.fresh || this.show.length() <= 1 || this.show.length() == 2 && this.show.startsWith("-") || this.show.contains("E");
            this.show = last ? "0" : this.show.substring(0, this.show.length() - 1);
            this.fresh = false;
         }
         case 'c' -> {
            this.show = "0";
            this.left = null;
            this.fresh = true;
            this.bad = false;
         }
         default -> {
         }
      }
   }

   private void put(BigDecimal value) {
      this.show = text(value);
      this.fresh = false;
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
