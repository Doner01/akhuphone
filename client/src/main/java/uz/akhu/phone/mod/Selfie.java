package uz.akhu.phone.mod;

import net.minecraft.client.DeltaTracker;

public interface Selfie {
   float FAR = 2.4F;
   float ANGLE = 60.0F;

   void akhuphone$selfie(DeltaTracker var1);

   static boolean extra() {
      return Shots.extra;
   }

   static float angle() {
      return Shots.angle();
   }

   static boolean now() {
      return Shots.selfie;
   }
}
