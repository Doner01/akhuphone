package uz.akhu.phone;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import org.bukkit.entity.Player;

final class Skins {
   private static final int[] PLAIN = plainSkin();
   private final Map<String, int[]> byUrl = new ConcurrentHashMap<>();
   private final Map<UUID, int[]> last = new ConcurrentHashMap<>();
   private final Map<String, Long> tried = new ConcurrentHashMap<>();
   private final ExecutorService thread = Executors.newSingleThreadExecutor(var0 -> {
      Thread var1 = new Thread(var0, "AkhuPhone skins");
      var1.setDaemon(true);
      return var1;
   });

   void stop() {
      this.thread.shutdownNow();
   }

   int[] of(Player var1) {
      URL var2 = var1.getPlayerProfile().getTextures().getSkin();
      if (var2 != null && var2.getHost().equals("textures.minecraft.net")) {
         String var3 = var2.toString().replaceFirst("^http:", "https:");
         int[] var4 = this.byUrl.get(var3);
         if (var4 == null) {
            long var5 = System.currentTimeMillis();
            if (var5 - this.tried.getOrDefault(var3, 0L) > 60000L) {
               this.tried.put(var3, var5);
               this.thread.execute(() -> {
                  int[] var2x = load(var3);
                  if (var2x != null) {
                     this.byUrl.put(var3, var2x);
                  }
               });
            }

            return PLAIN;
         } else {
            this.last.put(var1.getUniqueId(), var4);
            return var4;
         }
      } else {
         return PLAIN;
      }
   }

   int[] of(UUID var1) {
      return this.last.getOrDefault(var1, PLAIN);
   }

   private static int[] load(String var0) {
      try {
         URLConnection var1 = URI.create(var0).toURL().openConnection();
         var1.setConnectTimeout(5000);
         var1.setReadTimeout(5000);

         int[] var4;
         try (InputStream var2 = var1.getInputStream()) {
            BufferedImage var3 = ImageIO.read(var2);
            if (var3 != null && var3.getWidth() == 64 && var3.getHeight() >= 32) {
               var4 = new int[4096];
               var3.getRGB(0, 0, 64, Math.min(64, var3.getHeight()), var4, 0, 64);
               if (var3.getHeight() < 64) {
                  for (int var5 = 0; var5 < 16; var5++) {
                     System.arraycopy(var4, (16 + var5) * 64, var4, (48 + var5) * 64 + 16, 16);
                     System.arraycopy(var4, (16 + var5) * 64 + 40, var4, (48 + var5) * 64 + 32, 16);
                  }
               }

               return var4;
            }

            var4 = PLAIN;
         }

         return var4;
      } catch (IOException var8) {
         return null;
      }
   }

   private static int[] plainSkin() {
      int[] var0 = new int[4096];
      fill(var0, 0, 0, 32, 16, -3762572);
      fill(var0, 8, 0, 8, 8, -11915232);
      fill(var0, 0, 8, 32, 2, -11915232);
      fill(var0, 24, 8, 8, 6, -11915232);
      fill(var0, 9, 12, 2, 1, -1);
      fill(var0, 13, 12, 2, 1, -1);
      fill(var0, 10, 12, 1, 1, -11519840);
      fill(var0, 13, 12, 1, 1, -11519840);
      fill(var0, 10, 14, 4, 1, -7711164);
      fill(var0, 16, 16, 24, 16, -15163224);

      for (int[] var4 : new int[][]{{40, 16}, {32, 48}}) {
         fill(var0, var4[0], var4[1], 16, 16, -3762572);
         fill(var0, var4[0], var4[1], 16, 8, -15163224);
      }

      for (int[] var8 : new int[][]{{0, 16}, {16, 48}}) {
         fill(var0, var8[0], var8[1], 16, 16, -12830068);
         fill(var0, var8[0], var8[1] + 13, 16, 3, -10461088);
      }

      return var0;
   }

   private static void fill(int[] var0, int var1, int var2, int var3, int var4, int var5) {
      for (int var6 = var2; var6 < var2 + var4; var6++) {
         Arrays.fill(var0, var6 * 64 + var1, var6 * 64 + var1 + var3, var5);
      }
   }

   static void face(Canvas var0, int[] var1, int var2, int var3, int var4) {
      for (int var5 = 0; var5 < 8 * var4; var5++) {
         for (int var6 = 0; var6 < 8 * var4; var6++) {
            int var7 = var1[(8 + var5 / var4) * 64 + 40 + var6 / var4];
            var0.set(var2 + var6, var3 + var5, (var7 >>> 24 > 128 ? var7 : var1[(8 + var5 / var4) * 64 + 8 + var6 / var4]) & 16777215);
         }
      }
   }
}
