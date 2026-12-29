package uz.akhu.phone.mod.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import uz.akhu.phone.mod.GuiState;

@Mixin({GuiGraphicsExtractor.class})
abstract class GuiGraphicsMixin implements GuiState {
   @Shadow
   @Final
   private GuiRenderState guiRenderState;

   @Override
   public GuiRenderState akhuphone$state() {
      return this.guiRenderState;
   }
}
