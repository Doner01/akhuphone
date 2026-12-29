package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ClipTest {
   private static byte[] clip() throws Exception {
      byte[] picture = Pictures.jpeg(new BufferedImage(64, 114, BufferedImage.TYPE_INT_RGB), 0.5F);
      return Clip.pack(900, List.of(new Clip.Piece(false, 0, picture), new Clip.Piece(true, 20, new byte[]{1, 2}), new Clip.Piece(false, 80, picture)));
   }

   @Test
   void comesBackTheSame() throws Exception {
      Clip clip = Clip.read(clip());
      assertEquals(900, clip.length);
      assertEquals(3, clip.pieces.size());
      assertTrue(clip.video());
      assertEquals(64, clip.first().getWidth());
   }

   @Test
   void brokenClipsAreRefusedAndNeverCrash() throws Exception {
      byte[] good = clip();
      assertNull(Clip.read(new byte[0]));
      assertNull(Clip.read("AKC1".getBytes()));
      assertNull(Clip.read(java.util.Arrays.copyOf(good, good.length - 5)));
      Random random = new Random(3L);
      for (int i = 0; i < 20000; i++) {
         byte[] bad = good.clone();
         for (int k = 0; k < 4; k++) {
            bad[4 + random.nextInt(bad.length - 4)] = (byte)random.nextInt();
         }

         Clip clip = Clip.read(bad);
         if (clip != null && i % 200 == 0) {
            clip.first();
         }
      }
   }

   @Test
   void fifteenSecondsOfVideoFit() {
      Recorder recorder = new Recorder();
      recorder.start(true);
      BufferedImage noise = new BufferedImage(540, 960, BufferedImage.TYPE_INT_RGB);
      Random random = new Random(1L);
      for (int i = 0; i < 540 * 960; i++) {
         noise.setRGB(i % 540, i / 540, random.nextInt());
      }

      for (int i = 0; i < 20; i++) {
         recorder.picture(noise);
         recorder.voice(new byte[70]);
         try {
            Thread.sleep(40L);
         } catch (InterruptedException e) {
            fail(e);
         }
      }

      byte[] data = recorder.stop();
      assertNotNull(data);
      assertTrue(data.length <= Clip.BIGGEST);
      assertTrue(Clip.read(data).video());
      assertFalse(recorder.on());
   }
}
