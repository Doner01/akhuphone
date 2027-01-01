package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Collects the pictures of the camera and the voice of the player while a recording runs. */
final class Recorder {
   static final int VIDEO = 15000;
   static final int VOICE = 60000;
   /** 30 pictures a second. */
   private static final double EVERY = 1000.0 / 30.0;
   /** What one picture may take, so that 15 seconds stay small enough to send. */
   private static final int EACH = 12500;
   private static final int LONG = 960;
   private static final int SHORT = 540;
   private final ExecutorService packer = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone recording");
      t.setDaemon(true);
      return t;
   });
   private final List<Clip.Piece> pieces = new ArrayList<>();
   private boolean on;
   private boolean video;
   private long started;
   private double next;
   private int size;
   private int packing;
   private int take;
   private float quality;
   private Sharp.Writer sharp;

   void start(boolean video) {
      this.start(video, null);
   }

   /** With a file, every picture also goes there as sharp as it is. */
   synchronized void start(boolean video, Sharp.Writer sharp) {
      this.sharp = sharp;
      this.pieces.clear();
      this.on = true;
      this.video = video;
      this.started = System.nanoTime();
      this.next = 0.0;
      this.size = 8;
      this.packing = 0;
      this.take++;
      this.quality = 0.5F;
   }

   synchronized boolean on() {
      return this.on;
   }

   synchronized boolean video() {
      return this.on && this.video;
   }

   /** Milliseconds so far. */
   synchronized int time() {
      return this.on ? (int)Math.min((System.nanoTime() - this.started) / 1000000L, this.video ? VIDEO : VOICE) : 0;
   }

   synchronized boolean full() {
      return this.on && (this.time() >= (this.video ? VIDEO : VOICE) || this.size > Clip.BIGGEST - 120000);
   }

   /** Takes a picture if it is time for one. Packing happens on its own thread, so the camera never waits. */
   void picture(BufferedImage image) {
      int time;
      int take;
      synchronized (this) {
         time = this.time();
         if (this.on && this.video && this.sharp != null) {
            this.sharp.picture(image, time);
         }

         // A little early is fine: the camera and the recording do not beat together.
         if (!this.on || !this.video || time + 6.0 < this.next || this.packing > 3) {
            return;
         }

         this.next = Math.max(this.next + EVERY, time - EVERY);
         this.packing++;
         take = this.take;
      }

      this.packer.execute(() -> this.pack(image, time, take));
   }

   private void pack(BufferedImage image, int time, int take) {
      byte[] data = null;
      float how;
      synchronized (this) {
         how = this.quality;
      }

      try {
         boolean wide = image.getWidth() > image.getHeight();
         int w = wide ? LONG : SHORT;
         int h = wide ? SHORT : LONG;
         data = Pictures.jpeg(image.getWidth() == w && image.getHeight() == h ? image : Pictures.scale(image, w, h), how);
      } catch (IOException | RuntimeException e) {
         AkhuPhoneMod.LOG.debug("Recording", e);
      }

      synchronized (this) {
         if (take == this.take) {
            this.packing--;
            if (data != null) {
               this.quality = Math.clamp(this.quality * (float)Math.pow(this.aim(time) / data.length, 0.35), 0.08F, 0.9F);
               this.add(false, time, data);
            }
         }
      }
   }

   /** What the next picture may take. After big ones the rest gets smaller, so that all 15 seconds fit. */
   private double aim(int time) {
      double left = Clip.BIGGEST - 220000.0 - this.size;
      return Math.clamp(left / Math.max(1.0, (VIDEO - time) / EVERY), 3000.0, EACH);
   }

   synchronized void voice(byte[] packet) {
      this.add(true, this.time(), packet);
   }

   private void add(boolean voice, int time, byte[] data) {
      if (this.on && this.size + 9 + data.length <= Clip.BIGGEST) {
         this.pieces.add(new Clip.Piece(voice, time, data));
         this.size += 9 + data.length;
      }
   }

   /** The sharp file of this recording. Whoever takes it closes it. */
   synchronized Sharp.Writer sharp() {
      Sharp.Writer was = this.sharp;
      this.sharp = null;
      return was;
   }

   /** Ends the recording. Returns null when there is nothing worth keeping. */
   byte[] stop() {
      synchronized (this) {
         if (!this.on) {
            return null;
         }
      }

      int length = this.time();
      try {
         // The last pictures may still be on their way.
         this.packer.submit(() -> {}).get(1L, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      } catch (ExecutionException | TimeoutException e) {
         AkhuPhoneMod.LOG.debug("Recording", e);
      }

      synchronized (this) {
         boolean good = this.on && length >= 500 && !this.pieces.isEmpty();
         this.on = false;
         this.take++;
         this.pieces.removeIf(piece -> piece.time() > length);
         this.pieces.sort(Comparator.comparingInt(Clip.Piece::time));
         byte[] data = good && !this.pieces.isEmpty() ? Clip.pack(length, this.pieces) : null;
         this.pieces.clear();
         return data;
      }
   }
}
