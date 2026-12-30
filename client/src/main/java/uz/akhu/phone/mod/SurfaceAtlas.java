package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/** Local, bounded surface colours. There is deliberately no API for asking a server for terrain. */
final class SurfaceAtlas {
   static final int LIMIT = 131072;
   private static final int MAGIC = 0x414B3231;
   private final Path folder;
   private final LinkedHashMap<Long, Integer> pixels = new LinkedHashMap<>();
   private String context = "";
   private boolean dirty;

   SurfaceAtlas(Path folder) {
      this.folder = folder;
   }

   synchronized void select(String context) throws IOException {
      if (this.context.equals(context)) return;
      this.flush();
      this.context = context;
      this.pixels.clear();
      Path path = this.path();
      if (!Files.isRegularFile(path) || Files.size(path) > 8L + LIMIT * 12L) return;
      try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
         if (in.readInt() != MAGIC) return;
         int count = in.readInt();
         if (count < 0 || count > LIMIT) return;
         for (int i = 0; i < count; i++) this.pixels.put(in.readLong(), in.readInt() | 0xFF000000);
      } catch (IOException e) {
         this.pixels.clear();
         throw e;
      }
   }

   static long key(int x, int z) {
      return ((long)Math.floorDiv(x, 2) << 32) | (Math.floorDiv(z, 2) & 0xFFFFFFFFL);
   }

   synchronized void remember(int x, int z, int rgb) {
      if (Math.abs((long)x) > 30_000_000 || Math.abs((long)z) > 30_000_000) return;
      long key = key(x, z);
      int colour = rgb | 0xFF000000;
      Integer old = this.pixels.put(key, colour);
      this.dirty |= old == null || old != colour;
      while (this.pixels.size() > LIMIT) this.pixels.remove(this.pixels.keySet().iterator().next());
   }

   synchronized boolean seen(int x, int z) {
      return this.pixels.containsKey(key(x, z));
   }

   synchronized BufferedImage image(int x, int z) {
      BufferedImage result = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
      int centerX = Math.floorDiv(x, 2), centerZ = Math.floorDiv(z, 2);
      for (int dz = 0; dz < 128; dz++) {
         for (int dx = 0; dx < 128; dx++) {
            long key = ((long)(centerX + dx - 64) << 32) | ((centerZ + dz - 64) & 0xFFFFFFFFL);
            int unknown = ((dx / 8 + dz / 8) & 1) == 0 ? 0xFF353B43 : 0xFF3C434B;
            result.setRGB(dx, dz, this.pixels.getOrDefault(key, unknown));
         }
      }
      return result;
   }

   synchronized void flush() throws IOException {
      if (!this.dirty || this.context.isEmpty()) return;
      Files.createDirectories(this.folder);
      Path target = this.path(), temporary = target.resolveSibling(target.getFileName() + ".tmp");
      try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temporary))) {
         out.writeInt(MAGIC);
         out.writeInt(this.pixels.size());
         for (Map.Entry<Long, Integer> entry : this.pixels.entrySet()) {
            out.writeLong(entry.getKey());
            out.writeInt(entry.getValue());
         }
      }
      try {
         Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (java.nio.file.AtomicMoveNotSupportedException e) {
         Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
      }
      this.dirty = false;
      // A player can visit many servers: retain at most 32 world files (under 49 MiB).
      try (var paths = Files.list(this.folder)) {
         var files = paths.filter(p -> p.getFileName().toString().matches("[0-9a-f]{64}\\.map"))
            .sorted(java.util.Comparator.comparingLong(SurfaceAtlas::modified).reversed()).toList();
         for (int i = 32; i < files.size(); i++) Files.deleteIfExists(files.get(i));
      }
   }

   private static long modified(Path path) {
      try { return Files.getLastModifiedTime(path).toMillis(); }
      catch (IOException e) { return 0; }
   }

   private Path path() {
      try {
         String id = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(this.context.getBytes(StandardCharsets.UTF_8)));
         return this.folder.resolve(id + ".map");
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }
}
