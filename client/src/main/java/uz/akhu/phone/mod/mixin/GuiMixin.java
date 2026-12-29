package uz.akhu.phone.mod.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uz.akhu.phone.mod.AkhuPhoneMod;

@Mixin({Gui.class})
abstract class GuiMixin {
   @Inject(
      method = {"extractRenderState"},
      at = {@At("TAIL")}
   )
   private void akhuphone$sign(DeltaTracker time, boolean hud, boolean screens, CallbackInfo info, @Local GuiGraphicsExtractor graphics) {
      AkhuPhoneMod.drawSign(graphics);
   }
}
