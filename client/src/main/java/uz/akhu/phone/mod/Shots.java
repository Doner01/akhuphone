package uz.akhu.phone.mod;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice.MappedView;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import uz.akhu.phone.mod.ui.Host;

final class Shots {
   static final int W = 540;
   static final int H = 960;
   /** True while the game draws one more picture just for the phone. */
   static boolean extra;
   /** True while that picture looks at the player. */
   static boolean selfie;
   private static float angle = 60.0F;
   /** How far the selfie camera could go from the player last time. A wall behind it makes this short. */
   static float near = Selfie.FAR;
   private final Minecraft game;
   private final BiConsumer<Host.Cam, BufferedImage> film;
   private final BooleanSupplier live;
   private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone camera");
      t.setDaemon(true);
      t.setPriority(4);
      return t;
   });
   private volatile Host.Cam cam = Host.Cam.OFF;
   private Consumer<BufferedImage> photo;
   private static final int BUFFERS = 3;
   private final GpuBuffer[] buffers = new GpuBuffer[BUFFERS];
   private final boolean[] used = new boolean[BUFFERS];
   private volatile double zoom = 1.0;
   private volatile boolean wide;
   private long step = 16_666_667L;
   private boolean broken;
   private long next;
   private int count;
   private long cost;
   private long lastDraw;

   Shots(Minecraft game, BiConsumer<Host.Cam, BufferedImage> film, BooleanSupplier live) {
      this.game = game;
      this.film = film;
      this.live = live;
   }

   void cam(Host.Cam to) {
      this.cam = to;
   }

   /** The angle of the extra picture. Half the zoom shows twice as much. */
   static float angle() {
      return angle;
   }

   /** The angle that still shows the whole head and shoulders from this near. */
   static float tight(double near) {
      return (float)Math.min(125.0, Math.toDegrees(2.0 * Math.atan(0.62 / Math.max(0.1, near - 0.25))));
   }

   static double wide(double angle, double zoom) {
      return Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(angle) / 2.0) / zoom));
   }

   /** The picture of the game itself is enough, unless the camera looks back or sees more than the player does. */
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
         this.free();
         return false;
      } else {
         return this.slot() >= 0 && (this.photo != null || System.nanoTime() >= this.next);
      }
   }

   private int slot() {
      for (int i = 0; i < BUFFERS; i++) {
         if (!this.used[i]) {
            return i;
         }
      }

      return -1;
   }

   void before(DeltaTracker time) {
      if (this.needsExtra() && this.due() && this.game.level != null && this.game.player != null && this.game.isGameLoadFinished()) {
         long start = System.nanoTime();
         extra = true;
         selfie = this.cam == Host.Cam.SELFIE;
         angle = (float)wide(selfie ? Selfie.ANGLE : this.game.options.fov().get(), Math.min(1.0, this.zoom));
         if (selfie) {
            angle = Math.max(angle, tight(near));
         }

         try {
            ((Selfie)this.game.gameRenderer).akhuphone$selfie(time);
         } catch (RuntimeException var8) {
            this.broken = true;
            AkhuPhoneMod.LOG.warn("The selfie camera does not work here", var8);
         } finally {
            extra = selfie = false;
         }

         this.lastDraw = System.nanoTime() - start;
         this.cost = this.cost + this.lastDraw;
         this.next = Math.max(this.next, start + this.lastDraw * 3L);
      }
   }

   void frame(RenderTarget screen) {
      if (this.needsExtra() == extra && this.due()) {
         long start = System.nanoTime();
         // keep the average rate even when game frames do not line up with camera frames
         // An extra picture costs as much as a frame of the game, so 30 a second are enough.
         // A call sends no more than that either.
         this.next = Math.max(this.next + (extra || this.live.getAsBoolean() ? Math.max(this.step, 33_333_333L) : this.step), start);

         try {
            this.copy(screen);
         } catch (RuntimeException var5) {
            this.broken = true;
            AkhuPhoneMod.LOG.warn("The phone camera does not work here", var5);
         }

         if (!extra) {
            this.cost = this.cost + (System.nanoTime() - start);
         }
      }
   }

   void quit() {
      this.broken = true;
      this.thread.shutdown();

      try {
         this.thread.awaitTermination(1L, TimeUnit.SECONDS);
      } catch (InterruptedException var2) {
         Thread.currentThread().interrupt();
      }
   }

   private void copy(RenderTarget screen) {
      GpuTexture texture = screen.getColorTexture();
      if (texture != null && texture.getFormat().blockSize() == 4) {
         int width = texture.getWidth(0);
         int height = texture.getHeight(0);
         double near = Math.max(1.0, this.zoom);
         int across = this.wide ? H : W;
         int down = this.wide ? W : H;
         int w = Math.max(1, (int)(Math.min(width, height * across / down) / near));
         int h = Math.max(1, (int)(Math.min(height, width * down / across) / near));
         long size = w * h * 4L;
         int slot = this.slot();
         if (this.buffers[slot] != null && this.buffers[slot].size() != size) {
            this.buffers[slot].close();
            this.buffers[slot] = null;
         }

         if (this.buffers[slot] == null) {
            this.buffers[slot] = RenderSystem.getDevice().createBuffer(() -> "AkhuPhone camera", 9, size);
         }

         GpuBuffer into = this.buffers[slot];
         Host.Cam by = this.cam;
         this.used[slot] = true;

         try {
            RenderSystem.getDevice()
               .createCommandEncoder()
               .copyTextureToBuffer(texture, into, 0L, () -> this.ready(slot, into, w, h, by), 0, (width - w) / 2, (height - h) / 2, w, h);
         } catch (RuntimeException var12) {
            this.used[slot] = false;
            throw var12;
         }
      } else {
         throw new IllegalStateException("Unknown screen format");
      }
   }

   private void ready(int slot, GpuBuffer from, int w, int h, Host.Cam by) {
      if (!this.broken && this.cam == by) {
         long start = System.nanoTime();

         MappedView view;
         try {
            view = from.map(true, false);
         } catch (RuntimeException var9) {
            this.used[slot] = false;
            this.broken = true;
            AkhuPhoneMod.LOG.warn("The phone camera cannot be read", var9);
            return;
         }

         this.cost = this.cost + (System.nanoTime() - start);
         if (++this.count == 50) {
            AkhuPhoneMod.LOG.info("Camera {}: {} microseconds of game time for each picture", by, this.cost / this.count / 1000L);
            this.count = 0;
            this.cost = 0L;
         }

         Consumer<BufferedImage> one = this.photo;
         this.photo = null;
         this.thread.execute(() -> {
            BufferedImage image;
            try {
               image = one != null ? photo(view.data(), w, h) : (w > h ? shrink(view.data(), w, h, H, W) : shrink(view.data(), w, h, W, H));
            } finally {
               this.game.execute(() -> {
                  view.close();
                  this.used[slot] = false;
               });
            }

            if (this.cam == by) {
               if (one != null) {
                  one.accept(image);
               } else {
                  this.film.accept(by, image);
               }
            }
         });
      } else {
         this.used[slot] = false;
      }
   }

   /** A photo: every pixel of the game, made bigger or smaller smoothly. */
   static BufferedImage photo(ByteBuffer data, int w, int h) {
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

      // Twice as big or more is halved first, so that no pixel gets lost.
      while (Math.min(whole.getWidth(), whole.getHeight()) >= 1800) {
         whole = Pictures.scale(whole, whole.getWidth() / 2, whole.getHeight() / 2);
      }

      return w > h ? Pictures.scale(whole, 1600, 900) : Pictures.scale(whole, 900, 1600);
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

   private void free() {
      for (int i = 0; i < BUFFERS; i++) {
         if (!this.used[i] && this.buffers[i] != null) {
            this.buffers[i].close();
            this.buffers[i] = null;
         }
      }
   }
}
