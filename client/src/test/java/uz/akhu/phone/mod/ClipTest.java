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

   /** The camera gives 60 pictures a second here; 30 of them are kept, evenly. */
   @Test
   void recordsThirtyPicturesASecond() throws Exception {
      Recorder recorder = new Recorder();
      BufferedImage world = ClipTest.world();
      recorder.start(true);
      long start = System.nanoTime();
      long slowest = 0L;
      for (int i = 0; i < 180; i++) {
         BufferedImage image = world.getSubimage(i * 2, i, 540, 960);
         long before = System.nanoTime();
         recorder.picture(image);
         slowest = Math.max(slowest, System.nanoTime() - before);
         if (i % 3 == 0) {
            recorder.voice(new byte[70]);
         }

         long wait = start + (i + 1) * 16_666_667L - System.nanoTime();
         if (wait > 0L) {
            Thread.sleep(wait / 1000000L, (int)(wait % 1000000L));
         }
      }

      byte[] data = recorder.stop();
      Clip clip = Clip.read(data);
      assertNotNull(clip);
      java.util.List<Integer> times = clip.pieces.stream().filter(p -> !p.voice()).map(Clip.Piece::time).toList();
      double fps = times.size() * 1000.0 / clip.length;
      int gap = 0;
      for (int i = 1; i < times.size(); i++) {
         gap = Math.max(gap, times.get(i) - times.get(i - 1));
      }

      System.out.printf("Recording: %.1f pictures a second, longest gap %d ms, %d KB for 15 s, camera waited %.1f ms%n", fps, gap, data.length / 1024 * 15000L / clip.length, slowest / 1e6);
      assertTrue(fps > 24.0, "only " + fps + " a second");
      assertTrue(data.length * 15000L / clip.length < Clip.BIGGEST, "15 seconds have to fit");
      assertEquals(960, clip.first().getHeight());
   }

   /** A picture with as much in it as a forest. */
   private static BufferedImage world() {
      BufferedImage world = new BufferedImage(1000, 1200, BufferedImage.TYPE_INT_RGB);
      Random random = new Random(1L);
      java.awt.Graphics2D g = world.createGraphics();
      for (int y = 0; y < 1200; y += 12) {
         for (int x = 0; x < 1000; x += 12) {
            int v = random.nextInt(60);
            g.setColor(new java.awt.Color(40 + v, 90 + v + y / 20, 30 + v / 2));
            g.fillRect(x, y, 12, 12);
         }
      }

      g.dispose();
      return world;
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
