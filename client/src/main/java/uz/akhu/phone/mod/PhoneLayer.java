package uz.akhu.phone.mod;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

/** The phone in the hand of a player, as others see it. */
public final class PhoneLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("akhuphone", "textures/entity/phone.png");
   private final ModelPart phone = new ModelPart(
      List.of(new ModelPart.Cube(0, 0, -3.0F, 10.0F, -5.0F, 4.0F, 1.0F, 7.0F, 0.0F, 0.0F, 0.0F, false, 32.0F, 16.0F, EnumSet.allOf(Direction.class))), Map.of()
   );

   public PhoneLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
      super(parent);
   }

   @Override
   public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
      int how = AkhuPhoneMod.holds(state.id);
      // In the own selfie the phone is the camera, so it is not in the picture.
      if ((how == 1 || how == 2) && !state.isInvisible) {
         pose.pushPose();
         this.getParentModel().translateToHand(state, HumanoidArm.RIGHT, pose);
         out.submitModelPart(this.phone, pose, RenderTypes.entitySolid(TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
         pose.popPose();
      }
   }

   /** Raises the right arm of somebody with a phone. */
   public static void raise(PlayerModel model, AvatarRenderState state) {
      int how = AkhuPhoneMod.holds(state.id);
      if (how == 1) {
         model.rightArm.xRot = -1.15F;
         model.rightArm.yRot = -0.12F;
         model.rightArm.zRot = 0.0F;
      } else if (how >= 2) {
         model.rightArm.xRot = -1.6F + model.head.xRot * 0.6F;
         model.rightArm.yRot = 0.55F;
         model.rightArm.zRot = 0.0F;
      }
   }
}
