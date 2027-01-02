package uz.akhu.phone.mod;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/** Microphone and speaker of a call, with what Java itself brings. The sound of the game is not touched. */
final class JavaSound {
   private static final AudioFormat FORMAT = new AudioFormat(48000.0F, 16, 1, true, false);
   private static final DataLine.Info MIC = new DataLine.Info(TargetDataLine.class, FORMAT);
   private static final DataLine.Info SPEAKER = new DataLine.Info(SourceDataLine.class, FORMAT);

   private JavaSound() {
   }

   private static List<Mixer.Info> all(DataLine.Info what) {
      List<Mixer.Info> found = new ArrayList<>();
      for (Mixer.Info info : AudioSystem.getMixerInfo()) {
         if (AudioSystem.getMixer(info).isLineSupported(what)) {
            found.add(info);
         }
      }

      return found;
   }

   static List<String> mics() {
      return all(MIC).stream().map(Mixer.Info::getName).distinct().toList();
   }

   static List<String> speakers() {
      return all(SPEAKER).stream().map(Mixer.Info::getName).distinct().toList();
   }

   /** The device with this name, or null for the normal one. */
   private static Mixer.Info named(DataLine.Info what, String name) {
      return name.isEmpty() ? null : all(what).stream().filter(i -> i.getName().toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))).findFirst().orElse(null);
   }

   static Voice.Mic mic(String name) throws IOException {
      Mixer.Info from = named(MIC, name);
      if (from == null && !name.isEmpty()) {
         throw new IOException("No microphone with the name \"" + name + "\" found.");
      }

      TargetDataLine line;
      try {
         line = (TargetDataLine)(from == null ? AudioSystem.getLine(MIC) : AudioSystem.getMixer(from).getLine(MIC));
         line.open(FORMAT, 48000);
      } catch (IllegalArgumentException e) {
         throw new IOException("No microphone found.");
      } catch (LineUnavailableException e) {
         throw new IOException("The microphone cannot be opened. Does Windows allow it?");
      }

      line.start();
      return new Voice.Mic() {
         private byte[] bytes = new byte[0];

         @Override
         public boolean read(short[] frame) {
            int size = frame.length * 2;
            if (line.available() < size) {
               return false;
            }

            if (this.bytes.length != size) {
               this.bytes = new byte[size];
            }

            if (line.read(this.bytes, 0, size) < size) {
               return false;
            }

            for (int i = 0; i < frame.length; i++) {
               frame[i] = (short)(this.bytes[i * 2] & 255 | this.bytes[i * 2 + 1] << 8);
            }

            return true;
         }

         @Override
         public void close() {
            line.stop();
            line.close();
         }
      };
   }

   static Voice.Speaker speaker(String name, DoubleSupplier volume) throws IOException {
      Mixer.Info to = named(SPEAKER, name);
      SourceDataLine line;
      try {
         line = (SourceDataLine)(to == null ? AudioSystem.getLine(SPEAKER) : AudioSystem.getMixer(to).getLine(SPEAKER));
         line.open(FORMAT, 19200);
      } catch (IllegalArgumentException | LineUnavailableException e) {
         throw new IOException("No speaker found for the call.");
      }

      line.start();
      return new Voice.Speaker() {
         private byte[] bytes = new byte[0];

         private int waiting() {
            return line.getBufferSize() - line.available();
         }

         @Override
         public boolean ready() {
            // Two pieces of 20 milliseconds wait at most, so a call is not late.
            return this.waiting() < 3840;
         }

         @Override
         public void play(short[] frame) {
            double loud = volume.getAsDouble();
            Codec.louder(frame, Math.max(1.0, loud));
            double soft = Math.min(1.0, loud);
            if (this.bytes.length != frame.length * 2) {
               this.bytes = new byte[frame.length * 2];
            }

            for (int i = 0; i < frame.length; i++) {
               int s = (int)(frame[i] * soft);
               this.bytes[i * 2] = (byte)s;
               this.bytes[i * 2 + 1] = (byte)(s >> 8);
            }

            line.write(this.bytes, 0, this.bytes.length);
         }

         @Override
         public boolean dry() {
            return this.waiting() <= 0;
         }

         @Override
         public void close() {
            line.stop();
            line.close();
         }
      };
   }
}
