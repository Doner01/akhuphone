package uz.akhu.phone.mod;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import java.util.List;

/** A player whose right arm goes up with a phone in the hand. */
final class PhoneModel extends ModelPlayer {
   private static final ResourceLocation TEXTURE = new ResourceLocation("akhuphone", "textures/entity/phone.png");

   private PhoneModel(boolean slim) {
      super(0.0F, slim);
   }

   /** Only the plain model of the game is replaced. With a model of another mod the phone is missing in the hand, and nothing breaks. */
   static void into(RenderPlayer render, boolean slim) {
      if (render.getMainModel().getClass() != ModelPlayer.class) {
         return;
      }

      ObfuscationReflectionHelper.<RenderLivingBase, ModelBase>setPrivateValue(RenderLivingBase.class, render, new PhoneModel(slim), "field_77045_g");
      List<LayerRenderer<?>> layers = ObfuscationReflectionHelper.getPrivateValue(RenderLivingBase.class, render, "field_177097_h");
      for (int i = 0; i < layers.size(); i++) {
         if (layers.get(i).getClass() == LayerHeldItem.class) {
            layers.set(i, new Held(render));
         }
      }

      render.addLayer(new InHand(render));
   }

   @Override
   public void setRotationAngles(float swing, float much, float age, float yaw, float pitch, float scale, Entity who) {
      super.setRotationAngles(swing, much, age, yaw, pitch, scale, who);
      int how = who instanceof EntityPlayer ? AkhuPhoneMod.holds(who) : 0;
      if (how == 1) {
         this.bipedRightArm.rotateAngleX = -1.15F;
         this.bipedRightArm.rotateAngleY = -0.12F;
         this.bipedRightArm.rotateAngleZ = 0.0F;
      } else if (how >= 2) {
         this.bipedRightArm.rotateAngleX = -1.6F + this.bipedHead.rotateAngleX * 0.6F;
         this.bipedRightArm.rotateAngleY = 0.55F;
         this.bipedRightArm.rotateAngleZ = 0.0F;
      }

      if (how > 0) {
         copyModelAngles(this.bipedRightArm, this.bipedRightArmwear);
      }
   }

   /** The hand holds the phone, so not a sword at the same time. */
   private static final class Held extends LayerHeldItem {
      Held(RenderPlayer render) {
         super(render);
      }

      @Override
      public void doRenderLayer(EntityLivingBase who, float swing, float much, float time, float age, float yaw, float pitch, float scale) {
         if (AkhuPhoneMod.holds(who) == 0) {
            super.doRenderLayer(who, swing, much, time, age, yaw, pitch, scale);
         }
      }
   }

   private static final class InHand implements LayerRenderer<net.minecraft.client.entity.AbstractClientPlayer> {
      private final RenderPlayer render;
      private final ModelRenderer phone;

      InHand(RenderPlayer render) {
         this.render = render;
         ModelBase box = new ModelBase() {
         };
         box.textureWidth = 32;
         box.textureHeight = 16;
         this.phone = new ModelRenderer(box, 0, 0);
         this.phone.addBox(-3.0F, 10.0F, -5.0F, 4, 1, 7);
      }

      @Override
      public void doRenderLayer(net.minecraft.client.entity.AbstractClientPlayer who, float swing, float much, float time, float age, float yaw, float pitch, float scale) {
         int how = AkhuPhoneMod.holds(who);
         // In the own selfie the phone is the camera, so it is not in the picture.
         if ((how == 1 || how == 2) && !who.isInvisible()) {
            GlStateManager.pushMatrix();
            if (who.isSneaking()) {
               GlStateManager.translate(0.0F, 0.2F, 0.0F);
            }

            this.render.bindTexture(TEXTURE);
            this.render.getMainModel().postRenderArm(0.0625F, EnumHandSide.RIGHT);
            this.phone.render(0.0625F);
            GlStateManager.popMatrix();
         }
      }

      @Override
      public boolean shouldCombineTextures() {
         return false;
      }
   }
}
