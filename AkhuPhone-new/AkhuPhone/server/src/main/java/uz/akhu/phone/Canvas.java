package uz.akhu.phone;

import java.awt.Color;
import java.util.Arrays;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MinecraftFont;
import org.bukkit.map.MapFont.CharacterSprite;

final class Canvas {
   static final int W = 72;
   static final int H = 122;
   private static final int LEFT = 28;
   private static final int TOP = 3;
   private static final int[] BAYER = new int[]{0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
   private static final int[] RGB = new int[256];
   private static final byte[] NEAREST = nearest();
   private static final byte[] BODY = body();
   private static final String SMALL = "A25755B65656C34443D65556E74647F74644G34553H55755I72227J11152K55655L44447M57755N65555O25552P65644Q25563R65655S34216T72222U55557V55552W55775X55255Y55222Z71247075557126227261247361216455711574616674757771122875757975717:02020.00002,00024-00700+02720!22202?61202/11244'22000_00007(12221)42224%51245";
   private static final String CYRILLIC = "абвгдеёжзийклмнопрстуфхцчшщъыьэюяўқғҳ";
   private static final String[] LATIN = new String[]{
      "a",
      "b",
      "v",
      "g",
      "d",
      "e",
      "yo",
      "j",
      "z",
      "i",
      "y",
      "k",
      "l",
      "m",
      "n",
      "o",
      "p",
      "r",
      "s",
      "t",
      "u",
      "f",
      "x",
      "ts",
      "ch",
      "sh",
      "sh",
      "'",
      "i",
      "",
      "e",
      "yu",
      "ya",
      "o'",
      "q",
      "g'",
      "h"
   };
   final int[] px = new int[8784];

   void clear(int var1) {
      Arrays.fill(this.px, var1);
   }

   void set(int var1, int var2, int var3) {
      if (var1 >= 0 && var2 >= 0 && var1 < 72 && var2 < 122) {
         this.px[var2 * 72 + var1] = var3;
      }
   }

   void blend(int var1, int var2, int var3, int var4) {
      if (var1 >= 0 && var2 >= 0 && var1 < 72 && var2 < 122) {
         this.px[var2 * 72 + var1] = mix(this.px[var2 * 72 + var1], var3, var4);
      }
   }

   static int mix(int var0, int var1, int var2) {
      int var3 = ((var0 >> 16 & 0xFF) * (255 - var2) + (var1 >> 16 & 0xFF) * var2) / 255;
      int var4 = ((var0 >> 8 & 0xFF) * (255 - var2) + (var1 >> 8 & 0xFF) * var2) / 255;
      int var5 = ((var0 & 0xFF) * (255 - var2) + (var1 & 0xFF) * var2) / 255;
      return var3 << 16 | var4 << 8 | var5;
   }

   void rect(int var1, int var2, int var3, int var4, int var5) {
      for (int var6 = Math.max(0, var2); var6 < Math.min(122, var2 + var4); var6++) {
         for (int var7 = Math.max(0, var1); var7 < Math.min(72, var1 + var3); var7++) {
            this.px[var6 * 72 + var7] = var5;
         }
      }
   }

   void shade(int var1, int var2, int var3, int var4, int var5, int var6) {
      for (int var7 = var2; var7 < var2 + var4; var7++) {
         for (int var8 = var1; var8 < var1 + var3; var8++) {
            this.blend(var8, var7, var5, var6);
         }
      }
   }

   void round(int var1, int var2, int var3, int var4, int var5) {
      this.rect(var1 + 1, var2, var3 - 2, var4, var5);
      this.rect(var1, var2 + 1, var3, var4 - 2, var5);
   }

   void image(int[] var1, int var2, int var3, int var4, int var5) {
      for (int var6 = 0; var6 < var3; var6++) {
         for (int var7 = 0; var7 < var2; var7++) {
            this.set(var4 + var7, var5 + var6, var1[var6 * var2 + var7]);
         }
      }
   }

   static String plain(String var0) {
      StringBuilder var1 = new StringBuilder();
      var0.codePoints().forEach(var1x -> {
         int var2 = Character.toLowerCase(var1x);
         int var3 = var2 < 65536 ? "абвгдеёжзийклмнопрстуфхцчшщъыьэюяўқғҳ".indexOf(var2) : -1;
         if (var3 >= 0) {
            var1.append(var1x == var2 ? LATIN[var3] : LATIN[var3].toUpperCase());
         } else if (var1x == 0xFE0F || var1x == 0x200D || var1x >= 0x1F3FB && var1x <= 0x1F3FF) {
            // parts of an emoji that draw nothing on the map
         } else if (var1x >= 0x1F600 && var1x <= 0x1F64F) {
            var1.append(":)");
         } else if (var1x == 0x2764 || var1x >= 0x1F493 && var1x <= 0x1F49F) {
            var1.append("<3");
         } else if (var1x >= 0x1F300 || var1x >= 0x2600 && var1x <= 0x27BF) {
            var1.append('*');
         } else if (var1x != 8216 && var1x != 8217 && var1x != 699 && var1x != 700 && var1x != 96) {
            var1.append(var1x >= 32 && var1x < 127 ? (char)var1x : '?');
         } else {
            var1.append('\'');
         }
      });
      return var1.toString();
   }

   static int width(String var0) {
      int var1 = 0;

      for (char var5 : plain(var0).toCharArray()) {
         CharacterSprite var6 = MinecraftFont.Font.getChar(var5);
         var1 += var6 == null ? 4 : var6.getWidth() + 1;
      }

      return Math.max(0, var1 - 1);
   }

   int text(int var1, int var2, String var3, int var4) {
      for (char var8 : plain(var3).toCharArray()) {
         CharacterSprite var9 = MinecraftFont.Font.getChar(var8);
         if (var9 == null) {
            var1 += 4;
         } else {
            for (int var10 = 0; var10 < var9.getHeight(); var10++) {
               for (int var11 = 0; var11 < var9.getWidth(); var11++) {
                  if (var9.get(var10, var11)) {
                     this.set(var1 + var11, var2 + var10, var4);
                  }
               }
            }

            var1 += var9.getWidth() + 1;
         }
      }

      return var1;
   }

   void big(int var1, int var2, String var3, int var4) {
      for (char var8 : plain(var3).toCharArray()) {
         CharacterSprite var9 = MinecraftFont.Font.getChar(var8);

         for (int var10 = 0; var10 < var9.getWidth() * var9.getHeight(); var10++) {
            if (var9.get(var10 / var9.getWidth(), var10 % var9.getWidth())) {
               this.rect(var1 + var10 % var9.getWidth() * 2, var2 + var10 / var9.getWidth() * 2, 2, 2, var4);
            }
         }

         var1 += var9.getWidth() * 2 + 2;
      }
   }

   void centered(int var1, String var2, int var3) {
      this.text((72 - width(var2)) / 2, var1, var2, var3);
   }

   static int smallWidth(String var0) {
      return plain(var0).length() * 4 - 1;
   }

   void small(int var1, int var2, String var3, int var4) {
      for (char var8 : plain(var3).toUpperCase().toCharArray()) {
         for (int var9 = 0;
            var9
               < "A25755B65656C34443D65556E74647F74644G34553H55755I72227J11152K55655L44447M57755N65555O25552P65644Q25563R65655S34216T72222U55557V55552W55775X55255Y55222Z71247075557126227261247361216455711574616674757771122875757975717:02020.00002,00024-00700+02720!22202?61202/11244'22000_00007(12221)42224%51245"
                  .length();
            var9 += 6
         ) {
            if ("A25755B65656C34443D65556E74647F74644G34553H55755I72227J11152K55655L44447M57755N65555O25552P65644Q25563R65655S34216T72222U55557V55552W55775X55255Y55222Z71247075557126227261247361216455711574616674757771122875757975717:02020.00002,00024-00700+02720!22202?61202/11244'22000_00007(12221)42224%51245"
                  .charAt(var9)
               == var8) {
               for (int var10 = 0; var10 < 15; var10++) {
                  if ((
                        "A25755B65656C34443D65556E74647F74644G34553H55755I72227J11152K55655L44447M57755N65555O25552P65644Q25563R65655S34216T72222U55557V55552W55775X55255Y55222Z71247075557126227261247361216455711574616674757771122875757975717:02020.00002,00024-00700+02720!22202?61202/11244'22000_00007(12221)42224%51245"
                                    .charAt(var9 + 1 + var10 / 3)
                                 - '0'
                              >> 2 - var10 % 3
                           & 1
                     )
                     == 1) {
                     this.set(var1 + var10 % 3, var2 + var10 / 3, var4);
                  }
               }
            }
         }

         var1 += 4;
      }
   }

   void smallCentered(int var1, int var2, int var3, String var4, int var5) {
      this.small(var1 + (var2 - smallWidth(var4)) / 2, var3, var4, var5);
   }

   static byte near(int var0) {
      return NEAREST[var0 >> 9 & 31744 | var0 >> 6 & 992 | var0 >> 3 & 31];
   }

   static int rgb(byte var0) {
      return RGB[var0 & 0xFF];
   }

   static int[] dither(int[] var0, int var1) {
      for (int var2 = 0; var2 < var0.length; var2++) {
         int var3 = BAYER[(var2 / var1 & 3) * 4 + (var2 % var1 & 3)] - 7;
         int var4 = var0[var2];
         var0[var2] = rgb(
            near(
               Math.clamp((long)((var4 >> 16 & 0xFF) + var3), 0, 255) << 16
                  | Math.clamp((long)((var4 >> 8 & 0xFF) + var3), 0, 255) << 8
                  | Math.clamp((long)((var4 & 0xFF) + var3), 0, 255)
            )
         );
      }

      return var0;
   }

   byte[] toMap() {
      byte[] var1 = (byte[])BODY.clone();

      for (int var2 = 0; var2 < 122; var2++) {
         for (int var3 = 0; var3 < 72; var3++) {
            if (var3 != 0 && var3 != 71 || var2 != 0 && var2 != 121) {
               var1[(var2 + 3) * 128 + var3 + 28] = near(this.px[var2 * 72 + var3]);
            }
         }
      }

      return var1;
   }

   private static byte[] body() {
      byte[] var0 = new byte[16384];

      for (int var1 = 0; var1 < 128; var1++) {
         for (int var2 = 25; var2 < 103; var2++) {
            int var3 = Math.min(Math.min(var2 - 28 + 3, 102 - var2), Math.min(var1, 127 - var1));
            int var4 = Math.min(var2 - 28 + 3, 102 - var2) + Math.min(var1, 127 - var1);
            if (var4 >= 2) {
               var0[var1 * 128 + var2] = near(var3 != 0 && var4 != 2 ? 1052696 : 4864632);
            }
         }
      }

      return var0;
   }

   private static byte[] nearest() {
      Color[] var0 = new Color[256];

      for (int var1 = 4; var1 < 248; var1++) {
         var0[var1] = MapPalette.getColor((byte)var1);
         RGB[var1] = var0[var1].getRGB() & 16777215;
      }

      byte[] var19 = new byte[32768];

      for (int var2 = 0; var2 < var19.length; var2++) {
         int var3 = (var2 >> 10) * 255 / 31;
         int var4 = (var2 >> 5 & 31) * 255 / 31;
         int var5 = (var2 & 31) * 255 / 31;
         double var6 = Double.MAX_VALUE;

         for (int var8 = 4; var8 < 248; var8++) {
            double var9 = (var3 + var0[var8].getRed()) / 2.0;
            double var11 = var3 - var0[var8].getRed();
            double var13 = var4 - var0[var8].getGreen();
            double var15 = var5 - var0[var8].getBlue();
            double var17 = (2.0 + var9 / 256.0) * var11 * var11 + 4.0 * var13 * var13 + (2.0 + (255.0 - var9) / 256.0) * var15 * var15;
            if (var17 < var6) {
               var6 = var17;
               var19[var2] = (byte)var8;
            }
         }
      }

      return var19;
   }
}
