package uz.akhu.phone;

final class Art {
   static final String[] WALLPAPERS = new String[]{
      "SUNSET", "CITY", "CRYSTAL", "AKHU", "SAKURA", "WAVES", "GALAXY", "LAVA", "CREEPER", "AURORA", "SILK", "MINIMAL", "BLOCKS", "PLANET"
   };
   private static final Art.Paint[] PAINTS = new Art.Paint[]{
      Art::sunset,
      Art::city,
      Art::crystal,
      Art::akhu,
      Art::sakura,
      Art::waves,
      Art::galaxy,
      Art::lava,
      Art::creeper,
      Art::aurora,
      Art::silk,
      Art::minimal,
      Art::blocks,
      Art::planet
   };

   private Art() {
   }

   static int[] wallpaper(int var0) {
      Art.Paint var1 = PAINTS[Math.floorMod(var0, PAINTS.length)];
      int[] var2 = new int[8784];

      for (int var3 = 0; var3 < var2.length; var3++) {
         int var4 = 0;
         int var5 = 0;
         int var6 = 0;

         for (int var7 = 0; var7 < 9; var7++) {
            int var8 = var1.at(var3 % 72 + (var7 % 3 + 0.5) / 3.0, var3 / 72 + (var7 / 3 + 0.5) / 3.0);
            var4 += var8 >> 16 & 0xFF;
            var5 += var8 >> 8 & 0xFF;
            var6 += var8 & 0xFF;
         }

         var2[var3] = var4 / 9 << 16 | var5 / 9 << 8 | var6 / 9;
      }

      return Canvas.dither(var2, 72);
   }

   private static double hash(int var0, int var1) {
      int var2 = var0 * 374761393 + var1 * 668265263;
      var2 = (var2 ^ var2 >>> 13) * 1274126177;
      return ((var2 ^ var2 >>> 16) & 65535) / 65536.0;
   }

   private static double noise(double var0, double var2) {
      int var4 = (int)Math.floor(var0);
      int var5 = (int)Math.floor(var2);
      double var6 = smooth(0.0, 1.0, var0 - var4);
      double var8 = smooth(0.0, 1.0, var2 - var5);
      return (hash(var4, var5) * (1.0 - var6) + hash(var4 + 1, var5) * var6) * (1.0 - var8)
         + (hash(var4, var5 + 1) * (1.0 - var6) + hash(var4 + 1, var5 + 1) * var6) * var8;
   }

   private static double cloud(double var0, double var2) {
      return noise(var0, var2) * 0.55 + noise(var0 * 2.0 + 7.0, var2 * 2.0 + 3.0) * 0.3 + noise(var0 * 4.0 + 1.0, var2 * 4.0 + 9.0) * 0.15;
   }

   private static double smooth(double var0, double var2, double var4) {
      double var6 = Math.clamp((var4 - var0) / (var2 - var0), 0.0, 1.0);
      return var6 * var6 * (3.0 - 2.0 * var6);
   }

   private static int mix(int var0, int var1, double var2) {
      return Canvas.mix(var0, var1, (int)(Math.clamp(var2, 0.0, 1.0) * 255.0));
   }

   private static int glow(int var0, int var1, double var2) {
      double var4 = Math.clamp(var2, 0.0, 2.0);
      return (int)Math.min(255.0, (var0 >> 16 & 0xFF) + (var1 >> 16 & 0xFF) * var4) << 16
         | (int)Math.min(255.0, (var0 >> 8 & 0xFF) + (var1 >> 8 & 0xFF) * var4) << 8
         | (int)Math.min(255.0, (var0 & 0xFF) + (var1 & 0xFF) * var4);
   }

   private static int grad(double var0, int... var2) {
      double var3 = Math.clamp(var0, 0.0, 1.0) * (var2.length - 1);
      int var5 = Math.min((int)var3, var2.length - 2);
      return mix(var2[var5], var2[var5 + 1], var3 - var5);
   }

   private static int stars(int var0, double var1, double var3, double var5, double var7) {
      double var9 = hash((int)var1 + 91, (int)var3 + 17);
      return var9 < var5 ? glow(var0, 14542079, var7 * (var3 > 13.0 && var3 < 41.0 ? 0.45 : 1.0) * (0.35 + 0.65 * var9 / var5)) : var0;
   }

   private static double line(double var0, double var2, double var4, double var6, double var8, double var10) {
      double var12 = Math.clamp(
         ((var0 - var4) * (var8 - var4) + (var2 - var6) * (var10 - var6)) / ((var8 - var4) * (var8 - var4) + (var10 - var6) * (var10 - var6)), 0.0, 1.0
      );
      return Math.hypot(var0 - var4 - var12 * (var8 - var4), var2 - var6 - var12 * (var10 - var6));
   }

   private static double ridge(double var0, double var2, double var4, int var6) {
      double var7 = var0 / var2 + var6 * 3.7;
      double var9 = Math.abs(noise(var7, var6) * 2.0 - 1.0);
      return var4 * (1.0 - var9) + (noise(var7 * 5.0, var6 + 4) - 0.5) * var4 * 0.28;
   }

   private static boolean pine(double var0, double var2, double var4, double var6, double var8) {
      double var10 = (var2 - var6 + var8) / var8;
      return var10 > 0.0 && var10 < 1.0 && Math.abs(var0 - var4) < var8 * 0.27 * (var10 * 0.7 + var10 * 4.0 % 1.0 * 0.3);
   }

   private static int sunset(double var0, double var2) {
      int var4 = grad(var2 / 92.0, 1971270, 4071270, 8006772, 13125738, 16090441, 16762475);
      double var5 = Math.hypot(var0 - 45.0, var2 - 77.0);
      var4 = glow(var4, 16747068, 0.45 * Math.exp(-var5 / 13.0));
      if (var5 < 9.0) {
         var4 = grad((var2 - 68.0) / 18.0, 16774072, 16762976);
      }

      double var7 = noise(var0 / 22.0, var2 / 2.6);
      var4 = mix(var4, 16751224, smooth(0.62, 0.9, var7) * smooth(38.0, 60.0, var2) * 0.55);
      if (var2 > 90.0 - ridge(var0, 26.0, 16.0, 2)) {
         var4 = grad((var2 - 72.0) / 26.0, 10108788, 14184542);
      }

      if (var2 > 102.0 - ridge(var0, 21.0, 20.0, 5)) {
         var4 = grad((var2 - 82.0) / 24.0, 5514847, 9190502);
      }

      if (var2 > 116.0 - ridge(var0, 17.0, 17.0, 9)) {
         var4 = grad((var2 - 98.0) / 24.0, 2495036, 1182242);
      }

      return stars(var4, var0, var2, var2 < 45.0 ? 0.012 : 0.0, 0.6);
   }

   private static int city(double var0, double var2) {
      double var4 = 108.0;
      boolean var6 = var2 > var4;
      double var7 = var6 ? var4 - (var2 - var4) * 1.9 : var2;
      double var9 = var6 ? var0 + Math.sin(var2 * 2.4) * 1.1 : var0;
      int var11 = grad(var7 / 98.0, 526882, 1053760, 3809906, 9058954, 14706826);
      double var12 = Math.hypot(var9 - 58.0, var7 - 9.0);
      var11 = glow(var11, 8425680, 0.35 * Math.exp(-var12 / 7.0));
      if (var12 < 4.5 && Math.hypot(var9 - 56.0, var7 - 7.6) > 4.0) {
         var11 = 16051928;
      }

      var11 = stars(var11, var9, var7, var7 < 60.0 ? 0.012 : 0.0, 0.55);

      for (int var14 = 0; var14 < 2; var14++) {
         int var15 = var14 == 0 ? 8 : 11;
         int var16 = (int)Math.floor((var9 + var14 * 5) / var15);
         int var17 = (int)Math.floor(var9 + var14 * 5) - var16 * var15;
         double var18 = (var14 == 0 ? 62 : 80) + hash(var16, var14 + 40) * 20.0;
         boolean var20 = var17 == var15 / 2 && hash(var16, var14 + 60) > 0.5 && var7 > var18 - 6.0;
         if (var7 > var18 && var17 < var15 - var14 || var20) {
            var11 = var14 == 0 ? grad((var7 - 60.0) / 50.0, 3352700, 5909630) : grad((var7 - 80.0) / 30.0, 921388, 1709632);
            int var21 = (int)Math.floor(var7 - Math.floor(var18));
            if (!var20 && var17 % 2 == 1 && var17 < var15 - 1 && var21 % 3 == 2) {
               double var22 = hash((int)Math.floor(var9) + var14 * 100, (int)Math.floor(var7) + 300);
               var11 = var22 > 0.5 ? mix(var11, var22 > 0.9 ? 8380671 : (var22 > 0.7 ? 16765546 : 16751690), var14 == 0 ? 0.5 : 0.95) : var11;
            }
         }
      }

      return var6 ? mix(var11, 658472, 0.2 + (var2 - var4) / 40.0) : var11;
   }

   private static int crystal(double var0, double var2) {
      double var4 = Math.hypot((var0 - 36.0) / 0.8, var2 - 72.0);
      int var6 = grad(var4 / 75.0, 9062616, 5514912, 2888802, 1313332);
      var6 = mix(var6, 788000, 0.6 * smooth(0.4, 0.75, cloud(var0 / 13.0, var2 / 13.0)));
      double var7 = Math.min(var0, 72.0 - var0) - 5.0 - 9.0 * noise(var2 / 9.0, var0 < 36.0 ? 3.0 : 8.0) + 12.0 * smooth(30.0, 0.0, var2) - 12.0;
      var6 = var7 < -12.0 ? mix(var6, 853794, 0.75) : var6;
      double[][] var9 = new double[][]{
         {20.0, 124.0, 27.0, 78.0, 5.0},
         {52.0, 124.0, 47.0, 84.0, 5.0},
         {8.0, 126.0, 13.0, 86.0, 6.0},
         {65.0, 126.0, 60.0, 76.0, 6.0},
         {36.0, 128.0, 37.0, 92.0, 7.0},
         {-2.0, 120.0, 7.0, 101.0, 5.0},
         {74.0, 122.0, 66.0, 100.0, 5.0},
         {24.0, 128.0, 21.0, 104.0, 5.0},
         {50.0, 128.0, 53.0, 105.0, 5.0},
         {5.0, -6.0, 9.0, 15.0, 5.0},
         {66.0, -6.0, 62.0, 19.0, 5.0},
         {17.0, -6.0, 19.0, 7.0, 4.0},
         {54.0, -6.0, 52.0, 8.0, 4.0}
      };

      for (int var10 = 0; var10 < var9.length; var10++) {
         double[] var11 = var9[var10];
         double var12 = Math.hypot(var11[2] - var11[0], var11[3] - var11[1]);
         double var14 = (var11[2] - var11[0]) / var12;
         double var16 = (var11[3] - var11[1]) / var12;
         double var18 = (var0 - var11[0]) * var14 + (var2 - var11[1]) * var16;
         double var20 = (var0 - var11[0]) * -var16 + (var2 - var11[1]) * var14;
         double var22 = var11[4] * Math.min(1.0, (var12 - var18) / (var11[4] * 1.7));
         var6 = glow(var6, 10506495, 0.16 * Math.exp(-line(var0, var2, var11[0], var11[1], var11[2], var11[3]) / 5.0));
         if (var18 > 0.0 && Math.abs(var20) < var22) {
            double var24 = var18 / var12;
            int var26 = var10 > 8 ? 2757720 : 6959044;
            var24 *= var10 > 8 ? 0.3 : 1.0;
            var6 = var20 < -var22 * 0.25
               ? grad(var24, var26, 11957247, 15782143)
               : (var20 < var22 * 0.35 ? grad(var24, var26, 9325803, 13802495) : grad(var24, 3019888, 5974964, 10247408));
            var6 = Math.abs(var20 + var22 * 0.25) < 0.4 ? mix(var6, 16777215, 0.45 * var24) : var6;
         }
      }

      return stars(var6, var0, var2, var2 > 45.0 && var2 < 90.0 ? 0.008 : 0.0, 0.8);
   }

   private static int akhu(double var0, double var2) {
      double var4 = 90.0;
      int var6 = grad(var2 / var4, 460314, 920108, 1838920, 4855408);
      var6 = stars(var6, var0, var2, var2 < 80.0 ? 0.012 : 0.0, 0.5);
      if (var2 > var4) {
         double var7 = (var2 - var4 + 1.5) / 33.0;
         double var9 = Math.abs(((var0 - 36.0) / var7 / 11.0 + 100.5) % 1.0 - 0.5) * var7 * 11.0;
         double var11 = Math.abs((3.2 / var7 + 0.5) % 1.0 - 0.5) * var7 * var7 * 10.0;
         var6 = grad(var7, 3805280, 1181740);
         var6 = glow(var6, 13644000, 0.65 * Math.exp(-Math.min(var9, var11) * 1.7) * smooth(0.0, 0.3, var7));
      }

      var6 = glow(var6, 16728256, 0.9 * Math.exp(-Math.abs(var2 - var4) / 1.6));
      double[][] var19 = new double[][]{
         {8.0, 86.0, 14.0, 70.0},
         {14.0, 70.0, 20.0, 86.0},
         {10.5, 81.0, 17.5, 81.0},
         {25.0, 70.0, 25.0, 86.0},
         {34.0, 70.0, 25.0, 79.0},
         {28.0, 77.0, 35.0, 86.0},
         {40.0, 70.0, 40.0, 86.0},
         {49.0, 70.0, 49.0, 86.0},
         {40.0, 78.0, 49.0, 78.0},
         {54.0, 70.0, 54.0, 82.0},
         {54.0, 82.0, 57.0, 86.0},
         {57.0, 86.0, 61.0, 86.0},
         {61.0, 86.0, 64.0, 82.0},
         {64.0, 82.0, 64.0, 70.0}
      };
      double var8 = 99.0;

      for (double[] var13 : var19) {
         var8 = Math.min(var8, line(var0, var2 - 28.0, var13[0], var13[1], var13[2], var13[3]));
      }

      int var20 = grad(var0 / 72.0, 2154751, 8024319, 16728272);
      var6 = mix(var6, 656928, 0.75 * Math.exp(-var8 / 5.0));
      var6 = glow(var6, var20, 0.75 * Math.exp(-var8 / 2.4));
      return var8 < 0.95 ? mix(var20, 16777215, 0.72) : var6;
   }

   private static int sakura(double var0, double var2) {
      int var4 = grad(var2 / 105.0, 3939928, 7157401, 9718928, 13659534, 15632034);
      if (var2 > 92.0 - ridge(var0, 24.0, 17.0, 12)) {
         var4 = grad((var2 - 74.0) / 24.0, 6961796, 9325712);
      }

      for (int var5 = 0; var5 < 2; var5++) {
         double[][] var6 = var5 == 0
            ? new double[][]{{16.0, 104.0, 80.0, 9.0}, {35.0, 103.0, 84.0, 8.0}, {54.0, 104.0, 79.0, 9.0}}
            : new double[][]{{3.0, 116.0, 76.0, 14.0}, {70.0, 117.0, 72.0, 15.0}};
         double var7 = (var5 == 0 ? 101 : 111) + 3.0 * noise(var0 / 9.0, var5 + 5);
         if (var2 > var7) {
            var4 = var5 == 0 ? 8010872 : grad((var2 - 111.0) / 11.0, 6961776, 3940944);
            var4 = noise(var0 * 0.7, var2 * 1.3) > 0.62 ? mix(var4, 16757964, 0.6) : var4;
         }

         for (double[] var12 : var6) {
            double var13 = Math.sin((var2 - var12[1]) / 9.0) * 1.5;
            if (var2 < var12[1] && var2 > var12[2] && Math.abs(var0 - var12[0] - var13) < (var5 == 0 ? 1.1 : 2.2)) {
               var4 = var5 == 0 ? 4070984 : 2889268;
            }

            double var15 = 9.0;
            double var17 = 0.0;

            for (int var19 = 0; var19 < 9; var19++) {
               double var20 = var19 * 2.4;
               double var22 = var12[3] * 0.33 * Math.sqrt(var19);
               double var24 = var0 - var12[0] - Math.cos(var20) * var22 * 1.15;
               double var26 = var2 - var12[2] - Math.sin(var20) * var22 * 0.7;
               double var28 = Math.hypot(var24, var26) / (var12[3] * 0.48);
               if (var28 < var15) {
                  var15 = var28;
                  var17 = (-var26 - var24 * 0.4) / (var12[3] * 0.48);
               }
            }

            if (var15 < 0.86 + 0.3 * noise(var0 * 0.9, var2 * 0.9)) {
               double var31 = 0.5 + 0.35 * var17 + 0.5 * (noise(var0 * 0.8 + 40.0, var2 * 0.8) - 0.5) - (var2 - var12[2]) / var12[3] * 0.25;
               var4 = var5 == 0 ? grad(var31, 11820182, 15239860, 16761558) : grad(var31, 8139892, 13656222, 16755403);
            }
         }
      }

      return hash((int)var0 + 7, (int)var2 + 501) < 0.012 && var2 > 44.0 ? mix(var4, 16767204, 0.8) : var4;
   }

   private static int waves(double var0, double var2) {
      int var4 = grad(var2 / 62.0, 795720, 1329262, 2784404, 8176824);
      double var5 = Math.hypot(var0 - 20.0, var2 - 54.0);
      var4 = glow(var4, 16767136, 0.4 * Math.exp(-var5 / 10.0));
      var4 = var5 < 5.0 ? 16773324 : var4;
      int[] var7 = new int[]{4102824, 2786976, 1863316, 1332868, 934000, 666712};

      for (int var8 = 0; var8 < 6; var8++) {
         double var9 = 9.0 + var8 * 3.4;
         double var11 = var0 / var9 + var8 * 1.9;
         double var13 = 57.0 + var8 * 10.5 - (1.5 + var8 * 0.8) * (Math.sin(var11) + 0.45 * Math.sin(var11 * 2.1 + var8));
         double var15 = var2 - var13;
         if (var15 > 0.0) {
            var4 = mix(mix(var7[var8], 9232600, 0.35), var7[var8], var15 / 7.0);
            double var17 = 0.5 + var8 * 0.16 + noise(var0 / 2.2, var8) * (0.4 + var8 * 0.22);
            var4 = var15 < var17 ? mix(var4, 15268854, 0.85) : var4;
            double var19 = Math.abs(var15 - 4.0 - var8 * 0.5 - 1.5 * Math.sin(var11 * 1.3 + 1.0));
            var4 = var19 < 0.45 && noise(var0 / 5.0, var8 + 20) > 0.5 ? mix(var4, 11069668, 0.45) : var4;
         }
      }

      return var4;
   }

   private static int galaxy(double var0, double var2) {
      int var4 = grad(var2 / 122.0, 328975, 657956, 789034, 328976);
      var4 = glow(var4, 5909136, 0.6 * smooth(0.45, 0.8, cloud(var0 / 20.0 + 3.0, var2 / 20.0)));
      double var5 = -0.6;
      double var7 = (var0 - 36.0) * Math.cos(var5) - (var2 - 80.0) * Math.sin(var5);
      double var9 = ((var0 - 36.0) * Math.sin(var5) + (var2 - 80.0) * Math.cos(var5)) * 2.1;
      double var11 = Math.hypot(var7, var9);
      double var13 = 0.5 + 0.5 * Math.cos(2.0 * Math.atan2(var9, var7) - 5.2 * Math.log(var11 + 2.0));
      double var15 = cloud(var0 / 4.0 + 30.0, var2 / 4.0);
      double var17 = Math.exp(-var11 / 21.0) * (0.25 + 1.5 * var13 * var13 * (0.45 + var15));
      var4 = glow(var4, grad(var11 / 38.0, 16758928, 14708928, 6975728, 3178720), var17);
      var4 = glow(var4, 16771264, 1.3 * Math.exp(-var11 / 4.2));
      return stars(var4, var0, var2, 0.022 + 0.05 * var17, 0.85);
   }

   private static int lava(double var0, double var2) {
      double var4 = var0 + 5.0 * noise(var0 / 9.0, var2 / 9.0);
      double var6 = var2 + 5.0 * noise(var0 / 9.0 + 30.0, var2 / 9.0);
      double var8 = 15.0;
      double var10 = 99.0;
      double var12 = 99.0;
      int var14 = 0;

      for (int var15 = 0; var15 < 9; var15++) {
         int var16 = (int)Math.floor(var4 / var8) + var15 % 3 - 1;
         int var17 = (int)Math.floor(var6 / var8) + var15 / 3 - 1;
         double var18 = Math.hypot(var4 - (var16 + 0.15 + 0.7 * hash(var16, var17)) * var8, var6 - (var17 + 0.15 + 0.7 * hash(var16 + 50, var17)) * var8);
         if (var18 < var10) {
            var12 = var10;
            var10 = var18;
            var14 = var16 * 31 + var17;
         } else {
            var12 = Math.min(var12, var18);
         }
      }

      double var22 = var12 - var10;
      double var23 = 0.1 + 0.9 * smooth(38.0, 118.0, var2);
      int var19 = mix(1839640, 3810344, hash(var14, 77) * 0.6 + 0.5 * (cloud(var0 / 3.0, var2 / 3.0) - 0.3));
      var19 = var22 > 1.6 && var22 < 3.0 && var2 > 40.0 ? mix(var19, 6959144, 0.4) : var19;
      var19 = glow(var19, 16726536, var23 * 0.85 * Math.exp(-var22 / 3.0));
      double var20 = 0.5 + 1.8 * var23;
      return var22 < var20 ? mix(var19, grad(1.0 - var22 / var20, 14694920, 16747032, 16769136), 0.25 + var23 * 0.75) : var19;
   }

   private static int creeper(double var0, double var2) {
      String var4 = ".................##..##..##..##....##.....####....####....#..#..";
      int var5 = Math.floorMod((int)(var2 / 18.0), 2) * 9;
      int var6 = Math.floorDiv((int)var0 + var5, 18);
      int var7 = Math.floorMod((int)var0 + var5, 18) - 1;
      int var8 = (int)var2 % 18 - 1;
      double var9 = 0.2 + 0.8 * smooth(25.0, 125.0, var2);
      int var11 = grad(var2 / 122.0, 398862, 665110, 932382);
      if (var7 >= 0 && var8 >= 0 && var7 <= 15 && var8 <= 15) {
         boolean var12 = var4.charAt(var8 / 2 * 8 + var7 / 2) == '#';
         int var13 = (int)(var2 / 18.0);
         double var14 = hash(var6 * 40 + var7 / 2, var13 * 40 + var8 / 2);
         int var16 = grad(var14, 3050042, 5025866, 8179818);
         var16 = mix(var16, 2005626, hash(var6, var13 + 9) * 0.45);
         var16 = var12 ? 266762 : (var7 != 0 && var8 != 0 ? (var7 != 15 && var8 != 15 ? var16 : mix(var16, 266762, 0.35)) : mix(var16, 13696960, 0.25));
         return mix(var11, var16, var9 * 0.85);
      } else {
         return var11;
      }
   }

   private static int aurora(double var0, double var2) {
      int var4 = grad(var2 / 95.0, 264736, 529972, 928332, 1854056);
      var4 = stars(var4, var0, var2, var2 < 80.0 ? 0.018 : 0.0, 0.7);

      for (int var5 = 0; var5 < 3; var5++) {
         double var6 = 50 + var5 * 13 + 8.0 * Math.sin(var0 / 13.0 + var5 * 2.1) + 3.0 * Math.sin(var0 / 5.5 + var5);
         double var8 = var6 - var2;
         double var10 = 0.55 + 0.6 * noise(var0 / 2.4 + var5 * 9, var2 / 60.0);
         double var12 = var8 < 0.0 ? Math.exp(var8 / 1.6) : Math.exp(-var8 / (17 - var5 * 2));
         var4 = glow(var4, grad(var8 / 34.0, var5 == 2 ? 3203248 : 3207312, 2142368, 7354576), var12 * var10 * (0.5 - var5 * 0.06));
      }

      if (var2 > 97.0 - ridge(var0, 23.0, 19.0, 21)) {
         double var16 = noise(var0 / 3.0 + var2 / 5.0, var2 / 4.0);
         var4 = var16 > 0.52 ? 10275036 : 3957896;
         var4 = mix(var4, 2773104, smooth(82.0, 100.0, var2));
      }

      double var17 = 101.0 + 4.0 * Math.sin(var0 / 15.0 + 1.0);

      for (int var7 = 0; var7 < 14; var7++) {
         double var19 = var7 * 5.6 - 1.0 + 3.0 * hash(var7, 5);
         if (pine(var0, var2, var19, 102.0 + 4.0 * Math.sin(var19 / 15.0 + 1.0), 9.0 + 8.0 * hash(var7, 6))) {
            var4 = 663600;
         }
      }

      if (var2 > var17) {
         var4 = grad((var2 - var17) / 20.0, 11857124, 8172752, 5012648);
      }

      double var18 = 114.0 - 4.0 * Math.sin(var0 / 13.0);
      if (var2 > var18) {
         var4 = grad((var2 - var18) / 10.0, 15005432, 10274016);
      }

      boolean var9 = pine(var0, var2, 8.0, 119.0, 30.0) || pine(var0, var2, 65.0, 118.0, 25.0) || pine(var0, var2, 18.0, 121.0, 17.0);
      return var9 ? mix(398368, 1325130, noise(var0, var2)) : var4;
   }

   private static int silk(double var0, double var2) {
      int var4 = grad(var2 / 122.0, 2628716, 3811988, 4733104);
      int[] var5 = new int[]{5913800, 9060556, 12863672, 15621268, 16743016, 15760440};

      for (int var6 = 0; var6 < var5.length; var6++) {
         double var7 = 34 + var6 * 15 + (13 - var6) * Math.sin(var0 / 21.0 + var6 * 0.55 + 0.4) - var0 * 0.12;
         double var9 = var2 - var7;
         if (var9 > 0.0) {
            var4 = mix(mix(var5[var6], 16777215, 0.2), mix(var5[var6], 3151968, 0.18), Math.sqrt(var9 / 20.0));
         } else {
            var4 = mix(var4, 1707592, 0.38 * Math.exp(var9 / 4.0));
         }
      }

      return var4;
   }

   private static int minimal(double var0, double var2) {
      int var4 = grad(var2 / 122.0, 790036, 1185054, 658192);
      double var5 = Math.hypot(var0 - 36.0, var2 - 150.0);
      double var7 = var5 - 58.0;
      double var9 = Math.exp(-Math.pow((var0 - 36.0) / 24.0, 2.0));
      int var11 = grad(var0 / 72.0, 3170559, 6342911, 6356944);
      if (var7 < 0.0) {
         var4 = grad(-var7 / 30.0, 1054244, 460812);
         return glow(var4, var11, 0.35 * var9 * Math.exp(var7 / 5.0));
      } else {
         var4 = glow(var4, var11, var9 * (0.5 * Math.exp(-var7 / 9.0) + 0.12 * Math.exp(-var7 / 28.0)));
         return var7 < 1.1 ? mix(var4, 15794175, 0.25 + 0.75 * var9) : var4;
      }
   }

   private static int blocks(double var0, double var2) {
      byte var4 = 4;
      int var5 = (int)var0 / var4;
      int var6 = (int)(var2 + 2.0) / var4;
      int var7 = grad(var2 / 95.0, 2907304, 4621516, 7120100, 8830192);
      if (var0 >= 54.0 && var0 < 64.0 && var2 >= 6.0 && var2 < 16.0) {
         var7 = !(var0 < 56.0) && !(var0 >= 62.0) && !(var2 < 8.0) && !(var2 >= 14.0) ? 16775376 : 16769658;
      }

      var7 = (var6 != 11 || var5 <= 1 || var5 >= 8)
            && (var6 != 12 || var5 >= 6)
            && (var6 != 13 || var5 <= 11 || var5 >= 17)
            && (var6 != 12 || var5 <= 12 || var5 >= 16)
         ? var7
         : mix(var7, 16777215, 0.55);
      int var8 = 19 - (int)(6.0 * noise(var5 / 4.2 + 2.0, 31.0));
      if (var6 >= var8) {
         var7 = mix(var6 == var8 ? 6200444 : 5013640, 3958928, (var6 - var8) / 9.0);
      }

      int var9 = 24 - (int)Math.round(3.4 * Math.sin(var5 / 3.1 + 0.4));
      double var10 = hash((int)var0 / 2 + 60, (int)(var2 + 2.0) / 2);
      int[] var12 = new int[]{4, 13};

      for (int var16 : var12) {
         int var17 = 24 - (int)Math.round(3.4 * Math.sin(var16 / 3.1 + 0.4));
         int var18 = var17 - var6;
         if (var5 == var16 && var18 > 0 && var18 < 4) {
            var7 = mix(6046246, 8150070, var10);
         }

         int var19 = var18 != 3 && var18 != 4 ? (var18 != 5 && var18 != 6 ? -1 : 1) : 2;
         if (Math.abs(var5 - var16) <= var19) {
            var7 = grad(var10, 1989154, 3045932, 4626490);
            var7 = var18 == 3 ? mix(var7, 797720, 0.3) : var7;
         }
      }

      if (var6 >= var9) {
         boolean var24 = var6 == var9 && (var2 + 2.0) % var4 < 2 + (hash((int)var0 / 2, 88) > 0.5 ? 1 : 0);
         var7 = var24
            ? grad(var10, 5151284, 6731840, 8703060)
            : (var6 < var9 + 3 ? grad(var10, 6964776, 8806458, 10121288) : grad(var10, 5659234, 7106680, 8422540));
         int var25 = (int)(hash(var5 + 7, var6 + 70) * 12.0);
         var7 = var6 > var9 + 3 && var25 == 1 && var10 > 0.45 ? 5301472 : (var6 > var9 + 3 && var25 == 2 && var10 > 0.45 ? 16042048 : var7);
         var7 = mix(var7, 1052704, smooth(100.0, 124.0, var2) * 0.35);
      }

      return var7;
   }

   private static int planet(double var0, double var2) {
      int var4 = grad(var2 / 122.0, 263694, 528934, 793654, 396316);
      var4 = glow(var4, 940664, 0.7 * smooth(0.42, 0.8, cloud(var0 / 22.0 + 11.0, var2 / 22.0 + 5.0)));
      var4 = stars(var4, var0, var2, 0.016, 0.8);
      double var5 = var0 - 38.0;
      double var7 = var2 - 84.0;
      double var9 = -0.42;
      double var11 = var5 * Math.cos(var9) - var7 * Math.sin(var9);
      double var13 = var5 * Math.sin(var9) + var7 * Math.cos(var9);
      double var15 = Math.hypot(var5, var7) / 19.0;
      var4 = glow(var4, 3186880, 0.3 * Math.exp(-(var15 - 1.0) * 5.0));
      if (var15 < 1.0) {
         double var17 = var13 / 19.0 + 0.05 * Math.sin(var11 / 4.0) + 0.12 * noise(var11 / 6.0 + 5.0, var13 / 2.0);
         var4 = grad(0.5 + 0.5 * Math.sin(var17 * 11.0), 14715472, 16039034, 13131852);
         double var19 = (-var5 * 0.62 - var7 * 0.6) / 19.0 + 0.5 * Math.sqrt(1.0 - var15 * var15);
         var4 = mix(1313832, var4, smooth(-0.45, 0.65, var19));
         var4 = var19 > 0.0 ? glow(var4, 16767136, 0.3 * smooth(0.8, 1.0, var15)) : var4;
      }

      double var27 = Math.hypot(var11, var13 * 3.8) / 19.0;
      if (var27 > 1.3 && var27 < 1.95 && (var13 > 0.0 || var15 > 1.0)) {
         boolean var28 = var27 > 1.62 && var27 < 1.69;
         double var20 = var15 < 1.25 && var11 > 8.0 && var13 < 0.0 ? 0.35 : 1.0;
         var4 = var28 ? var4 : mix(var4, grad((var27 - 1.3) / 0.65, 10255496, 16769720, 13147280, 7109792), 0.88 * var20);
      }

      double var29 = Math.hypot(var0 - 12.0, var2 - 52.0);
      return var29 < 3.6 ? grad((var0 - 9.0 + var2 - 49.0) / 8.0, 14216436, 8166580, 2372684) : var4;
   }

   private static String[] picture(String var0) {
      return switch (var0) {
         case "messages" -> new String[]{
            ".########.", "##########", "##########", "#--#--#--#", "#--#--#--#", "##########", "##########", ".########.", ".###......", ".#........"
         };
         case "calls" -> new String[]{
            ".##.......", "####......", "####......", "###.......", "###.......", ".###......", "..###..##.", "...#######", "....######", "......###."
         };
         case "video" -> new String[]{
            ".#######....", "#########..#", "#########.##", "############", "############", "#########.##", "#########..#", ".#######...."
         };
         case "camera" -> new String[]{
            "...####.....", ".##########.", "#####--###-#", "####-BB-####", "####-BB-####", "#####--#####", "############", ".##########."
         };
         case "gallery" -> new String[]{
            ".##########.",
            "#SSSSSSSSSS#",
            "#SSSSSSYYSS#",
            "#SSSSSSYYSS#",
            "#SSPSSSSSSS#",
            "#SPPPSSSGSS#",
            "#PPPPPSGGGS#",
            "#PPPPPGGGGG#",
            "#PPPPGGGGGG#",
            ".##########."
         };
         case "settings" -> new String[]{
            ".....##.....",
            ".##.####.##.",
            ".##########.",
            "..########..",
            ".####..####.",
            "####....####",
            "####....####",
            ".####..####.",
            "..########..",
            ".##########.",
            ".##.####.##.",
            ".....##....."
         };
         default -> new String[]{
            "...####...", "..######..", "..######..", "..######..", "...####...", "..........", ".########.", "##########", "##########", "##########"
         };
      };
   }

   static void icon(Canvas var0, String var1, int var2, int var3) {
      int[] var4 = switch (var1) {
         case "messages" -> new int[]{55610, 39465};
         case "calls" -> new int[]{4882687, 3431092};
         case "video" -> new int[]{14430776, 10100772};
         case "camera" -> new int[]{8160408, 3554384};
         case "gallery" -> new int[]{11685080, 8271513};
         case "settings" -> new int[]{10527924, 6843512};
         default -> new int[]{14188339, 11561000};
      };

      for (int var5 = 0; var5 < 16; var5++) {
         for (int var13 = 0; var13 < 16; var13++) {
            int var7 = Math.min(var13, 15 - var13) + Math.min(var5, 15 - var5);
            if (var7 > 1) {
               var0.blend(var2 + var13, var3 + var5, Canvas.mix(var4[0], var4[1], var5 * 17), var7 != 2 || var13 % 15 != 0 && var5 % 15 != 0 ? 255 : 170);
            }
         }
      }

      String[] var12 = picture(var1);
      int var14 = var2 + (16 - var12[0].length()) / 2;
      int var15 = var3 + (16 - var12.length) / 2;

      for (int var8 = 0; var8 < 2; var8++) {
         for (int var9 = 0; var9 < var12.length; var9++) {
            for (int var10 = 0; var10 < var12[var9].length(); var10++) {
               char var11 = var12[var9].charAt(var10);
               if (var8 == 0 && var11 != '.') {
                  var0.blend(var14 + var10, var15 + var9 + 1, var4[1] >> 1 & 8355711, 90);
               } else if (var11 != '.') {
                  var0.set(var14 + var10, var15 + var9, switch (var11) {
                     case '-' -> var4[1];
                     case 'B' -> var9 < 4 ? 8182015 : 2915552;
                     case 'G' -> 6082652;
                     case 'P' -> 1875024;
                     case 'S' -> 7129343;
                     case 'Y' -> 16767036;
                     default -> 16777215;
                  });
               }
            }
         }
      }
   }

   private static String sign(String var0) {
      return switch (var0) {
         case "hangup" -> "....................#####...#######.############...######...###.#.....#..........";
         case "accept", "call" -> ".##......###......###......##.......###.......###..##...#######...#####......##..";
         case "mic", "micoff" -> "...###......###......###....#.###.#..#.###.#..#.....#...#####......#......#####..";
         case "camera", "camoff" -> ".........######...######..#######.#################.########..#######............";
         case "flip" -> "..####..#.#....#.##......###.....###.........###.....###......##.#....#.#..####..";
         case "send" -> "##.......####......#####....#######....######.#######..#####...####.....##.......";
         case "photo" -> ".........##########.......##.##....##.##..#.##....#####.#.##############.........";
         case "trash" -> "...###...#########..........#######..#.#.#.#..#.#.#.#..#.#.#.#..#.#.#.#..#######.";
         case "back" -> ".....##......##......##......##......##........##........##........##........##..";
         case "wall" -> "#######..########.#######.#........#....#####....#.......###......###......###...";
         case "bell", "belloff" -> "....#......#####...#######..#######..#######..#######.#########............###...";
         case "plus" -> "...###......###......###...###########################...###......###......###...";
         default -> "";
      };
   }

   static void glyph(Canvas var0, String var1, int var2, int var3, int var4) {
      String var5 = sign(var1);
      boolean var6 = var1.endsWith("off");

      for (int var7 = 0; var7 < var5.length(); var7++) {
         int var8 = var7 % 9;
         int var9 = var7 / 9;
         if (var6 && var8 == var9 || var5.charAt(var7) == '#' && (!var6 || var8 != var9 + 1)) {
            var0.set(var2 + var8, var3 + var9, var4);
         }
      }
   }

   private interface Paint {
      int at(double var1, double var3);
   }
}
