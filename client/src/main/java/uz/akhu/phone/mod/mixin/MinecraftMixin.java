package uz.akhu.phone.mod.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker.Timer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uz.akhu.phone.mod.AkhuPhoneMod;

@Mixin({Minecraft.class})
abstract class MinecraftMixin {
   @Shadow
   @Final
   private Timer deltaTracker;

   @Inject(
      method = {"renderFrame"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;)V"
      )}
   )
   private void akhuphone$before(boolean running, CallbackInfo info) {
      if (running) {
         AkhuPhoneMod.beforeFrame(this.deltaTracker);
      }
   }
}
