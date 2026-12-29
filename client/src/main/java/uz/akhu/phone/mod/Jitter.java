package uz.akhu.phone.mod;

import java.util.ArrayDeque;
import java.util.Arrays;

final class Jitter {
   static final int START = 3;
   static final int MOST = 6;
   private static final int WAIT = 120;
   private final ArrayDeque<byte[]> frames = new ArrayDeque<>();
   private byte[] last;
   private long lastTime;
   private long since;
   private boolean playing;

   synchronized void add(byte[] frame, long now) {
      if (this.last == null || now - this.lastTime >= 20L || !Arrays.equals(this.last, frame)) {
         this.last = frame;
         this.lastTime = now;
         if (this.frames.isEmpty()) {
            this.since = now;
         }

         this.frames.add(frame);
         if (this.frames.size() > 6) {
            while (this.frames.size() > 3) {
               this.frames.poll();
            }
         }
      }
   }

   synchronized byte[] take(long now) {
      if (this.playing || !this.frames.isEmpty() && (this.frames.size() >= 3 || now - this.since >= 120L)) {
         this.playing = true;
         return this.frames.poll();
      } else {
         return null;
      }
   }

   synchronized void dry() {
      this.playing = false;
   }

   synchronized void clear() {
      this.frames.clear();
      this.last = null;
      this.playing = false;
   }

   synchronized int size() {
      return this.frames.size();
   }
}
