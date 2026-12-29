package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

class VoicePlaybackTest {
   @Test void badCodecFrameDoesNotBreakFollowingSpeech() throws Exception {
      List<short[]> heard = new CopyOnWriteArrayList<>();
      List<String> failures = new CopyOnWriteArrayList<>();
      Voice voice = new Voice(() -> { throw new AssertionError("playback must not open a microphone"); },
         () -> new Voice.Speaker() {
            public boolean ready() { return true; }
            public boolean dry() { return true; }
            public void play(short[] sound) { heard.add(sound); }
            public void close() {}
         }, Runnable::run, bytes -> fail("not recording"), failures::add);
      try {
         voice.hear(new byte[]{(byte)0xff}); // Invalid Opus frame; the codec must reset.
         Thread.sleep(80);
         Codec.Out codec = new Codec.Out();
         short[] tone = new short[Codec.FRAME];
         for (int i = 0; i < tone.length; i++) tone[i] = (short)(5000 * Math.sin(i * .1));
         voice.hear(codec.encode(tone));
         long end = System.nanoTime() + 2_000_000_000L;
         while (heard.isEmpty() && System.nanoTime() < end) Thread.sleep(10);
         assertFalse(heard.isEmpty(), "valid speech after a damaged frame");
         assertEquals(Codec.FRAME, heard.getLast().length);
         assertTrue(failures.isEmpty(), failures.toString());
      } finally { voice.quit(); }
   }
}
