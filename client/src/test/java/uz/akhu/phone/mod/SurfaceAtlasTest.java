package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SurfaceAtlasTest {
   @TempDir Path folder;

   @Test void onlyRememberedSurfaceIsShownAndWorldsStaySeparate() throws Exception {
      SurfaceAtlas atlas = new SurfaceAtlas(folder);
      atlas.select("made-up-server|overworld");
      int unknown = atlas.image(0, 0).getRGB(64, 64);
      atlas.remember(0, 0, 0x12AB34);
      assertEquals(0xFF12AB34, atlas.image(0, 0).getRGB(64, 64));
      assertFalse(atlas.seen(2, 0));
      atlas.select("other-server|overworld");
      assertEquals(unknown, atlas.image(0, 0).getRGB(64, 64));
      atlas.select("made-up-server|overworld");
      assertTrue(atlas.seen(0, 0));
      assertFalse(atlas.seen(-1, -1));
      atlas.remember(-1, -1, 0xABCDEF);
      assertTrue(atlas.seen(-2, -2));
      assertFalse(atlas.seen(0, -2));
   }

   @Test void survivesRestartAndTreatsOutOfRangeAsUnknown() throws Exception {
      SurfaceAtlas atlas = new SurfaceAtlas(folder);
      atlas.select("../../synthetic|world");
      atlas.remember(50, 80, 0xFF0000);
      atlas.remember(Integer.MAX_VALUE, 0, 0xFF0000);
      atlas.flush();
      SurfaceAtlas reopened = new SurfaceAtlas(folder);
      reopened.select("../../synthetic|world");
      assertTrue(reopened.seen(50, 80));
      assertFalse(reopened.seen(Integer.MAX_VALUE, 0));
      try (var files = Files.list(folder)) {
         assertTrue(files.allMatch(p -> p.getFileName().toString().matches("[0-9a-f]{64}\\.map")));
      }
   }

   @Test void corruptCountsCannotAllocateUnboundedMemory() throws Exception {
      SurfaceAtlas atlas = new SurfaceAtlas(folder);
      atlas.select("synthetic");
      atlas.remember(0, 0, 0);
      atlas.flush();
      Path file;
      try (var files = Files.list(folder)) { file = files.findFirst().orElseThrow(); }
      try (var out = new java.io.DataOutputStream(Files.newOutputStream(file))) {
         out.writeInt(0x414B3231);
         out.writeInt(Integer.MAX_VALUE);
      }
      SurfaceAtlas reopened = new SurfaceAtlas(folder);
      reopened.select("synthetic");
      assertFalse(reopened.seen(0, 0));
   }
}
