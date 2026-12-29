package uz.akhu.phone.mod.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.gizmos.Gizmos.TemporaryCollection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import uz.akhu.phone.mod.AkhuPhoneMod;
import uz.akhu.phone.mod.Selfie;

@Mixin({GameRenderer.class})
abstract class GameRendererMixin implements Selfie {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private RenderTarget mainRenderTarget;
   @Shadow
   @Final
   private GameRenderState gameRenderState;
   @Shadow
   @Final
   private GlobalSettingsUniform globalSettingsUniform;
   @Shadow
   private boolean renderBlockOutline;

   @Shadow
   public abstract void update(DeltaTracker var1);

   @Shadow
   protected abstract void extractCamera(DeltaTracker var1, float var2);

   @Shadow
   public abstract void renderLevel();

   @Inject(
      method = {"renderLevel"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"
      )}
   )
   private void akhuphone$view(CallbackInfo info) {
      AkhuPhoneMod.world(this.mainRenderTarget);
   }

   @Override
   public void akhuphone$selfie(DeltaTracker time) {
      Options options = this.minecraft.options;
      OptionsRenderState state = this.gameRenderState.optionsRenderState;
      CameraType before = options.getCameraType();
      boolean outline = this.renderBlockOutline;
      boolean bob = state.bobView;
      float part = time.getGameTimeDeltaPartialTick(false);

      CameraType view = Selfie.now() ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON;

      try {
         TemporaryCollection lines = this.minecraft.levelRenderer.collectPerFrameRenderThreadGizmos();

         try {
            options.setCameraType(view);
            this.renderBlockOutline = false;
            state.bobView = false;
            state.cameraType = view;
            this.update(time);
            this.extractCamera(time, part);
            this.minecraft.levelExtractor.extract(time, this.minecraft.gameRenderer.mainCamera(), part);
            LevelRenderState level = this.gameRenderState.levelRenderState;
            this.globalSettingsUniform
               .update(
                  this.mainRenderTarget.width,
                  this.mainRenderTarget.height,
                  state.glintStrength,
                  level.gameTime,
                  part,
                  state.menuBackgroundBlurriness,
                  level.cameraRenderState.pos,
                  state.textureFiltering == TextureFilteringMethod.RGSS
               );
            this.renderLevel();
         } catch (Throwable var16) {
            if (lines != null) {
               try {
                  lines.close();
               } catch (Throwable var15) {
                  var16.addSuppressed(var15);
               }
            }

            throw var16;
         }

         if (lines != null) {
            lines.close();
         }
      } finally {
         options.setCameraType(before);
         this.renderBlockOutline = outline;
         state.bobView = bob;
         state.cameraType = before;
      }
   }
}
