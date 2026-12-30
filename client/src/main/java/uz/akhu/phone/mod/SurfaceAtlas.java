package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The colours of the ground a player has been near, kept on this computer. One cell is two by two blocks, and a tile is
 * 64 by 64 cells with a file of its own, so saving writes only what changed. The game thread draws, the phone thread
 * looks, and only the disk thread touches files.
 */
final class SurfaceAtlas {
   private static final int MAGIC = 0x414B3232;
   private static final int SIDE = 64;
   /** 1024 tiles are 16 MB in memory and a square of 4096 blocks. */
   static final int TILES = 1024;
   private static final int WORLDS = 16;
   private static final int FARTHEST = 30_000_000;
   private final Path folder;
   private final Executor disk;
   private volatile World world;

   private static final class World {
      final String name;
      final Path folder;
      final Map<Long, int[]> tiles = new ConcurrentHashMap<>();
      final Set<Long> changed = ConcurrentHashMap.newKeySet();

      World(String name, Path folder) {
         this.name = name;
         this.folder = folder;
      }
   }

   SurfaceAtlas(Path folder, Executor disk) {
      this.folder = folder;
      this.disk = disk;
   }

   /** Changes to the map of another world. What is saved of it appears as soon as it is read. */
   void select(String name) {
      World before = this.world;
      if (before == null || !before.name.equals(name)) {
         this.flush();
         World next = new World(name, this.folder.resolve(code(name)));
         this.world = next;
         this.disk.execute(() -> read(next));
      }
   }

   private static long key(int cx, int cz) {
      return (long)Math.floorDiv(cx, SIDE) << 32 | Math.floorDiv(cz, SIDE) & 0xFFFFFFFFL;
   }

   private static int cell(int cx, int cz) {
      return Math.floorMod(cz, SIDE) * SIDE + Math.floorMod(cx, SIDE);
   }

   void remember(int x, int z, int rgb) {
      World in = this.world;
      if (in == null || Math.abs((long)x) > FARTHEST || Math.abs((long)z) > FARTHEST) {
         return;
      }

      int cx = Math.floorDiv(x, 2);
      int cz = Math.floorDiv(z, 2);
      long key = key(cx, cz);
      int[] tile = in.tiles.computeIfAbsent(key, k -> new int[SIDE * SIDE]);
      int colour = rgb | 0xFF000000;
      if (tile[cell(cx, cz)] != colour) {
         tile[cell(cx, cz)] = colour;
         in.changed.add(key);
         if (in.tiles.size() > TILES) {
            this.drop(in, key);
         }
      }
   }

   /** The tile farthest away makes room. */
   private void drop(World in, long here) {
      int x = (int)(here >> 32);
      int z = (int)here;
      in.tiles.keySet().stream().max(Comparator.comparingLong(k -> Math.abs((k >> 32) - x) + Math.abs((long)k.intValue() - z))).ifPresent(far -> {
         in.tiles.remove(far);
         in.changed.remove(far);
         this.disk.execute(() -> {
            try {
               Files.deleteIfExists(file(in, far));
            } catch (IOException e) {
               AkhuPhoneMod.LOG.debug("Map", e);
            }
         });
      });
   }

   boolean seen(int x, int z) {
      World in = this.world;
      int[] tile = in == null ? null : in.tiles.get(key(Math.floorDiv(x, 2), Math.floorDiv(z, 2)));
      return tile != null && tile[cell(Math.floorDiv(x, 2), Math.floorDiv(z, 2))] != 0;
   }

   /** A picture with x and z in its upper left corner and so many blocks in every pixel. Unknown places are clear. */
   BufferedImage image(int x, int z, int step, int w, int h) {
      BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      World in = this.world;
      if (in != null) {
         int[] row = new int[w];
         for (int j = 0; j < h; j++) {
            int cz = Math.floorDiv(z + j * step, 2);
            long last = 0L;
            int[] tile = null;
            for (int i = 0; i < w; i++) {
               int cx = Math.floorDiv(x + i * step, 2);
               long key = key(cx, cz);
               if (i == 0 || key != last) {
                  last = key;
                  tile = in.tiles.get(key);
               }

               row[i] = tile == null ? 0 : tile[cell(cx, cz)];
            }

            out.setRGB(0, j, w, 1, row, 0, w);
         }
      }

      return out;
   }

   /** Saves what has changed since the last time. */
   void flush() {
      World in = this.world;
      if (in != null && !in.changed.isEmpty()) {
         this.disk.execute(() -> {
            try {
               Files.createDirectories(in.folder);
               for (Long key : List.copyOf(in.changed)) {
                  in.changed.remove(key);
                  int[] tile = in.tiles.get(key);
                  if (tile != null) {
                     write(file(in, key), tile);
                  }
               }

               this.tidy();
            } catch (IOException e) {
               AkhuPhoneMod.LOG.warn("The map cannot be saved: {}", e.toString());
            }
         });
      }
   }

   private static Path file(World in, long key) {
      return in.folder.resolve((int)(key >> 32) + "_" + (int)key + ".tile");
   }

   private static void write(Path file, int[] tile) throws IOException {
      Path part = file.resolveSibling(file.getFileName() + ".part");
      ByteBuffer data = ByteBuffer.allocate(tile.length * 4);
      data.asIntBuffer().put(tile);
      try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(part)))) {
         out.writeInt(MAGIC);
         out.write(data.array());
      }

      Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
   }

   private static void read(World to) {
      if (Files.isDirectory(to.folder)) {
         try (Stream<Path> files = Files.list(to.folder)) {
            for (Path file : files.filter(f -> f.getFileName().toString().matches("-?\\d{1,7}_-?\\d{1,7}\\.tile")).limit(TILES).toList()) {
               try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(file)))) {
                  byte[] data = new byte[SIDE * SIDE * 4];
                  if (in.readInt() == MAGIC) {
                     in.readFully(data);
                     String[] at = file.getFileName().toString().replace(".tile", "").split("_");
                     int[] tile = new int[SIDE * SIDE];
                     ByteBuffer.wrap(data).asIntBuffer().get(tile);
                     // What was seen while this was read is newer.
                     to.tiles.merge((long)Integer.parseInt(at[0]) << 32 | Integer.parseInt(at[1]) & 0xFFFFFFFFL, tile, (now, old) -> {
                        for (int i = 0; i < now.length; i++) {
                           now[i] = now[i] == 0 ? old[i] : now[i];
                        }

                        return now;
                     });
                  }
               } catch (IOException e) {
                  AkhuPhoneMod.LOG.debug("A part of the map cannot be read", e);
               }
            }
         } catch (IOException e) {
            AkhuPhoneMod.LOG.warn("The map cannot be read: {}", e.toString());
         }
      }
   }

   /** A player can visit many servers. Only the newest maps stay. */
   private void tidy() throws IOException {
      List<Path> worlds;
      try (Stream<Path> all = Files.list(this.folder)) {
         worlds = all.filter(f -> f.getFileName().toString().matches("[0-9a-f]{64}")).sorted(Comparator.comparingLong((Path f) -> f.toFile().lastModified()).reversed()).toList();
      }

      for (Path old : worlds.subList(Math.min(WORLDS, worlds.size()), worlds.size())) {
         try (Stream<Path> files = Files.list(old)) {
            for (Path file : files.toList()) {
               Files.delete(file);
            }
         }

         Files.delete(old);
      }
   }

   private static String code(String name) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(name.getBytes(StandardCharsets.UTF_8)));
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }
}
