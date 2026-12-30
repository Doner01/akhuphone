package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import uz.akhu.phone.mod.ui.Host;

/**
 * Draws the ground around the player, as a map item of the game does: only the highest blocks, and only of chunks the
 * server has sent already. It asks the server for nothing and shows no caves and no ores.
 */
final class SurfaceSurvey {
   /** Cells of two by two blocks from the player to the edge. */
   private static final int REACH = 32;
   private static final int ACROSS = REACH * 2 + 1;
   private static final int EACH_TICK = 48;
   private final ExecutorService disk = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone map");
      t.setDaemon(true);
      return t;
   });
   private final SurfaceAtlas atlas;
   private volatile Host.MapView view = Host.MapView.EMPTY;
   private int tick;
   private int next;
   private boolean broken;

   SurfaceSurvey(Path folder) {
      this.atlas = new SurfaceAtlas(folder.resolve("map"), this.disk);
   }

   Host.MapView view() {
      return this.view;
   }

   BufferedImage terrain(int x, int z, int step, int w, int h) {
      return this.atlas.image(x, z, step, w, h);
   }

   private static String name(ResourceKey<Level> world) {
      return world.equals(Level.NETHER) ? "Nether" : (world.equals(Level.END) ? "The End" : "Overworld");
   }

   void tick(Minecraft game) {
      if (game.level == null || game.player == null) {
         this.view = Host.MapView.EMPTY;
         return;
      }

      try {
         String server = game.getCurrentServer() != null
            ? game.getCurrentServer().ip
            : (game.getSingleplayerServer() == null ? "local" : "local:" + game.getSingleplayerServer().getWorldData().getLevelName());
         this.atlas.select(server + "|" + game.level.dimension().identifier());
         BlockPos me = game.player.blockPosition();
         // Under a roof, as in the Nether, the highest block is only the roof.
         if (!game.level.dimensionType().hasCeiling()) {
            for (int i = 0; i < EACH_TICK; i++) {
               int cell = this.next++ * 1597 % (ACROSS * ACROSS);
               this.look(game.level, (Math.floorDiv(me.getX(), 2) + cell % ACROSS - REACH) * 2, (Math.floorDiv(me.getZ(), 2) + cell / ACROSS - REACH) * 2);
            }

            this.next %= ACROSS * ACROSS;
         }

         GlobalPos died = game.player.getLastDeathLocation().orElse(null);
         this.view = new Host.MapView(
            name(game.level.dimension()), me.getX(), me.getY(), me.getZ(), List.of(), false,
            died == null ? null : new Host.MapPoint(name(died.dimension()), died.pos().getX(), died.pos().getY(), died.pos().getZ())
         );
         if (++this.tick % 1200 == 0) {
            this.atlas.flush();
         }
      } catch (RuntimeException e) {
         // Once is enough, and without coordinates.
         if (!this.broken) {
            this.broken = true;
            AkhuPhoneMod.LOG.warn("The map cannot be drawn: {}", e.toString());
         }
      }
   }

   private static int height(Level level, int x, int z) {
      return level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
   }

   private void look(Level level, int x, int z) {
      if (level.hasChunk(x >> 4, z >> 4)) {
         int y = height(level, x, z);
         BlockPos at = new BlockPos(x, y, z);
         BlockState block = level.getBlockState(at);
         MapColor colour = block.getMapColor(level, at);
         for (int i = 0; i < 12 && colour == MapColor.NONE && at.getY() > level.getMinY(); i++) {
            at = at.below();
            block = level.getBlockState(at);
            colour = block.getMapColor(level, at);
         }

         if (colour != MapColor.NONE) {
            // Slopes are lighter on one side and darker on the other, so hills can be seen.
            double light = 0.86;
            if (block.getFluidState().isEmpty() && level.hasChunk(x >> 4, z - 2 >> 4)) {
               int north = height(level, x, z - 2);
               light = y > north ? 1.0 : (y < north ? 0.7 : 0.86);
            }

            int c = colour.col;
            this.atlas.remember(x, z, (int)((c >> 16 & 255) * light) << 16 | (int)((c >> 8 & 255) * light) << 8 | (int)((c & 255) * light));
         }
      }
   }

   void close() {
      this.atlas.flush();
      this.disk.shutdown();
      try {
         this.disk.awaitTermination(3L, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }
}
