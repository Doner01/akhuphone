package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GLContext;
import uz.akhu.phone.mod.ui.Host;

/** The cameras of the phone. Works like the one for new versions, with the OpenGL of 1.12.2. */
final class Shots {
   static final int W = 1080;
   static final int H = 1920;
   static final int SMALL_W = 540;
   static final int SMALL_H = 960;
   private static final float FAR = 2.4F;
   /** True while the game draws one more picture just for the phone. */
   static boolean extra;
   /** True while that picture looks at the player. */
   static boolean selfie;
   private static float angle = 60.0F;
   private final Minecraft game;
   private final Film film;
   private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone camera");
      t.setDaemon(true);
      t.setPriority(4);
      return t;
   });
   private volatile Host.Cam cam = Host.Cam.OFF;
   private Consumer<BufferedImage> photo;
   private static final int BUFFERS = 5;
   private final Slot[] slots = new Slot[BUFFERS];
   private volatile double zoom = 1.0;
   private volatile boolean wide;
   private long step = 16_666_667L;
   private volatile boolean broken;
   private long next;
   /** What the camera sees now. It never leaves the graphics card, so the phone shows it in the same frame. */
   private int seen;
   private int seenW;
   private int seenH;
   private boolean sees;
   private long frameAt;
   private double frame = 16_666_667.0;
   private double gap;
   private int frames;

   /** A picture on its way from the graphics card. */
   private static final class Slot {
      int buffer;
      long size;
      int w;
      int h;
      int frame;
      Host.Cam by;
      /** 0 free, 1 the graphics card copies, 2 another thread reads it. */
      int state;
   }

   Shots(Minecraft game, Film film) {
      this.game = game;
      this.film = film;
      for (int i = 0; i < BUFFERS; i++) {
         this.slots[i] = new Slot();
      }
   }

   void cam(Host.Cam to) {
      this.sees &= this.cam == to;
      this.cam = to;
   }

   record Seen(int texture, double shape, double zoom) {
   }

   Seen seen() {
      return !this.sees || !this.film.plain() ? null : new Seen(this.seen, (double)this.seenW / this.seenH, Math.max(1.0, this.zoom));
   }

   static double gap(double gap, double frame, double step) {
      if (frame > 20_000_000.0) {
         return Math.min(Math.max(gap, step) * 1.1, Math.clamp(frame * 3.0, 50_000_000.0, 125_000_000.0));
      }

      return frame < 17_500_000.0 ? Math.max(step, gap * 0.98) : Math.max(step, gap);
   }

   static float angle() {
      return angle;
   }

   static float tight(double near) {
      return (float)Math.min(125.0, Math.toDegrees(2.0 * Math.atan(0.62 / Math.max(0.1, near - 0.25))));
   }

   static double wide(double angle, double zoom) {
      return Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(angle) / 2.0) / zoom));
   }

   private boolean needsExtra() {
      return this.cam == Host.Cam.SELFIE || this.cam == Host.Cam.GAME && this.zoom < 0.99;
   }

   void wide(boolean yes) {
      this.wide = yes;
   }

   void settings(double zoom, boolean smooth) {
      this.zoom = zoom;
      this.step = smooth ? 16_666_667L : 33_333_333L;
   }

   boolean photo(Consumer<BufferedImage> to) {
      if (!this.broken && this.photo == null && this.filming()) {
         this.photo = to;
         return true;
      } else {
         return false;
      }
   }

   boolean filming() {
      return this.cam == Host.Cam.GAME || this.cam == Host.Cam.SELFIE;
   }

   private boolean due() {
      if (this.broken) {
         return false;
      } else if (!this.filming()) {
         this.photo = null;
         this.sees = false;
         this.free();
         return false;
      } else {
         return this.slot() != null && (this.photo != null || System.nanoTime() >= this.next);
      }
   }

   private Slot slot() {
      for (Slot slot : this.slots) {
         if (slot.state == 0) {
            return slot;
         }
      }

      return null;
   }

   /** How far the selfie camera can go before it meets a wall. */
   private double near(EntityPlayer me, float time) {
      Vec3d eye = me.getPositionEyes(time);
      Vec3d look = me.getLook(time);
      RayTraceResult wall = this.game.world.rayTraceBlocks(eye, eye.add(look.x * FAR, look.y * FAR, look.z * FAR));
      return wall == null ? FAR : wall.hitVec.distanceTo(eye);
   }

   /** Before the game draws its own frame. */
   void before(float time) {
      this.frames++;
      for (Slot slot : this.slots) {
         // After two frames the picture is there, and the game does not have to wait for it.
         if (slot.state == 1 && this.frames - slot.frame >= 2) {
            this.ready(slot);
         }
      }

      long now = System.nanoTime();
      this.frame += (Math.min(now - this.frameAt, 200_000_000L) - this.frame) * 0.1;
      this.frameAt = now;
      this.gap = this.needsExtra() ? gap(this.gap, this.frame, this.step) : 0.0;
      if (!this.needsExtra() || !this.due() || this.game.world == null || this.game.player == null || this.game.skipRenderWorld) {
         return;
      }

      long start = System.nanoTime();
      int view = this.game.gameSettings.thirdPersonView;
      extra = true;
      selfie = this.cam == Host.Cam.SELFIE;
      angle = (float)wide(selfie ? 60.0F : this.game.gameSettings.fovSetting, Math.min(1.0, this.zoom));

      try {
         if (selfie) {
            angle = Math.max(angle, tight(this.near(this.game.player, time)));
            this.game.gameSettings.thirdPersonView = 2;
            // The game goes from this number to 4 during a tick. This way it is at the right place now.
            time = Math.min(time, 0.99F);
            distance(this.game.entityRenderer, (FAR - 4.0F * time) / (1.0F - time));
         }

         this.game.entityRenderer.renderWorld(time, System.nanoTime());
      } catch (RuntimeException e) {
         this.broken = true;
         AkhuPhoneMod.LOG.warn("The selfie camera does not work here", e);
      } finally {
         if (selfie) {
            this.game.gameSettings.thirdPersonView = view;
            distance(this.game.entityRenderer, 4.0F);
         }

         extra = selfie = false;
      }

      this.next = Math.max(this.next, start + (System.nanoTime() - start) * 2L);
   }

   private static void distance(EntityRenderer of, float far) {
      ObfuscationReflectionHelper.setPrivateValue(EntityRenderer.class, of, far, "field_78491_C");
   }

   /** The world is drawn, and the hand and the signs are not. */
   void frame() {
      if (this.needsExtra() != extra || !this.filming() || this.broken) {
         if (!extra) {
            this.due();
         }

         return;
      }

      try {
         this.show();
         if (this.due()) {
            // keep the average rate even when game frames do not line up with camera frames
            long start = System.nanoTime();
            this.next = Math.max(this.next + (this.film.live() ? Math.max(this.step, 33_333_333L) : Math.max(this.step, (long)this.gap)), start);
            if (this.photo != null || this.film.reads()) {
               this.copy();
            }
         }
      } catch (RuntimeException e) {
         this.broken = true;
         AkhuPhoneMod.LOG.warn("The phone camera does not work here", e);
      }
   }

   void quit() {
      this.broken = true;
      this.thread.shutdown();

      try {
         this.thread.awaitTermination(1L, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }

   private void show() {
      int w = this.game.displayWidth;
      int h = this.game.displayHeight;
      if (this.seen == 0 || this.seenW != w || this.seenH != h) {
         this.forget();
         this.seen = Gl.texture(w, h, 1, GL11.GL_LINEAR);
         this.seenW = w;
         this.seenH = h;
      }

      GlStateManager.bindTexture(this.seen);
      GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
      this.sees = true;
   }

   private void forget() {
      if (this.seen != 0) {
         GlStateManager.deleteTexture(this.seen);
         this.seen = 0;
      }
   }

   private void copy() {
      if (!GLContext.getCapabilities().OpenGL21) {
         throw new IllegalStateException("This graphics card is too old");
      }

      int width = this.game.displayWidth;
      int height = this.game.displayHeight;
      double near = Math.max(1.0, this.zoom);
      int across = this.wide ? H : W;
      int down = this.wide ? W : H;
      Slot slot = this.slot();
      slot.w = Math.max(1, (int)(Math.min(width, height * across / down) / near));
      slot.h = Math.max(1, (int)(Math.min(height, width * down / across) / near));
      slot.by = this.cam;
      slot.frame = this.frames;
      if (slot.buffer == 0) {
         slot.buffer = GL15.glGenBuffers();
      }

      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, slot.buffer);

      try {
         long size = slot.w * slot.h * 4L;
         if (slot.size != size) {
            GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, size, GL15.GL_STREAM_READ);
            slot.size = size;
         }

         GL11.glReadPixels((width - slot.w) / 2, (height - slot.h) / 2, slot.w, slot.h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
         slot.state = 1;
      } finally {
         GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
      }
   }

   private void ready(Slot slot) {
      slot.state = 0;
      if (this.broken || this.cam != slot.by) {
         return;
      }

      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, slot.buffer);
      ByteBuffer data = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY, slot.size, null);
      GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
      if (data == null) {
         this.broken = true;
         AkhuPhoneMod.LOG.warn("The phone camera cannot be read");
         return;
      }

      slot.state = 2;
      int w = slot.w;
      int h = slot.h;
      Host.Cam by = slot.by;
      Consumer<BufferedImage> one = this.photo;
      this.photo = null;
      this.thread.execute(() -> {
         BufferedImage image;
         try {
            image = one != null ? photo(data, w, h) : picture(data, w, h, this.film.small());
         } finally {
            this.game.addScheduledTask(() -> {
               GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, slot.buffer);
               GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
               GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
               slot.state = 0;
            });
         }

         if (one != null) {
            one.accept(image);
         } else if (this.cam == by) {
            this.film.picture(by, image);
         }
      });
   }

   private void free() {
      this.forget();
      for (Slot slot : this.slots) {
         if (slot.state == 0 && slot.buffer != 0) {
            GL15.glDeleteBuffers(slot.buffer);
            slot.buffer = 0;
            slot.size = 0L;
         }
      }
   }

   /** A picture of the camera: as sharp as the game itself, up to 1080 x 1920. */
   static BufferedImage picture(ByteBuffer data, int w, int h, boolean small) {
      int side = Math.min(w, h);
      if (!small && side >= SMALL_W && side <= W) {
         return whole(data, w, h);
      }

      int toW = small || side < SMALL_W ? SMALL_W : W;
      int toH = toW * 16 / 9;
      return w > h ? shrink(data, w, h, toH, toW) : shrink(data, w, h, toW, toH);
   }

   private static BufferedImage whole(ByteBuffer data, int w, int h) {
      BufferedImage whole = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      int[] out = Pictures.pixels(whole);
      IntBuffer from = data.duplicate().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
      int[] row = new int[w];
      for (int y = 0; y < h; y++) {
         from.get((h - 1 - y) * w, row);
         for (int x = 0; x < w; x++) {
            int c = row[x];
            out[y * w + x] = (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255;
         }
      }

      return whole;
   }

   /** A photo: every pixel of the game, made bigger or smaller smoothly. */
   static BufferedImage photo(ByteBuffer data, int w, int h) {
      BufferedImage whole = Pictures.halve(whole(data, w, h), W);
      return w > h ? Pictures.scale(whole, H, W) : Pictures.scale(whole, W, H);
   }

   /** A picture of the camera. Every pixel of the game counts for as much as it covers, so fine patterns do not flicker. */
   static BufferedImage shrink(ByteBuffer data, int w, int h, int toW, int toH) {
      BufferedImage image = new BufferedImage(toW, toH, 1);
      int[] out = Pictures.pixels(image);
      // Sixteenths of a pixel: where every new pixel starts and how much of the first and last old one it covers.
      int[] from = new int[toW];
      int[] first = new int[toW];
      int[] last = new int[toW];
      int[] more = new int[toW];
      float[] part = new float[toW];
      for (int x = 0; x < toW; x++) {
         int a = x * w * 16 / toW;
         int b = Math.max(a + 1, (x + 1) * w * 16 / toW);
         from[x] = a >> 4;
         more[x] = (b - 1 >> 4) - from[x];
         first[x] = more[x] == 0 ? b - a : 16 - (a & 15);
         last[x] = b - (b - 1 >> 4 << 4);
         part[x] = 1.0F / (b - a);
      }

      IntBuffer pixels = data.duplicate().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
      int[] row = new int[w];
      int[] red = new int[toW];
      int[] green = new int[toW];
      int[] blue = new int[toW];
      for (int y = 0; y < toH; y++) {
         int a = y * h * 16 / toH;
         int b = Math.max(a + 1, (y + 1) * h * 16 / toH);
         Arrays.fill(red, 0);
         Arrays.fill(green, 0);
         Arrays.fill(blue, 0);
         for (int line = a >> 4; line <= b - 1 >> 4; line++) {
            int high = Math.min(b, line + 1 << 4) - Math.max(a, line << 4);
            pixels.get((h - 1 - line) * w, row);
            for (int x = 0; x < toW; x++) {
               int at = from[x];
               int end = at + more[x];
               int c = row[at];
               int rb = (c & 0xFF00FF) * first[x];
               int g = (c >> 8 & 255) * first[x];
               if (end > at) {
                  while (++at < end) {
                     c = row[at];
                     rb += (c & 0xFF00FF) << 4;
                     g += (c >> 8 & 255) << 4;
                  }

                  c = row[end];
                  rb += (c & 0xFF00FF) * last[x];
                  g += (c >> 8 & 255) * last[x];
               }

               red[x] += (rb & 65535) * high;
               green[x] += g * high;
               blue[x] += (rb >>> 16) * high;
            }
         }

         float down = 1.0F / (b - a);
         for (int x = 0; x < toW; x++) {
            float k = down * part[x];
            out[y * toW + x] = (int)(red[x] * k + 0.5F) << 16 | (int)(green[x] * k + 0.5F) << 8 | (int)(blue[x] * k + 0.5F);
         }
      }

      return image;
   }
}
