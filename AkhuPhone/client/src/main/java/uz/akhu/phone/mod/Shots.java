package uz.akhu.phone.mod;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice.MappedView;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import uz.akhu.phone.mod.ui.Host;

final class Shots {
   static final int W = 480;
   static final int H = 854;
   static boolean selfie;
   private final Minecraft game;
   private final BiConsumer<Host.Cam, BufferedImage> film;
   private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone camera");
      t.setDaemon(true);
      t.setPriority(1);
      return t;
   });
   private volatile Host.Cam cam = Host.Cam.OFF;
   private Consumer<BufferedImage> photo;
   private GpuBuffer buffer;
   private boolean busy;
   private boolean broken;
   private long next;
   private int count;
   private long cost;
   private long lastDraw;

   Shots(Minecraft game, BiConsumer<Host.Cam, BufferedImage> film) {
      this.game = game;
      this.film = film;
   }

   void cam(Host.Cam to) {
      this.cam = to;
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
      if (this.broken || this.busy) {
         return false;
      } else if (!this.filming()) {
         this.photo = null;
         this.free();
         return false;
      } else {
         return this.photo != null || System.nanoTime() >= this.next;
      }
   }

   void before(DeltaTracker time) {
      if (this.cam == Host.Cam.SELFIE && this.due() && this.game.level != null && this.game.player != null && this.game.isGameLoadFinished()) {
         long start = System.nanoTime();
         selfie = true;

         try {
            ((Selfie)this.game.gameRenderer).akhuphone$selfie(time);
         } catch (RuntimeException var8) {
            this.broken = true;
            AkhuPhoneMod.LOG.warn("The selfie camera does not work here", var8);
         } finally {
            selfie = false;
         }

         this.lastDraw = System.nanoTime() - start;
         this.cost = this.cost + this.lastDraw;
         this.next = Math.max(this.next, start + this.lastDraw * 5L);
      }
   }

   void frame(RenderTarget screen) {
      if (this.cam == Host.Cam.SELFIE == selfie && this.due()) {
         long start = System.nanoTime();
         this.next = start + 55000000L;

         try {
            this.copy(screen);
         } catch (RuntimeException var5) {
            this.broken = true;
            AkhuPhoneMod.LOG.warn("The phone camera does not work here", var5);
         }

         if (!selfie) {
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
         int w = Math.max(1, Math.min(width, height * 480 / 854));
         int h = Math.max(1, Math.min(height, width * 854 / 480));
         long size = w * h * 4L;
         if (this.buffer == null || this.buffer.size() != size) {
            this.free();
            this.buffer = RenderSystem.getDevice().createBuffer(() -> "AkhuPhone camera", 9, size);
         }

         GpuBuffer into = this.buffer;
         Host.Cam by = this.cam;
         this.busy = true;

         try {
            RenderSystem.getDevice()
               .createCommandEncoder()
               .copyTextureToBuffer(texture, into, 0L, () -> this.ready(into, w, h, by), 0, (width - w) / 2, (height - h) / 2, w, h);
         } catch (RuntimeException var12) {
            this.busy = false;
            throw var12;
         }
      } else {
         throw new IllegalStateException("Unknown screen format");
      }
   }

   private void ready(GpuBuffer from, int w, int h, Host.Cam by) {
      if (!this.broken && this.cam == by) {
         long start = System.nanoTime();

         MappedView view;
         try {
            view = from.map(true, false);
         } catch (RuntimeException var9) {
            this.busy = false;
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
               image = one != null ? shrink(view.data(), w, h, 720, 1280) : shrink(view.data(), w, h, 480, 854);
            } finally {
               this.game.execute(() -> {
                  view.close();
                  this.busy = false;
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
         this.busy = false;
      }
   }

   static BufferedImage shrink(ByteBuffer data, int w, int h, int toW, int toH) {
      BufferedImage image = new BufferedImage(toW, toH, 1);
      int[] out = ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
      int[][] rows = new int[][]{new int[w], new int[w]};
      IntBuffer from = data.duplicate().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();

      for (int y = 0; y < toH; y++) {
         for (int j = 0; j < 2; j++) {
            from.get((h - 1 - (y * 2 + j) * h / (toH * 2)) * w, rows[j]);
         }

         for (int x = 0; x < toW; x++) {
            int a = x * 2 * w / (toW * 2);
            int b = (x * 2 + 1) * w / (toW * 2);
            int rb = 0;
            int g = 0;

            for (int[] row : rows) {
               rb += (row[a] & 16711935) + (row[b] & 16711935);
               g += (row[a] >> 8 & 0xFF) + (row[b] >> 8 & 0xFF);
            }

            out[y * toW + x] = (rb >> 2 & 0xFF) << 16 | g >> 2 << 8 | rb >> 18 & 0xFF;
         }
      }

      return image;
   }

   private void free() {
      if (this.buffer != null) {
         this.buffer.close();
         this.buffer = null;
      }
   }
}
