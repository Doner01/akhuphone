package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import uz.akhu.phone.mod.ui.Host;

final class Film {
   private static final int BIGGEST = 28000;
   private static final int[] WIDTHS = new int[]{480, 360, 270, 216};
   private static final double FASTEST = 450000.0;
   private static final double SLOWEST = 50000.0;
   private static final byte[] GOT_IT = new byte[]{1};
   private final Consumer<byte[]> send;
   private final ExecutorService reader = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone video");
      t.setDaemon(true);
      t.setPriority(1);
      return t;
   });
   private final AtomicReference<byte[]> newest = new AtomicReference<>();
   private volatile BufferedImage own;
   private volatile BufferedImage other;
   private Host.Cam cam = Host.Cam.OFF;
   private boolean live;
   private final ArrayDeque<Long> waiting = new ArrayDeque<>();
   private double budget = 450000.0;
   private float quality = 0.8F;
   private int step;
   private long next;

   Film(Consumer<byte[]> send) {
      this.send = send;
   }

   BufferedImage own() {
      return this.own;
   }

   BufferedImage other() {
      return this.other;
   }

   synchronized void cam(Host.Cam to) {
      if (this.cam != to) {
         this.cam = to;
         this.own = null;
         if (to == Host.Cam.OFF && this.live) {
            this.send.accept(new byte[0]);
         }
      }
   }

   synchronized void live(boolean yes) {
      if (this.live != yes) {
         this.live = yes;
         this.waiting.clear();
         this.budget = 450000.0;
         this.quality = 0.8F;
         this.step = 0;
         this.newest.set(null);
         this.other = null;
      }
   }

   void picture(Host.Cam by, BufferedImage image) {
      int width;
      float how;
      synchronized (this) {
         if (this.cam != by) {
            return;
         }

         this.own = image;
         long now = System.currentTimeMillis();

         while (!this.waiting.isEmpty() && now - this.waiting.peek() > 3000L) {
            this.waiting.poll();
            this.slower();
         }

         if (!this.live || this.waiting.size() >= 3 || now < this.next) {
            return;
         }

         width = WIDTHS[this.step];
         how = this.quality;
      }

      byte[] data;
      try {
         data = Pictures.jpeg(width == image.getWidth() ? image : Pictures.scale(image, width, width * 854 / 480), how);
      } catch (IOException var11) {
         AkhuPhoneMod.LOG.debug("Video", var11);
         return;
      }

      synchronized (this) {
         this.learn(data.length);
         if (this.cam == by && this.live && data.length <= 28000) {
            long now = System.currentTimeMillis();
            this.next = now + (long)(data.length * 1000 / this.budget);
            this.waiting.add(now);
            this.send.accept(data);
         }
      }
   }

   private void learn(int size) {
      double aim = Math.min(26000.0, this.budget / 16.0);
      if (size > aim) {
         this.quality -= size > aim * 1.5 ? 0.12F : 0.04F;
      } else if (size < aim * 0.85) {
         this.quality += 0.02F;
      }

      if (this.quality < 0.4F && this.step < WIDTHS.length - 1) {
         this.step++;
         this.quality = 0.6F;
      } else if (this.quality > 0.7F && this.step > 0) {
         this.step--;
         this.quality = 0.5F;
      }

      this.quality = Math.clamp(this.quality, 0.15F, 0.9F);
   }

   private void slower() {
      this.budget = Math.max(50000.0, this.budget * 0.8);
   }

   void packet(byte[] data) {
      if (data.length == 1) {
         synchronized (this) {
            Long sent = this.waiting.poll();
            if (sent != null && System.currentTimeMillis() - sent > 500L) {
               this.slower();
            } else {
               this.budget = Math.min(450000.0, this.budget * 1.02);
            }
         }
      } else {
         synchronized (this) {
            if (!this.live) {
               return;
            }
         }

         if (data.length > 0) {
            this.send.accept(GOT_IT);
         }

         if (this.newest.getAndSet(data) == null) {
            this.reader.execute(this::read);
         }
      }
   }

   private void read() {
      byte[] data = this.newest.getAndSet(null);
      if (data != null) {
         BufferedImage image = Pictures.read(data);
         synchronized (this) {
            if (this.live && (image != null || data.length == 0)) {
               this.other = image;
            }
         }
      }
   }
}
