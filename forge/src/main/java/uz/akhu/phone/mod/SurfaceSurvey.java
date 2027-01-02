package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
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
   private String server = "";
   private Host.MapPoint died;

   SurfaceSurvey(Path folder) {
      this.atlas = new SurfaceAtlas(folder.resolve("map"), this.disk);
   }

   Host.MapView view() {
      return this.view;
   }

   BufferedImage terrain(int x, int z, int step, int w, int h) {
      return this.atlas.image(x, z, step, w, h);
   }

   private static String name(int world) {
      return world == -1 ? "Nether" : (world == 1 ? "The End" : "Overworld");
   }

   void tick(Minecraft game) {
      if (game.world == null || game.player == null) {
         this.view = Host.MapView.EMPTY;
         return;
      }

      try {
         String server = game.getCurrentServerData() != null
            ? game.getCurrentServerData().serverIP
            : (game.getIntegratedServer() == null ? "local" : "local:" + game.getIntegratedServer().getFolderName());
         int world = game.player.dimension;
         this.atlas.select(server + "|" + world);
         BlockPos me = new BlockPos(game.player);
         // Under a roof, as in the Nether, the highest block is only the roof.
         if (!game.world.provider.isNether()) {
            for (int i = 0; i < EACH_TICK; i++) {
               int cell = this.next++ * 1597 % (ACROSS * ACROSS);
               this.look(game.world, (Math.floorDiv(me.getX(), 2) + cell % ACROSS - REACH) * 2, (Math.floorDiv(me.getZ(), 2) + cell / ACROSS - REACH) * 2);
            }

            this.next %= ACROSS * ACROSS;
         }

         // The server does not tell a 1.12.2 game where the player died, so the mod remembers it until the game closes.
         if (!server.equals(this.server)) {
            this.server = server;
            this.died = null;
         }

         if (game.player.getHealth() <= 0.0F) {
            this.died = new Host.MapPoint(name(world), me.getX(), me.getY(), me.getZ());
         }

         this.view = new Host.MapView(name(world), me.getX(), me.getY(), me.getZ(), List.of(), false, this.died);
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

   private static int height(World level, int x, int z) {
      return level.getHeight(x, z) - 1;
   }

   private void look(World level, int x, int z) {
      if (level.getChunkProvider().getLoadedChunk(x >> 4, z >> 4) != null) {
         int y = height(level, x, z);
         BlockPos at = new BlockPos(x, y, z);
         IBlockState block = level.getBlockState(at);
         MapColor colour = block.getMapColor(level, at);
         for (int i = 0; i < 12 && colour == MapColor.AIR && at.getY() > 0; i++) {
            at = at.down();
            block = level.getBlockState(at);
            colour = block.getMapColor(level, at);
         }

         if (colour != MapColor.AIR) {
            // Slopes are lighter on one side and darker on the other, so hills can be seen.
            double light = 0.86;
            if (!block.getMaterial().isLiquid() && level.getChunkProvider().getLoadedChunk(x >> 4, z - 2 >> 4) != null) {
               int north = height(level, x, z - 2);
               light = y > north ? 1.0 : (y < north ? 0.7 : 0.86);
            }

            int c = colour.colorValue;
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
