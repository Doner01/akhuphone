package uz.akhu.phone.mod;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Small helpers around the OpenGL of 1.12.2. Only for the thread of the game. */
final class Gl {
   private Gl() {
   }

   static int texture(int w, int h, int levels, int smaller) {
      int texture = GlStateManager.generateTexture();
      GlStateManager.bindTexture(texture);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, smaller);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
      for (int l = 0; l < levels; l++) {
         GL11.glTexImage2D(GL11.GL_TEXTURE_2D, l, GL11.GL_RGBA8, w >> l, h >> l, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer)null);
      }

      return texture;
   }

   /** Other code may have left its own way to read pictures from memory. */
   static void plainUnpack() {
      GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
      GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
   }

   /** From here on 0, 0 is the upper left corner of the window and one step is one pixel. */
   static void flat(Minecraft game) {
      GlStateManager.viewport(0, 0, game.displayWidth, game.displayHeight);
      GlStateManager.matrixMode(GL11.GL_PROJECTION);
      GlStateManager.pushMatrix();
      GlStateManager.loadIdentity();
      GlStateManager.ortho(0.0, game.displayWidth, game.displayHeight, 0.0, -1000.0, 1000.0);
      GlStateManager.matrixMode(GL11.GL_MODELVIEW);
      GlStateManager.pushMatrix();
      GlStateManager.loadIdentity();
      GlStateManager.disableDepth();
      GlStateManager.disableLighting();
      GlStateManager.disableAlpha();
      GlStateManager.disableFog();
      GlStateManager.disableCull();
      GlStateManager.enableTexture2D();
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
   }

   static void done() {
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
      GlStateManager.disableBlend();
      GlStateManager.enableCull();
      GlStateManager.enableAlpha();
      GlStateManager.enableDepth();
      GlStateManager.matrixMode(GL11.GL_PROJECTION);
      GlStateManager.popMatrix();
      GlStateManager.matrixMode(GL11.GL_MODELVIEW);
      GlStateManager.popMatrix();
   }
}
