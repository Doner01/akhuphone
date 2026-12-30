package uz.akhu.phone.mod;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import uz.akhu.phone.mod.ui.Host;

/** Runs on the client tick: only visible, already loaded topmost blocks are recorded. */
final class SurfaceSurvey {
   private final SurfaceAtlas atlas;
   private volatile Host.MapView view = new Host.MapView(null, "", 0, 0, List.of(), false, "");
   private int tick;
   private int column;
   private long nextWarning;

   SurfaceSurvey(Path folder) {
      this.atlas = new SurfaceAtlas(folder.resolve("surface"));
   }

   Host.MapView view() { return this.view; }

   void tick(Minecraft game) {
      if (game.level == null || game.player == null) {
         this.view = new Host.MapView(null, "", 0, 0, List.of(), false, "");
         return;
      }
      try {
         String server = game.getCurrentServer() == null
            ? (game.getSingleplayerServer() == null ? "local" : "local:" + game.getSingleplayerServer().getWorldData().getLevelName())
            : game.getCurrentServer().ip;
         String dimension = game.level.dimension().identifier().toString();
         this.atlas.select(server + "|" + dimension);
         int x = game.player.getBlockX(), z = game.player.getBlockZ();
         Vec3 eye = game.player.getEyePosition(), look = game.player.getLookAngle();
         // Sixteen raycasts per tick, never load or request chunks, never inspect below the surface.
         for (int n = 0; n < 16; n++) {
            int cell = (int)Math.floorMod((long)this.column++ * 1597, 65L * 65L);
            int bx = Math.floorDiv(x, 2) * 2 + (cell % 65 - 32) * 2;
            int bz = Math.floorDiv(z, 2) * 2 + (cell / 65 - 32) * 2;
            if (!game.level.hasChunk(bx >> 4, bz >> 4)) continue;
            int y = game.level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
            BlockPos top = new BlockPos(bx, y, bz);
            Vec3 aim = new Vec3(bx + 0.5, y + 1.02, bz + 0.5);
            Vec3 ray = aim.subtract(eye);
            double distance = ray.length();
            if (distance > 90 || distance > 3 && look.dot(ray.scale(1.0 / distance)) < 0.5) continue;
            var hit = game.level.clip(new ClipContext(eye, aim, ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, game.player));
            if (hit.getType() != HitResult.Type.MISS && !hit.getBlockPos().equals(top)) continue;
            if (game.level.getBlockState(top).isAir()) continue;
            int rgb = game.level.getBlockState(top).getMapColor(game.level, top).col;
            this.atlas.remember(bx, bz, rgb);
         }
         if (++this.tick % 20 == 0 || this.view.terrain() == null) {
            String name = game.level.dimension().equals(Level.NETHER) ? "Nether"
               : game.level.dimension().equals(Level.END) ? "The End" : "Overworld";
            this.view = new Host.MapView(this.atlas.image(x, z), name, x, z, List.of(), false, "");
         }
         if (this.tick % 1200 == 0) this.atlas.flush();
      } catch (java.io.IOException | RuntimeException e) {
         // Never include world names or coordinates in diagnostics/logs.
         if (System.currentTimeMillis() >= this.nextWarning) {
            AkhuPhoneMod.LOG.warn("Local surface map could not be updated");
            this.nextWarning = System.currentTimeMillis() + 60_000;
         }
      }
   }

   void close() {
      try { this.atlas.flush(); }
      catch (java.io.IOException e) { AkhuPhoneMod.LOG.warn("Local surface map could not be saved"); }
   }
}
