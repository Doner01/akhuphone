package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Collects the pictures of the camera and the voice of the player while a recording runs. */
final class Recorder {
   static final int VIDEO = 15000;
   static final int VOICE = 60000;
   private static final int EVERY = 80;
   private final List<Clip.Piece> pieces = new ArrayList<>();
   private boolean on;
   private boolean video;
   private long started;
   private long next;
   private int size;

   synchronized void start(boolean video) {
      this.pieces.clear();
      this.on = true;
      this.video = video;
      this.started = System.currentTimeMillis();
      this.next = 0L;
      this.size = 8;
   }

   synchronized boolean on() {
      return this.on;
   }

   synchronized boolean video() {
      return this.on && this.video;
   }

   /** Milliseconds so far. */
   synchronized int time() {
      return this.on ? (int)Math.min(System.currentTimeMillis() - this.started, this.video ? VIDEO : VOICE) : 0;
   }

   synchronized boolean full() {
      return this.on && (this.time() >= (this.video ? VIDEO : VOICE) || this.size > Clip.BIGGEST - 60000);
   }

   void picture(BufferedImage image) {
      synchronized (this) {
         long now = System.currentTimeMillis();
         if (!this.on || !this.video || now < this.next) {
            return;
         }

         this.next = now + EVERY;
      }

      try {
         boolean wide = image.getWidth() > image.getHeight();
         byte[] data = Pictures.jpeg(Pictures.scale(image, wide ? 576 : 324, wide ? 324 : 576), 0.5F);
         this.add(false, data);
      } catch (IOException e) {
         AkhuPhoneMod.LOG.debug("Recording", e);
      }
   }

   void voice(byte[] packet) {
      this.add(true, packet);
   }

   private synchronized void add(boolean voice, byte[] data) {
      if (this.on && !this.full()) {
         this.pieces.add(new Clip.Piece(voice, this.time(), data));
         this.size += 9 + data.length;
      }
   }

   /** Ends the recording. Returns null when there is nothing worth keeping. */
   synchronized byte[] stop() {
      int length = this.time();
      boolean good = this.on && length >= 500 && !this.pieces.isEmpty();
      this.on = false;
      byte[] data = good ? Clip.pack(length, this.pieces) : null;
      this.pieces.clear();
      return data;
   }
}
