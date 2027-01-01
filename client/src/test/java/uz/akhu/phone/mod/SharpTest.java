package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SharpTest {
   private static ByteBuffer game(int w, int h) {
      ByteBuffer data = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
      for (int i = 0; i < w * h; i++) {
         int v = 90 + (i % w / 6 * 7919 + i / w / 6 * 104729) % 26;
         data.putInt(i * 4, v << 16 | v << 8 | v);
      }

      return data;
   }

   @Test
   void theCameraIsAsSharpAsTheGame() {
      for (int[] s : new int[][]{{1920, 1080, 1920, 1080}, {607, 1080, 607, 1080}, {1215, 2160, 1080, 1920}, {3840, 2160, 1920, 1080}, {150, 270, 540, 960}}) {
         BufferedImage image = Shots.picture(game(s[0], s[1]), s[0], s[1], false);
         assertEquals(s[2] + "x" + s[3], image.getWidth() + "x" + image.getHeight());
      }

      BufferedImage call = Shots.picture(game(1920, 1080), 1920, 1080, true);
      assertEquals("960x540", call.getWidth() + "x" + call.getHeight());
      BufferedImage photo = Shots.photo(game(607, 1080), 607, 1080);
      assertEquals("1080x1920", photo.getWidth() + "x" + photo.getHeight());
   }

   @Test
   void onePictureIsReadyInTimeForSixtyASecond() {
      ByteBuffer data = game(1920, 1080);
      for (int i = 0; i < 40; i++) {
         Shots.picture(data, 1920, 1080, false);
      }

      // The best one: another program on a busy computer must not fail the build.
      double each = Double.MAX_VALUE;
      for (int i = 0; i < 40; i++) {
         long start = System.nanoTime();
         Shots.picture(data, 1920, 1080, false);
         each = Math.min(each, (System.nanoTime() - start) / 1e6);
      }

      System.out.println("1920 x 1080 from the game: " + each + " ms");
      assertTrue(each < 16.0, each + " ms");
   }

   @Test
   void theWebcamPrefersFullHd() {
      int best = SdlCamera.worse(1920, 1080, 60);
      assertTrue(best < SdlCamera.worse(1920, 1080, 30));
      assertTrue(SdlCamera.worse(1920, 1080, 30) < SdlCamera.worse(1280, 720, 60));
      assertTrue(SdlCamera.worse(1280, 720, 30) < SdlCamera.worse(1920, 1080, 5));
      BufferedImage wide = Pictures.phone(new byte[1920 * 1080 * 3], 1920, 1080, true);
      assertEquals("1920x1080", wide.getWidth() + "x" + wide.getHeight());
   }

   @Test
   void aSentPhotoFitsOldServers() throws Exception {
      BufferedImage image = Shots.photo(game(1080, 1920), 1080, 1920);
      BufferedImage sent = Pictures.read(App.sendable(Pictures.jpeg(image, 0.93F)));
      assertEquals("900x1600", sent.getWidth() + "x" + sent.getHeight());
   }

   @Test
   void aVideoIsSavedAndPlayedInOrder(@TempDir Path folder) throws Exception {
      Path file = folder.resolve("a.sharp");
      Sharp.Writer writer = new Sharp.Writer(folder.resolve("recording.sharp"));
      BufferedImage image = Shots.picture(game(1920, 1080), 1920, 1080, false);
      long start = System.nanoTime();
      for (int time = 0; time < 2000; time = (int)((System.nanoTime() - start) / 1000000L)) {
         writer.picture(image, time);
         Thread.sleep(16L);
      }

      assertTrue(writer.close(file));
      assertFalse(Files.exists(folder.resolve("recording.sharp")));
      List<Sharp.Part> parts = Sharp.index(file);
      System.out.println("sharp: " + parts.size() / 2 + " pictures a second on " + Runtime.getRuntime().availableProcessors() + " cores, " + Files.size(file) / parts.size() + " bytes each");
      assertTrue(parts.size() > 10);
      assertTrue(IntStream.range(1, parts.size()).allMatch(i -> parts.get(i - 1).time() <= parts.get(i).time()));
      List<BufferedImage> seen = new CopyOnWriteArrayList<>();
      Sharp.Player player = new Sharp.Player(file, System.currentTimeMillis(), seen::add);
      Thread.sleep(2500L);
      player.stop();
      System.out.println("sharp: played " + seen.size());
      assertTrue(seen.size() > 5);
      assertEquals(1920, seen.getLast().getWidth());
   }

   @Test
   void aDroppedVideoLeavesNothing(@TempDir Path folder) throws Exception {
      Sharp.Writer writer = new Sharp.Writer(folder.resolve("recording.sharp"));
      writer.picture(new BufferedImage(540, 960, BufferedImage.TYPE_INT_RGB), 0);
      assertFalse(writer.close(null));
      try (var left = Files.list(folder)) {
         assertEquals(0L, left.count());
      }
   }
}
