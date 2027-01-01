package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import uz.akhu.phone.mod.ui.Host;

final class Film {
   private static final int BIGGEST = 28000;
   private static final int[] WIDTHS = new int[]{540, 480, 360, 270, 216};
   private static final double FASTEST = 900000.0;
   /** More pictures a second only make every single one worse. */
   private static final double RATE = 30.0;
   private static final double SLOWEST = 50000.0;
   private static final byte[] GOT_IT = new byte[]{1};
   private final Consumer<byte[]> send;
   private final ExecutorService reader = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone video");
      t.setDaemon(true);
      t.setPriority(4);
      return t;
   });
   private final AtomicReference<byte[]> newest = new AtomicReference<>();
   private volatile BufferedImage own;
   private volatile BufferedImage other;
   private volatile Consumer<BufferedImage> ownScreen = image -> {};
   private volatile Consumer<BufferedImage> recorder = image -> {};
   private volatile BooleanSupplier recording = () -> false;
   private volatile Consumer<BufferedImage> otherScreen = image -> {};
   private volatile Host.Cam cam = Host.Cam.OFF;
   private boolean live;
   private final ArrayDeque<Long> waiting = new ArrayDeque<>();
   private double budget = 600000.0;
   private float quality = 0.8F;
   private int step;
   private long next;
   private static final int IN_FLIGHT = 8;
   private volatile double zoom = 1.0;
   private volatile String filter = "none";
   private final AtomicReference<Film.Shot> pending = new AtomicReference<>();
   private final ExecutorService encoder = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone video out");
      t.setDaemon(true);
      return t;
   });

   private record Shot(Host.Cam by, BufferedImage image) {
   }

   Film(Consumer<byte[]> send) {
      this.send = send;
   }

   BufferedImage own() {
      return this.own;
   }

   BufferedImage other() {
      return this.other;
   }

   /** Where new pictures go right away, on the thread that made them. */
   void screens(Consumer<BufferedImage> own, Consumer<BufferedImage> other) {
      this.ownScreen = own;
      this.otherScreen = other;
   }

   void recorder(Consumer<BufferedImage> recorder, BooleanSupplier recording) {
      this.recorder = recorder;
      this.recording = recording;
   }

   /** Whether the picture on the phone is just what the game draws, so that it can stay on the graphics card. */
   boolean plain() {
      return this.filter.equals("none");
   }

   /** Whether somebody needs the pictures besides the screen of the phone. */
   boolean reads() {
      return !this.plain() || this.live() || this.recording.getAsBoolean();
   }

   /** A call cannot send more, and the phone on the screen is not bigger either. Only a recording needs all of it. */
   boolean small() {
      return this.live() || !this.recording.getAsBoolean();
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

   /** Whether the pictures go to somebody in a call. */
   synchronized boolean live() {
      return this.live;
   }

   synchronized void live(boolean yes) {
      if (this.live != yes) {
         this.live = yes;
         this.waiting.clear();
         this.budget = 600000.0;
         this.next = 0L;
         this.pending.set(null);
         this.quality = 0.8F;
         this.step = 0;
         this.newest.set(null);
         this.other = null;
      }
   }

   /** A picture of a saved video, in the place of the camera. The camera itself goes first. */
   void show(BufferedImage image) {
      synchronized (this) {
         if (this.cam != Host.Cam.OFF) {
            return;
         }

         this.own = image;
      }

      this.ownScreen.accept(image);
   }

   synchronized void filter(String name) {
      if (!this.filter.equals(name)) {
         this.filter = name;
         if (this.cam != Host.Cam.WEBCAM) {
            // The last picture may be an old one: without a filter the phone shows the game itself.
            this.own = null;
         }
      }
   }

   void zoom(double to) {
      this.zoom = to;
   }

   /** Called for every camera frame. Packing for the network happens on its own thread, so it never slows the picture. */
   void picture(Host.Cam by, BufferedImage image) {
      double near = this.zoom;
      if (by == Host.Cam.WEBCAM && near > 1.001) {
         int w = (int)(image.getWidth() / near);
         int h = (int)(image.getHeight() / near);
         image = Pictures.scale(image.getSubimage((image.getWidth() - w) / 2, (image.getHeight() - h) / 2, w, h), image.getWidth(), image.getHeight());
      }

      image = Filters.apply(image, this.filter);
      if (this.cam == by) {
         // The phone shows a plain picture of the game straight from the graphics card.
         if (by == Host.Cam.WEBCAM || !this.plain()) {
            this.ownScreen.accept(image);
         }

         this.recorder.accept(image);
      }

      synchronized (this) {
         if (this.cam != by) {
            return;
         }

         this.own = image;
         if (!this.live) {
            return;
         }
      }

      if (this.pending.getAndSet(new Film.Shot(by, image)) == null) {
         this.encoder.execute(this::encode);
      }
   }

   private void encode() {
      Film.Shot shot = this.pending.getAndSet(null);
      if (shot == null) {
         return;
      }

      int width;
      float how;
      synchronized (this) {
         long now = System.currentTimeMillis();

         while (!this.waiting.isEmpty() && now - this.waiting.peek() > 3000L) {
            this.waiting.poll();
            this.slower();
         }

         if (this.cam != shot.by() || !this.live || this.waiting.size() >= IN_FLIGHT || now + 4L < this.next) {
            return;
         }

         width = WIDTHS[this.step];
         how = this.quality;
      }

      byte[] data;
      try {
         BufferedImage image = shot.image();
         boolean wide = image.getWidth() > image.getHeight();
         int across = wide ? width * 16 / 9 : width;
         int down = wide ? width : width * 16 / 9;
         BufferedImage fit = across == image.getWidth() ? image : Pictures.scale(Pictures.halve(image, width), across, down);
         data = Pictures.jpeg(fit, how);
         if (data.length > BIGGEST) {
            // A sudden view full of details: a rougher picture is better than a missing one.
            data = Pictures.jpeg(fit, how * 0.4F);
         }
      } catch (IOException var11) {
         AkhuPhoneMod.LOG.debug("Video", var11);
         return;
      }

      synchronized (this) {
         this.learn(data.length);
         if (this.cam == shot.by() && this.live && data.length <= BIGGEST) {
            long now = System.currentTimeMillis();
            this.next = Math.max(this.next, now - 20L) + (long)Math.max(1000.0 / RATE, data.length * 1000 / this.budget);
            this.waiting.add(now);
            this.send.accept(data);
         }
      }
   }

   /** Chooses how fine the next picture is, from the size of this one. */
   private void learn(int size) {
      double aim = Math.min(26000.0, this.budget / RATE);
      this.quality = Math.clamp(this.quality * (float)Math.pow(aim / size, 0.35), 0.15F, 0.93F);
      if (this.quality < 0.3F && this.step < WIDTHS.length - 1) {
         this.step++;
         this.quality = 0.45F;
      } else if (this.quality > 0.78F && this.step > 0) {
         this.step--;
         this.quality = 0.5F;
      }
   }

   private void slower() {
      this.budget = Math.max(SLOWEST, this.budget * 0.93);
   }

   void packet(byte[] data) {
      if (data.length == 1) {
         synchronized (this) {
            Long sent = this.waiting.poll();
            if (sent != null && System.currentTimeMillis() - sent > 500L) {
               this.slower();
            } else {
               this.budget = Math.min(FASTEST, this.budget * 1.005);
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
         if (image != null) {
            this.otherScreen.accept(image);
         }

         synchronized (this) {
            if (this.live && (image != null || data.length == 0)) {
               this.other = image;
            }
         }
      }
   }
}
