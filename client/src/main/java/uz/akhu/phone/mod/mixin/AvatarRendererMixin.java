package uz.akhu.phone.mod.mixin;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uz.akhu.phone.mod.PhoneLayer;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin extends LivingEntityRenderer<LivingEntity, AvatarRenderState, PlayerModel> {
   private AvatarRendererMixin(EntityRendererProvider.Context context, PlayerModel model, float shadow) {
      super(context, model, shadow);
   }

   @SuppressWarnings("unchecked")
   @Inject(method = "<init>", at = @At("TAIL"))
   private void akhuphone$phone(EntityRendererProvider.Context context, boolean slim, CallbackInfo info) {
      this.addLayer(new PhoneLayer((RenderLayerParent<AvatarRenderState, PlayerModel>)(Object)this));
   }
}
