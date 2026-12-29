package uz.akhu.phone.mod.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import uz.akhu.phone.mod.Selfie;

@Mixin({Camera.class})
abstract class CameraMixin {
   @ModifyVariable(
      method = {"getMaxZoom"},
      at = {@At("HEAD")},
      argsOnly = true
   )
   private float akhuphone$near(float far) {
      return Selfie.now() ? Math.min(far, 2.4F) : far;
   }

   @Inject(
      method = {"getMaxZoom"},
      at = {@At("RETURN")}
   )
   private void akhuphone$wall(float far, CallbackInfoReturnable<Float> info) {
      if (Selfie.now()) {
         Selfie.near(info.getReturnValueF());
      }
   }

   @Inject(
      method = {"calculateFov"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void akhuphone$angle(float time, CallbackInfoReturnable<Float> info) {
      if (Selfie.extra()) {
         info.setReturnValue(Selfie.angle());
      }
   }
}
