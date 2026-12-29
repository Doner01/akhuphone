package uz.akhu.phone.mod;

import java.util.ArrayDeque;
import java.util.Arrays;

final class Jitter {
   static final int START = 3;
   static final int MOST = 8;
   private static final int WAIT = 60;
   private final ArrayDeque<byte[]> frames = new ArrayDeque<>();
   private byte[] last;
   private long lastTime;
   private long since;
   private boolean playing;

   synchronized void add(byte[] frame, long now) {
      if (this.last == null || now - this.lastTime >= 8L || !Arrays.equals(this.last, frame)) {
         this.last = frame;
         this.lastTime = now;
         if (this.frames.isEmpty()) {
            this.since = now;
         }

         this.frames.add(frame);
         if (this.frames.size() > MOST) {
            while (this.frames.size() > START) {
               this.frames.poll();
            }
         }
      }
   }

   synchronized byte[] take(long now) {
      if (this.playing || !this.frames.isEmpty() && (this.frames.size() >= START || now - this.since >= WAIT)) {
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
