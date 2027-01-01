package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import uz.akhu.phone.mod.ui.Host;

class CameraTest {
   @Test
   void shrinkKeepsColoursAndTheRightWayUp() {
      for (int[] size : new int[][]{{607, 1080}, {810, 1440}, {540, 960}, {270, 480}, {1215, 2160}, {101, 180}}) {
         int w = size[0];
         int h = size[1];
         ByteBuffer data = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
         // The game gives the lowest line first and the colours the other way around.
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               data.putInt((h - 1 - y) * w * 4 + x * 4, y < h / 2 ? 0x102040 : 0xC0FF08);
            }
         }

         BufferedImage image = Shots.shrink(data, w, h, 540, 960);
         assertEquals(0x402010, image.getRGB(0, 0) & 0xFFFFFF);
         assertEquals(0x402010, image.getRGB(539, 470) & 0xFFFFFF);
         assertEquals(0x08FFC0, image.getRGB(539, 959) & 0xFFFFFF);
      }
   }

   @Test
   void fineLinesBecomeTheirAverage() {
      int w = 1080;
      int h = 1920;
      ByteBuffer data = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
      for (int i = 0; i < w * h; i++) {
         data.putInt(i * 4, i % 2 == 0 ? 0xFFFFFF : 0);
      }

      assertEquals(0x808080, Shots.shrink(data, w, h, 540, 960).getRGB(200, 300) & 0xFFFFFF);
   }

   /** A world of blocks with rough textures, as hard to pack as Minecraft. */
   private static BufferedImage world(int shift) {
      BufferedImage image = new BufferedImage(540, 960, BufferedImage.TYPE_INT_RGB);
      for (int y = 0; y < 960; y++) {
         for (int x = 0; x < 540; x++) {
            int cell = (x + shift) / 5 * 7919 + y / 5 * 104729;
            int v = 90 + new Random(cell).nextInt(26);
            image.setRGB(x, y, v << 16 | v - 20 << 8 | v - 40);
         }
      }

      return image;
   }

   @Test
   void aCallSendsFullSizePicturesAtThirtyASecond() throws Exception {
      List<byte[]> sent = new CopyOnWriteArrayList<>();
      Film[] film = new Film[1];
      film[0] = new Film(data -> {
         sent.add(data);
         film[0].packet(new byte[]{1});
      });
      film[0].cam(Host.Cam.GAME);
      film[0].live(true);
      BufferedImage[] pictures = new BufferedImage[4];
      for (int i = 0; i < pictures.length; i++) {
         pictures[i] = world(i * 5);
      }

      long start = System.nanoTime();
      for (int i = 0; System.nanoTime() - start < 4_000_000_000L; i++) {
         film[0].picture(Host.Cam.GAME, pictures[i % pictures.length]);
         Thread.sleep(8L);
      }

      int count = sent.size();
      long all = sent.stream().mapToLong(d -> d.length).sum();
      BufferedImage last = Pictures.read(sent.getLast());
      System.out.println("call: " + count / 4.0 + " pictures a second, " + all / count + " bytes each, " + last.getWidth() + " x " + last.getHeight());
      assertTrue(sent.stream().allMatch(d -> d.length <= 28000), "the server drops bigger ones");
      assertTrue(count <= 4 * 32, "not more than 30 a second: " + count);
      assertEquals(540, last.getWidth());
   }

   @Test
   void theGameStaysSmoothWithAnExtraPicture() {
      double step = 1.0E9 / 60.0;
      double gap = 0.0;
      for (int i = 0; i < 60; i++) {
         gap = Shots.gap(gap, 30.0E6, step);
      }

      assertEquals(90.0E6, gap, 1.0, "one for every three frames");
      for (int i = 0; i < 120; i++) {
         gap = Shots.gap(gap, 10.0E6, step);
      }

      assertEquals(step, gap, 1.0);
   }
}
