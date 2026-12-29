package uz.akhu.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.ChunkSnapshot;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.profile.PlayerTextures.SkinModel;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class Camera {
   private static final int FAR = 60;
   private static final int WATER = 16777216;
   private static final int PLANKS = 33554432;
   private static final int BRICKS = 67108864;
   private static final int GRASS = 134217728;
   private static final int ORE = 268435456;
   private static final double PIXEL = 0.05859375;
   private static final Camera.Part[] PARTS = new Camera.Part[]{
      new Camera.Part(-4, 24, -4, 8, 8, 8, 0, 0, 32, 0),
      new Camera.Part(-4, 12, -2, 8, 12, 4, 16, 16, 16, 32),
      new Camera.Part(-8, 12, -2, 4, 12, 4, 40, 16, 40, 32),
      new Camera.Part(4, 12, -2, 4, 12, 4, 32, 48, 48, 48),
      new Camera.Part(-4, 0, -2, 4, 12, 4, 0, 16, 0, 32),
      new Camera.Part(0, 0, -2, 4, 12, 4, 16, 48, 0, 48)
   };
   private static final Camera.Part[] SLIM = new Camera.Part[]{
      PARTS[0], PARTS[1], new Camera.Part(-7, 12, -2, 3, 12, 4, 40, 16, 40, 32), new Camera.Part(4, 12, -2, 3, 12, 4, 32, 48, 48, 48), PARTS[4], PARTS[5]
   };
   private final Map<UUID, Map<Long, Camera.Chunk>> worlds = new ConcurrentHashMap<>();
   private final int[] colors = new int[Material.values().length];
   private final int[] ores = new int[this.colors.length];
   private final Skins skins;
   private int now;
   private int budget;

   Camera(Skins var1) {
      this.skins = var1;

      for (Material var5 : Material.values()) {
         if (!var5.isLegacy() && var5.isBlock() && !var5.isAir()) {
            this.colors[var5.ordinal()] = this.look(var5);
         }
      }
   }

   private int look(Material var1) {
      String var2 = var1.name();
      if (var1 == Material.WATER) {
         return 20932312;
      } else if (var1 == Material.LAVA) {
         return 15757336;
      } else if ((var1.isSolid() || var1 == Material.SNOW)
         && !var2.contains("GLASS")
         && !var2.endsWith("SIGN")
         && !var2.endsWith("BANNER")
         && !var2.endsWith("PRESSURE_PLATE")
         && !var2.endsWith("BARS")
         && !var2.endsWith("CHAIN")
         && var1 != Material.BARRIER) {
         int var3 = var1.createBlockData().getMapColor().asRGB() & 16777215;
         if (var3 == 0) {
            return 0;
         } else if (var1 == Material.GRASS_BLOCK) {
            return 134217728 | var3;
         } else if (var2.endsWith("_ORE")) {
            this.ores[var1.ordinal()] = var2.contains("DIAMOND")
               ? 6155488
               : (
                  var2.contains("EMERALD")
                     ? 3134823
                     : (
                        var2.contains("GOLD")
                           ? 16571467
                           : (
                              var2.contains("REDSTONE")
                                 ? 14686232
                                 : (
                                    var2.contains("LAPIS")
                                       ? 2971080
                                       : (
                                          var2.contains("COAL")
                                             ? 2763306
                                             : (var2.contains("COPPER") ? 14186576 : (var2.contains("QUARTZ") ? 15591132 : 14200723))
                                       )
                                 )
                           )
                     )
               );
            return 268435456 | var3;
         } else if (!var2.contains("PLANKS") && !var2.contains("CHEST") && !var2.contains("BARREL")) {
            return !var2.contains("BRICK") && !var2.contains("COBBLE") && !var2.contains("TILES") ? var3 : 67108864 | var3;
         } else {
            return 33554432 | var3;
         }
      } else {
         return 0;
      }
   }

   void tick() {
      this.now++;
      this.budget = 6;
      if (this.now % 200 == 0) {
         this.worlds.values().forEach(var1 -> var1.values().removeIf(var1x -> this.now - var1x.taken > 400));
         this.worlds.values().removeIf(Map::isEmpty);
      }
   }

   Camera.View aim(Player var1, boolean var2) {
      Location var3 = var1.getEyeLocation();
      World var4 = var1.getWorld();
      double var5 = Math.toRadians(var3.getYaw());
      double var7 = Math.toRadians(var3.getPitch());
      if (var2) {
         var7 = Math.clamp(var7, -0.6, 0.6);
         Vector var9 = new Vector(-Math.sin(var5 + 0.18) * Math.cos(var7), -Math.sin(var7), Math.cos(var5 + 0.18) * Math.cos(var7));
         RayTraceResult var10 = var4.rayTraceBlocks(var3, var9, 1.6, FluidCollisionMode.NEVER, true);
         double var11 = var10 == null ? 1.5 : Math.max(0.55, var10.getHitPosition().distance(var3.toVector()) - 0.12);
         var3.add(var9.multiply(var11)).subtract(0.0, 0.12 * var11, 0.0);
         var5 += 3.3215926535897933;
         var7 = -var7;
      }

      Map var19 = this.worlds.computeIfAbsent(var4.getUID(), var0 -> new ConcurrentHashMap<>());
      this.copy(var4, var19, var3, var5);
      ArrayList var20 = new ArrayList();

      for (LivingEntity var12 : var4.getNearbyLivingEntities(var3, 40.0, 24.0)) {
         if (!var12.isInvisible()
            && (var2 || !var12.equals(var1))
            && !(var12 instanceof Player var13 && (var13.getGameMode() == GameMode.SPECTATOR || !var1.canSee(var13)))) {
            Location var24 = var12.getLocation();
            EntityEquipment var14 = var12.getEquipment();
            int[] var15 = var12 instanceof Player && var14 != null
               ? new int[]{metal(var14.getHelmet()), metal(var14.getChestplate()), metal(var14.getLeggings()), metal(var14.getBoots())}
               : new int[4];
            var20.add(
               new Camera.Model(
                  var24.getX(),
                  var24.getY(),
                  var24.getZ(),
                  Math.toRadians(var12.getBodyYaw()),
                  Math.toRadians(var24.getYaw()),
                  Math.toRadians(var24.getPitch()),
                  var12 instanceof Player var16 ? this.skins.of(var16) : null,
                  var12 instanceof Player var27 && var27.getPlayerProfile().getTextures().getSkinModel() == SkinModel.SLIM ? SLIM : PARTS,
                  var15,
                  var12.getBoundingBox(),
                  hue(var12)
               )
            );
         }
      }

      Environment var22 = var4.getEnvironment();
      boolean var23 = var22 == Environment.NORMAL;
      boolean var25 = var23 && var4.hasStorm();
      double var26 = !var23 ? 0.55 : Math.clamp(0.5 + Math.cos((var4.getTime() - 6000L) / 12000.0 * Math.PI) * 1.3, 0.16, 1.0) * (var25 ? 0.75 : 1.0);
      int var28 = var22 == Environment.NETHER
         ? 3803656
         : (var22 == Environment.THE_END ? 1314844 : Canvas.mix(526872, var25 ? 7042176 : 6067440, (int)(var26 * 255.0)));
      int var17 = var22 == Environment.NETHER
         ? 5904400
         : (var22 == Environment.THE_END ? 2234924 : Canvas.mix(1053738, var25 ? 9147036 : 12375802, (int)(var26 * 255.0)));
      return new Camera.View(
         var4, var23, var19, var4.getMinHeight(), var4.getMaxHeight(), var3.getX(), var3.getY(), var3.getZ(), var5, var7, var20, var26, var28, var17
      );
   }

   boolean ready(Camera.View var1) {
      for (int[] var3 : wanted(var1.x, var1.z, var1.yaw)) {
         if (var1.world.isChunkLoaded(var3[0], var3[1]) && !var1.chunks.containsKey(id(var3[0], var3[1]))) {
            return false;
         }
      }

      return true;
   }

   private void copy(World var1, Map<Long, Camera.Chunk> var2, Location var3, double var4) {
      for (int[] var7 : wanted(var3.getX(), var3.getZ(), var4)) {
         if (this.budget == 0) {
            return;
         }

         Camera.Chunk var8 = (Camera.Chunk)var2.get(id(var7[0], var7[1]));
         if ((var8 == null || this.now - var8.taken > (var7[2] < 2 ? 20 : 100)) && var1.isChunkLoaded(var7[0], var7[1])) {
            this.budget--;
            var2.put(id(var7[0], var7[1]), new Camera.Chunk(var1.getChunkAt(var7[0], var7[1]).getChunkSnapshot(false, false, false, true), this.now));
         }
      }
   }

   private static List<int[]> wanted(double var0, double var2, double var4) {
      ArrayList var6 = new ArrayList();
      int var7 = (int)Math.floor(var0) >> 4;
      int var8 = (int)Math.floor(var2) >> 4;

      for (int var9 = 0; var9 <= 4; var9++) {
         for (int var10 = -var9; var10 <= var9; var10++) {
            for (int var11 = -var9; var11 <= var9; var11++) {
               double var12 = var10 * -Math.sin(var4) + var11 * Math.cos(var4);
               if (Math.max(Math.abs(var10), Math.abs(var11)) == var9 && (var9 < 2 || var12 > 0.6 * Math.hypot(var10, var11))) {
                  var6.add(new int[]{var7 + var10, var8 + var11, var9});
               }
            }
         }
      }

      return var6;
   }

   private static long id(int var0, int var1) {
      return (long)var0 << 32 | var1 & 4294967295L;
   }

   private static int metal(ItemStack var0) {
      String var1 = var0 == null ? "" : var0.getType().name();
      return var1.startsWith("DIAMOND")
         ? 4185300
         : (
            var1.startsWith("NETHERITE")
               ? 4866632
               : (
                  var1.startsWith("IRON")
                     ? 13948116
                     : (
                        var1.startsWith("GOLDEN")
                           ? 16242754
                           : (
                              var1.startsWith("LEATHER")
                                 ? 10181173
                                 : (var1.startsWith("CHAINMAIL") ? 9211024 : (var1.startsWith("COPPER") ? 13662805 : (var1.startsWith("TURTLE") ? 4169797 : 0)))
                           )
                     )
               )
         );
   }

   private static int hue(LivingEntity var0) {
      return switch (var0.getType()) {
         case ZOMBIE, HUSK, ZOMBIE_VILLAGER, DROWNED -> 5016134;
         case CREEPER -> 5226570;
         case SKELETON, STRAY, SHEEP, IRON_GOLEM -> 14078666;
         case SPIDER, ENDERMAN, WITHER_SKELETON -> 1841184;
         case COW, HORSE, VILLAGER, WANDERING_TRADER -> 8016440;
         case PIG, PIGLIN, ZOMBIFIED_PIGLIN, HOGLIN -> 15704218;
         case CHICKEN, WOLF, GHAST -> 15790320;
         case BLAZE, BEE -> 16105778;
         default -> 10521720;
      };
   }

   int[] render(Camera.View var1, int var2, int var3, boolean var4) {
      int[] var5 = new int[var2 * var3];
      double var6 = Math.sin(var1.yaw);
      double var8 = Math.cos(var1.yaw);
      double var10 = Math.sin(var1.pitch);
      double var12 = Math.cos(var1.pitch);
      double var14 = Math.tan(Math.toRadians(36.0)) / (var3 / 2.0);
      int var16 = var4 ? 4 : 1;

      for (int var17 = 0; var17 < var5.length; var17++) {
         int var18 = 0;
         int var19 = 0;
         int var20 = 0;

         for (int var21 = 0; var21 < var16; var21++) {
            double var22 = (var17 % var2 + (var4 ? 0.25 + (var21 & 1) * 0.5 : 0.5) - var2 / 2.0) * var14;
            double var24 = (var3 / 2.0 - var17 / var2 - (var4 ? 0.25 + (var21 >> 1) * 0.5 : 0.5)) * var14;
            double var26 = -var6 * var12 - var8 * var22 - var6 * var10 * var24;
            double var28 = -var10 + var12 * var24;
            double var30 = var8 * var12 - var6 * var22 + var8 * var10 * var24;
            double var32 = Math.sqrt(var26 * var26 + var28 * var28 + var30 * var30);
            int var34 = this.ray(var1, var26 / var32, var28 / var32, var30 / var32);
            var18 += var34 >> 16 & 0xFF;
            var19 += var34 >> 8 & 0xFF;
            var20 += var34 & 0xFF;
         }

         var5[var17] = var18 / var16 << 16 | var19 / var16 << 8 | var20 / var16;
      }

      return Canvas.dither(var5, var2);
   }

   private int ray(Camera.View var1, double var2, double var4, double var6) {
      int var8 = Canvas.mix(var1.skyLow, var1.skyTop, (int)(Math.clamp(var4 * 1.6, 0.0, 1.0) * 255.0));
      int var9 = var8;
      double var10 = 60.0;

      for (Camera.Model var13 : var1.models) {
         double[] var14 = var13.skin == null ? this.box(var1, var13, var2, var4, var6, var10) : this.person(var1, var13, var2, var4, var6, var10);
         if (var14 != null) {
            var10 = var14[0];
            var9 = (int)var14[1];
         }
      }

      int var43 = (int)Math.floor(var1.x);
      int var44 = (int)Math.floor(var1.y);
      int var45 = (int)Math.floor(var1.z);
      int var15 = var2 > 0.0 ? 1 : -1;
      int var16 = var4 > 0.0 ? 1 : -1;
      int var17 = var6 > 0.0 ? 1 : -1;
      double var18 = var2 == 0.0 ? 1.0E9 : ((var2 > 0.0 ? var43 + 1 : var43) - var1.x) / var2;
      double var20 = var4 == 0.0 ? 1.0E9 : ((var4 > 0.0 ? var44 + 1 : var44) - var1.y) / var4;
      double var22 = var6 == 0.0 ? 1.0E9 : ((var6 > 0.0 ? var45 + 1 : var45) - var1.z) / var6;
      double var24 = var2 == 0.0 ? 1.0E9 : Math.abs(1.0 / var2);
      double var26 = var4 == 0.0 ? 1.0E9 : Math.abs(1.0 / var4);
      double var28 = var6 == 0.0 ? 1.0E9 : Math.abs(1.0 / var6);
      double var30 = -1.0;
      double var32 = 0.0;
      byte var34 = 1;
      ChunkSnapshot var35 = null;
      int var36 = Integer.MIN_VALUE;
      int var37 = 0;

      while (var32 < var10 && (var44 >= var1.low || !(var4 < 0.0)) && (var44 < var1.high || !(var4 > 0.0))) {
         if (var44 >= var1.low && var44 < var1.high) {
            if (var43 >> 4 != var36 || var45 >> 4 != var37) {
               var36 = var43 >> 4;
               var37 = var45 >> 4;
               Camera.Chunk var38 = var1.chunks.get(id(var36, var37));
               var35 = var38 == null ? null : var38.blocks;
            }

            int var46 = var35 == null ? -1 : var35.getBlockType(var43 & 15, var44, var45 & 15).ordinal();
            int var39 = var46 < 0 ? 0 : this.colors[var46];
            if ((var39 & 16777216) != 0) {
               var30 = var30 < 0.0 ? var32 : var30;
            } else if (var39 != 0 && var32 > 0.0) {
               double var40 = this.light(var1, var43 - (var34 == 0 ? var15 : 0), var44 - (var34 == 1 ? var16 : 0), var45 - (var34 == 2 ? var17 : 0))
                  * (var34 == 1 ? (var16 < 0 ? 1.0 : 0.55) : (var34 == 0 ? 0.68 : 0.84));
               int var42 = Canvas.mix(
                  0, this.texture(var46, var39, var34, var1.x + var2 * var32, var1.y + var4 * var32, var1.z + var6 * var32, var32), (int)(255.0 * var40)
               );
               var9 = Canvas.mix(var42, var8, (int)(255.0 * Math.clamp((var32 - 36.0) / 24.0, 0.0, 1.0)));
               var10 = var32;
               break;
            }
         }

         if (var18 < var20 && var18 < var22) {
            var43 += var15;
            var32 = var18;
            var18 += var24;
            var34 = 0;
         } else if (var20 < var22) {
            var44 += var16;
            var32 = var20;
            var20 += var26;
            var34 = 1;
         } else {
            var45 += var17;
            var32 = var22;
            var22 += var28;
            var34 = 2;
         }
      }

      if (var30 >= 0.0 && var30 < var10) {
         int var47 = Canvas.mix(0, 3168456, (int)(255.0 * Math.max(0.25, var1.day)));
         var9 = Canvas.mix(var9, var47, (int)Math.min(225.0, 130.0 + (var10 - var30) * 12.0));
      }

      return var9;
   }

   private int texture(int var1, int var2, int var3, double var4, double var6, double var8, double var10) {
      int var12 = (int)Math.floor((var3 == 0 ? var8 : var4) * 16.0) & 15;
      int var13 = 15 - ((int)Math.floor((var3 == 1 ? var8 : var6) * 16.0) & 15);
      int var14 = var2 & 16777215;
      int var15 = (var12 * 73 ^ var13 * 151 ^ var1 * 31 ^ var12 * var13 * 7) * 73244475 >>> 24;
      double var16 = 0.9 + var15 / 255.0 * 0.16;
      if ((var2 & 134217728) != 0 && var3 != 1) {
         var14 = var13 < 3 + (var15 & 1) ? var14 : 8806467;
      } else if ((var2 & 268435456) != 0 && ((var12 >> 1) * 5 + (var13 >> 1) * 3 + (var12 >> 2) * (var13 >> 2)) % 7 < 2) {
         var14 = this.ores[var1];
      } else if ((var2 & 33554432) != 0 && (var13 & 3) == 3 || (var2 & 67108864) != 0 && ((var13 & 7) == 7 || (var12 + (var13 >> 3) * 8 & 15) == 15)) {
         var16 = 0.68;
      }

      var16 += (0.97 - var16) * Math.clamp((var10 - 8.0) / 16.0, 0.0, 1.0);
      return Canvas.mix(0, var14, (int)(Math.min(1.0, var16) * 255.0));
   }

   private double light(Camera.View var1, int var2, int var3, int var4) {
      Camera.Chunk var5 = var1.chunks.get(id(var2 >> 4, var4 >> 4));
      if (var5 != null && var3 >= var1.low && var3 < var1.high) {
         double var6 = var5.blocks.getBlockSkyLight(var2 & 15, var3, var4 & 15) / 15.0 * var1.day;
         double var8 = var5.blocks.getBlockEmittedLight(var2 & 15, var3, var4 & 15) / 15.0;
         double var10 = var1.normal ? 0.13 : 0.45;
         return var10 + (1.0 - var10) * Math.pow(Math.max(var6, var8), 1.25);
      } else {
         return Math.max(0.25, var1.day);
      }
   }

   private static double[] slab(
      double var0,
      double var2,
      double var4,
      double var6,
      double var8,
      double var10,
      double var12,
      double var14,
      double var16,
      double var18,
      double var20,
      double var22
   ) {
      double var24 = Math.min((var12 - var0) / var6, (var18 - var0) / var6);
      double var26 = Math.min((var14 - var2) / var8, (var20 - var2) / var8);
      double var28 = Math.min((var16 - var4) / var10, (var22 - var4) / var10);
      double var30 = Math.max(var24, Math.max(var26, var28));
      double var32 = Math.min(
         Math.max((var12 - var0) / var6, (var18 - var0) / var6),
         Math.min(Math.max((var14 - var2) / var8, (var20 - var2) / var8), Math.max((var16 - var4) / var10, (var22 - var4) / var10))
      );
      return var30 > 0.0 && var30 <= var32 ? new double[]{var30, var30 == var24 ? 0.0 : (var30 == var26 ? 1.0 : 2.0)} : null;
   }

   private double[] box(Camera.View var1, Camera.Model var2, double var3, double var5, double var7, double var9) {
      BoundingBox var11 = var2.box;
      double[] var12 = slab(
         var1.x, var1.y, var1.z, var3, var5, var7, var11.getMinX(), var11.getMinY(), var11.getMinZ(), var11.getMaxX(), var11.getMaxY(), var11.getMaxZ()
      );
      if (var12 != null && !(var12[0] >= var9)) {
         double var13 = (var1.y + var5 * var12[0] - var11.getMinY()) / var11.getHeight();
         double var15 = this.light(var1, (int)Math.floor(var2.x), (int)Math.floor(var2.y + 0.5), (int)Math.floor(var2.z))
            * (var12[1] == 1.0 ? 1.0 : (var12[1] == 0.0 ? 0.7 : 0.85))
            * (var13 > 0.72 ? 1.0 : 0.8);
         return new double[]{var12[0], Canvas.mix(0, var2.color, (int)(var15 * 255.0))};
      } else {
         return null;
      }
   }

   private double[] person(Camera.View var1, Camera.Model var2, double var3, double var5, double var7, double var9) {
      double var11 = var1.x - var2.x;
      double var13 = var1.y - var2.y;
      double var15 = var1.z - var2.z;
      double var17 = -(var11 * var3 + (var13 - 1.0) * var5 + var15 * var7);
      double var19 = var11 + var3 * var17;
      double var21 = var13 - 1.0 + var5 * var17;
      double var23 = var15 + var7 * var17;
      if (var19 * var19 + var21 * var21 + var23 * var23 > 1.7) {
         return null;
      } else {
         double[] var25 = null;

         for (int var26 = 0; var26 < var2.parts.length; var26++) {
            Camera.Part var27 = var2.parts[var26];
            double var28 = Math.sin(var26 == 0 ? var2.headYaw : var2.yaw);
            double var30 = Math.cos(var26 == 0 ? var2.headYaw : var2.yaw);
            double var32 = (var11 * var30 + var15 * var28) / 0.05859375;
            double var34 = var13 / 0.05859375;
            double var36 = (-var11 * var28 + var15 * var30) / 0.05859375;
            double var38 = var3 * var30 + var7 * var28;
            double var40 = var5;
            double var42 = -var3 * var28 + var7 * var30;
            if (var26 == 0) {
               double var44 = Math.sin(var2.pitch);
               double var46 = Math.cos(var2.pitch);
               double var48 = var34 - 24.0;
               var34 = 24.0 + var48 * var46 + var36 * var44;
               var36 = -var48 * var44 + var36 * var46;
               var40 = var5 * var46 + var42 * var44;
               var42 = -var5 * var44 + var42 * var46;
            }

            for (int var54 = 1; var54 >= 0; var54--) {
               double var45 = var54 * 0.45;
               double[] var47 = slab(
                  var32,
                  var34,
                  var36,
                  var38,
                  var40,
                  var42,
                  var27.x - var45,
                  var27.y - var45,
                  var27.z - var45,
                  var27.x + var27.w + var45,
                  var27.y + var27.h + var45,
                  var27.z + var27.d + var45
               );
               if (var47 != null && !(var47[0] * 0.05859375 >= var9)) {
                  int var55 = Math.clamp((long)((int)Math.floor(var32 + var38 * var47[0] - var27.x)), 0, var27.w - 1);
                  int var49 = Math.clamp((long)((int)Math.floor(var27.y + var27.h - var34 - var40 * var47[0])), 0, var27.h - 1);
                  int var50 = Math.clamp((long)((int)Math.floor(var36 + var42 * var47[0] - var27.z)), 0, var27.d - 1);
                  int var51 = skin(
                     var2,
                     var27,
                     var26,
                     var54,
                     (int)var47[1],
                     var55,
                     var49,
                     var50,
                     var47[1] == 0.0 ? var38 > 0.0 : (var47[1] == 1.0 ? var40 < 0.0 : var42 < 0.0)
                  );
                  if (var51 != 0) {
                     double var52 = this.light(var1, (int)Math.floor(var2.x), (int)Math.floor(var2.y + 1.0), (int)Math.floor(var2.z))
                        * (var47[1] == 1.0 ? 1.0 : (var47[1] == 0.0 ? 0.72 : 0.92));
                     var9 = var47[0] * 0.05859375;
                     var25 = new double[]{var9, Canvas.mix(0, var51 & 16777215, (int)(255.0 * var52))};
                     break;
                  }
               }
            }
         }

         return var25;
      }
   }

   private static int skin(Camera.Model var0, Camera.Part var1, int var2, int var3, int var4, int var5, int var6, int var7, boolean var8) {
      if (var3 == 1) {
         boolean var9 = var4 == 2 && var8 && var6 > 2 && var5 > 0 && var5 < 7;
         int var10 = var2 != 0
            ? (
               var2 == 1
                  ? (var0.armour[1] != 0 ? var0.armour[1] : (var6 > 9 ? var0.armour[2] : 0))
                  : (var2 < 4 ? (var6 < 8 ? var0.armour[1] : 0) : (var6 > 7 && var0.armour[3] != 0 ? var0.armour[3] : (var6 < 9 ? var0.armour[2] : 0)))
            )
            : ((var4 == 1 ? !var8 : var6 >= 5 || var9) ? 0 : var0.armour[0]);
         if (var10 != 0) {
            boolean var14 = var6 == 0 || (var5 + var6 + var7) % 5 == 0;
            return 0xFF000000 | Canvas.mix(var10, var14 ? 16777215 : 0, var14 ? 60 : (var5 * 3 + var6 * 5 + var7 * 7) % 4 * 12);
         }
      }

      int var12 = var4 == 1
         ? var1.d + (var8 ? 0 : var1.w) + var5
         : (var4 == 0 ? (var8 ? var7 : 2 * var1.d + var1.w - 1 - var7) : (var8 ? var1.d + var5 : 2 * var1.d + 2 * var1.w - 1 - var5));
      int var13 = var4 == 1 ? var7 : var1.d + var6;
      int var11 = var0.skin[((var3 == 1 ? var1.v2 : var1.v) + var13) * 64 + (var3 == 1 ? var1.u2 : var1.u) + var12];
      return var11 >>> 24 < 128 ? 0 : var11;
   }

   private record Chunk(ChunkSnapshot blocks, int taken) {
   }

   private record Model(
      double x, double y, double z, double yaw, double headYaw, double pitch, int[] skin, Camera.Part[] parts, int[] armour, BoundingBox box, int color
   ) {
   }

   private record Part(int x, int y, int z, int w, int h, int d, int u, int v, int u2, int v2) {
   }

   record View(
      World world,
      boolean normal,
      Map<Long, Camera.Chunk> chunks,
      int low,
      int high,
      double x,
      double y,
      double z,
      double yaw,
      double pitch,
      List<Camera.Model> models,
      double day,
      int skyTop,
      int skyLow
   ) {
   }
}
