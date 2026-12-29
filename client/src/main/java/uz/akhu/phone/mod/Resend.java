package uz.akhu.phone.mod;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class Resend {
   static void after(App var0, String var1) {
      for (long var5 : new long[]{250L, 1500L}) {
         CompletableFuture.delayedExecutor(var5, TimeUnit.MILLISECONDS, var1x -> var0.run(var1x)).execute(() -> var0.open(var1));
      }
   }
}
