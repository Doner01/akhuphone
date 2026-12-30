package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.io.DataOutputStream;
import java.nio.file.*;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SurfaceAtlasTest {
   @TempDir Path folder;

   private SurfaceAtlas atlas() { return new SurfaceAtlas(folder, Runnable::run); }

   private List<Path> tiles() throws Exception {
      try (var all = Files.walk(folder)) { return all.filter(f -> f.toString().endsWith(".tile")).toList(); }
   }

   @Test void unknownPlacesStayClearAndWorldsStayApart() {
      SurfaceAtlas atlas = atlas();
      atlas.select("one|overworld");
      atlas.remember(0, 0, 0x123456);
      atlas.remember(-1, -1, 0xABCDEF);
      var image = atlas.image(-4, -4, 2, 8, 8);
      assertEquals(0xFF123456, image.getRGB(2, 2));
      assertEquals(0xFFABCDEF, image.getRGB(1, 1), "-1 is in the cell from -2");
      assertEquals(0, image.getRGB(3, 3), "never seen");
      atlas.select("one|the_end");
      assertFalse(atlas.seen(0, 0));
      atlas.select("one|overworld");
      assertTrue(atlas.seen(0, 0) && atlas.seen(-2, -2));
      assertFalse(atlas.seen(0, -2));
   }

   @Test void survivesARestartAndIgnoresPlacesOutsideTheWorld() throws Exception {
      SurfaceAtlas atlas = atlas();
      atlas.select("../../a|world");
      atlas.remember(50, 80, 0xFF0000);
      atlas.remember(-500, 9000, 0x00FF00);
      atlas.remember(Integer.MAX_VALUE, 0, 0xFF0000);
      atlas.flush();
      SurfaceAtlas again = atlas();
      again.select("../../a|world");
      assertTrue(again.seen(50, 80) && again.seen(-500, 9000));
      assertFalse(again.seen(Integer.MAX_VALUE, 0));
      assertEquals(2, tiles().size());
      assertTrue(tiles().stream().allMatch(f -> f.startsWith(folder)));
   }

   @Test void aDamagedFileCostsOnlyItsOwnPart() throws Exception {
      SurfaceAtlas atlas = atlas();
      atlas.select("a");
      atlas.remember(0, 0, 1);
      atlas.remember(5000, 5000, 1);
      atlas.flush();
      Path one = tiles().stream().filter(f -> f.getFileName().toString().equals("0_0.tile")).findFirst().orElseThrow();
      for (int kind = 0; kind < 3; kind++) {
         if (kind == 0) Files.write(one, new byte[]{1, 2, 3});
         else try (var out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(one)))) { out.writeInt(kind == 1 ? 7 : 0x414B3232); }
         SurfaceAtlas again = atlas();
         again.select("a");
         assertFalse(again.seen(0, 0));
         assertTrue(again.seen(5000, 5000));
      }
   }

   @Test void theMapDoesNotGrowForEver() throws Exception {
      SurfaceAtlas atlas = atlas();
      atlas.select("a");
      for (int i = 0; i < SurfaceAtlas.TILES + 20; i++) atlas.remember(i * 128, 0, 1);
      assertTrue(atlas.seen((SurfaceAtlas.TILES + 19) * 128, 0), "here");
      assertFalse(atlas.seen(0, 0), "farthest away");
      atlas.flush();
      assertEquals(SurfaceAtlas.TILES, tiles().size());
   }
}
