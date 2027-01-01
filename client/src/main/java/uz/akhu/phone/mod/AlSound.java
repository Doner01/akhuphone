package uz.akhu.phone.mod;

import java.io.IOException;
import java.nio.IntBuffer;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.ALUtil;
import org.lwjgl.openal.EXTThreadLocalContext;

final class AlSound {
   private AlSound() {
   }

   static List<String> mics() {
      List<String> names = ALUtil.getStringList(0L, 784);
      return names == null ? List.of() : names;
   }

   static List<String> speakers() {
      List<String> names = ALUtil.getStringList(0L, 4115);
      return names == null ? List.of() : names;
   }

   static Voice.Mic mic(String name) throws IOException {
      List<String> names = mics();
      if (names.isEmpty()) {
         throw new IOException("No microphone found.");
      } else {
         String wanted = null;
         if (!name.isEmpty()) {
            wanted = names.stream()
               .filter(n -> n.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT)))
               .findFirst()
               .orElseThrow(() -> new IOException("No microphone with the name \"" + name + "\" found."));
         }

         final long device = ALC11.alcCaptureOpenDevice(wanted, 48000, 4353, 24000);
         if (device == 0L) {
            throw new IOException("The microphone cannot be opened. Does Windows allow it?");
         } else {
            ALC11.alcCaptureStart(device);
            return new Voice.Mic() {
               @Override
               public boolean read(short[] frame) {
                  if (ALC10.alcGetInteger(device, 786) < frame.length) {
                     return false;
                  } else {
                     ALC11.alcCaptureSamples(device, frame, frame.length);
                     return true;
                  }
               }

               @Override
               public void close() {
                  ALC11.alcCaptureStop(device);
                  ALC11.alcCaptureCloseDevice(device);
               }
            };
         }
      }
   }

   static Voice.Speaker speaker(String name, DoubleSupplier volume) throws IOException {
      long device = ALC10.alcOpenDevice(name.isEmpty() ? null : name);
      if (device == 0L) {
         device = ALC10.alcOpenDevice((CharSequence)null);
      }

      if (device == 0L) {
         throw new IOException("No speaker found for the call.");
      } else {
         ALCCapabilities can = ALC.createCapabilities(device);
         long context = can.ALC_EXT_thread_local_context ? ALC10.alcCreateContext(device, (IntBuffer)null) : 0L;
         if (context != 0L && EXTThreadLocalContext.alcSetThreadContext(context)) {
            AL.createCapabilities(can);
            return new AlSound.Speaker(device, context, volume);
         } else {
            if (context != 0L) {
               ALC10.alcDestroyContext(context);
            }

            ALC10.alcCloseDevice(device);
            throw new IOException("The voice cannot be played on this PC.");
         }
      }
   }

   private static final class Speaker implements Voice.Speaker {
      private static final int QUEUE = 2;
      private final long device;
      private final long context;
      private final DoubleSupplier volume;
      private final int source = AL10.alGenSources();

      Speaker(long device, long context, DoubleSupplier volume) {
         this.device = device;
         this.context = context;
         this.volume = volume;
      }

      @Override
      public boolean ready() {
         for (int n = AL10.alGetSourcei(this.source, 4118); n > 0; n--) {
            AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(this.source));
         }

         return AL10.alGetSourcei(this.source, 4117) < 2;
      }

      @Override
      public void play(short[] frame) {
         double loud = this.volume.getAsDouble();
         // OpenAL itself goes no higher than 1.
         Codec.louder(frame, Math.max(1.0, loud));
         int buffer = AL10.alGenBuffers();
         AL10.alBufferData(buffer, 4353, frame, 48000);
         AL10.alSourcef(this.source, 4106, (float)Math.min(1.0, loud));
         AL10.alSourceQueueBuffers(this.source, buffer);
         if (AL10.alGetSourcei(this.source, 4112) != 4114) {
            AL10.alSourcePlay(this.source);
         }
      }

      @Override
      public boolean dry() {
         return AL10.alGetSourcei(this.source, 4112) != 4114;
      }

      @Override
      public void close() {
         AL10.alSourceStop(this.source);
         this.ready();
         AL10.alDeleteSources(this.source);
         EXTThreadLocalContext.alcSetThreadContext(0L);
         AL.setCurrentThread(null);
         ALC10.alcDestroyContext(this.context);
         ALC10.alcCloseDevice(this.device);
      }
   }
}
