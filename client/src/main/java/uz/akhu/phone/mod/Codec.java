package uz.akhu.phone.mod;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import java.util.Arrays;

final class Codec {
   static final int RATE = 48000;
   /** 20 milliseconds. */
   static final int FRAME = 960;
   static final int BIGGEST = 500;

   private Codec() {
   }

   static final class Gate {
      private static final double LOUD = 180.0;
      private static final int HOLD = 24;
      private int left;

      boolean open(short[] sound) {
         double sum = 0.0;

         for (short s : sound) {
            sum += s * s;
         }

         this.left = Math.sqrt(sum / sound.length) > 180.0 ? HOLD : this.left - 1;
         return this.left > 0;
      }
   }

   static final class In {
      private OpusDecoder opus;
      private final short[] room = new short[5760];

      short[] decode(byte[] packet) {
         if (packet.length != 0 && packet.length <= 500) {
            try {
               if (this.opus == null) {
                  this.opus = new OpusDecoder(48000, 1);
               }

               int n = this.opus.decode(packet, 0, packet.length, this.room, 0, this.room.length, false);
               return n == FRAME ? Arrays.copyOf(this.room, FRAME) : null;
            } catch (RuntimeException | AssertionError | OpusException var3) {
               this.opus = null;
               return null;
            }
         } else {
            return null;
         }
      }
   }

   static final class Out {
      private final OpusEncoder opus;
      private final byte[] room = new byte[500];

      Out() throws OpusException {
         this.opus = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_VOIP);
         this.opus.setBitrate(28000);
         this.opus.setComplexity(5);
      }

      byte[] encode(short[] sound) throws OpusException {
         return Arrays.copyOf(this.room, this.opus.encode(sound, 0, FRAME, this.room, 0, 500));
      }
   }
}
