package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The same video as a clip, but as sharp as the camera sees it and with up to 60 pictures a second. It is far too big
 * to send, so it stays on the computer of the player. The file is a row of: time, size, JPEG.
 */
final class Sharp {
   private static final double EVERY = 1000.0 / 60.0;
   /** What one picture may take: 15 seconds stay near 100 MB. */
   private static final double EACH = 115000.0;
   private static final int THREADS = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 2, 6);
   /** Pictures on their way at once. Each takes up to 8 MB of memory. */
   private static final int AHEAD = THREADS + 2;

   private Sharp() {
   }

   private static ExecutorService workers(String name) {
      return Executors.newFixedThreadPool(THREADS, r -> {
         Thread t = new Thread(r, name);
         t.setDaemon(true);
         t.setPriority(3);
         return t;
      });
   }

   static final class Writer {
      private final Path file;
      private final DataOutputStream out;
      private final ExecutorService packers = workers("AkhuPhone sharp video");
      private double next;
      private int packing;
      private int count;
      private float quality = 0.6F;
      private boolean broken;

      Writer(Path file) throws IOException {
         this.file = file;
         Files.createDirectories(file.getParent());
         this.out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file), 1 << 18));
      }

      /** Never waits. A computer that cannot keep up gets fewer pictures. */
      synchronized void picture(BufferedImage image, int time) {
         if (time + 4.0 >= this.next && this.packing < AHEAD && !this.broken) {
            this.next = Math.max(this.next + EVERY, time - EVERY);
            this.packing++;
            this.packers.execute(() -> this.pack(image, time));
         }
      }

      private void pack(BufferedImage image, int time) {
         float how;
         synchronized (this) {
            how = this.quality;
         }

         byte[] data = null;
         try {
            data = Pictures.jpeg(image, how, false);
         } catch (IOException | RuntimeException e) {
            AkhuPhoneMod.LOG.debug("Sharp video", e);
         }

         synchronized (this) {
            this.packing--;
            if (data != null && !this.broken) {
               this.quality = Math.clamp(how * (float)Math.pow(EACH / data.length, 0.35), 0.3F, 0.92F);
               try {
                  this.out.writeInt(time);
                  this.out.writeInt(data.length);
                  this.out.write(data);
                  this.count++;
               } catch (IOException e) {
                  // A full disk, most likely. The small clip is still there.
                  this.broken = true;
                  AkhuPhoneMod.LOG.warn("The sharp video cannot be saved", e);
               }
            }
         }
      }

      /** Ends the file. Without a place to go, or without pictures, it is deleted. */
      boolean close(Path to) {
         this.packers.shutdown();
         boolean good = false;
         try {
            good = this.packers.awaitTermination(3L, TimeUnit.SECONDS);
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }

         synchronized (this) {
            good &= !this.broken && this.count > 0 && to != null;
            this.broken = true;
            try {
               this.out.close();
            } catch (IOException e) {
               good = false;
            }

            try {
               if (good) {
                  Files.move(this.file, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
               } else {
                  Files.deleteIfExists(this.file);
               }
            } catch (IOException e) {
               AkhuPhoneMod.LOG.warn("The sharp video cannot be saved", e);
               good = false;
            }

            return good;
         }
      }
   }

   record Part(int time, long at, int size) {
   }

   /** Where every picture is, by time: the packers finish in any order. */
   static List<Part> index(Path file) throws IOException {
      List<Part> parts = new ArrayList<>();
      long length = Files.size(file);
      long at = 0L;
      try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file), 64))) {
         while (at + 8L < length) {
            int time = in.readInt();
            int size = in.readInt();
            if (size < 1 || at + 8L + size > length) {
               break;
            }

            parts.add(new Part(time, at + 8L, size));
            in.skipNBytes(size);
            at += 8L + size;
         }
      }

      parts.sort(Comparator.comparingInt(Part::time));
      return parts;
   }

   /** Shows a sharp video, a few pictures ahead of the time. */
   static final class Player {
      private volatile boolean running = true;

      Player(Path file, long start, Consumer<BufferedImage> to) {
         Thread t = new Thread(() -> this.run(file, start, to), "AkhuPhone sharp player");
         t.setDaemon(true);
         t.start();
      }

      void stop() {
         this.running = false;
      }

      private void run(Path file, long start, Consumer<BufferedImage> to) {
         ExecutorService readers = workers("AkhuPhone sharp reader");
         // Opened this way, Windows lets the player delete the video while it plays.
         try (FileChannel in = FileChannel.open(file)) {
            List<Part> parts = index(file);
            ArrayDeque<Integer> times = new ArrayDeque<>();
            ArrayDeque<Future<BufferedImage>> ahead = new ArrayDeque<>();
            int next = 0;
            while (this.running && (next < parts.size() || !ahead.isEmpty())) {
               while (next < parts.size() && ahead.size() < AHEAD) {
                  Part part = parts.get(next++);
                  // What is late already is left out, unless nothing else would be on the screen.
                  if (ahead.isEmpty() || part.time() >= System.currentTimeMillis() - start) {
                     byte[] data = new byte[part.size()];
                     ByteBuffer bytes = ByteBuffer.wrap(data);
                     while (bytes.hasRemaining() && in.read(bytes, part.at() + bytes.position()) > 0) {
                     }

                     times.add(part.time());
                     ahead.add(readers.submit(() -> Pictures.read(data)));
                  }
               }

               BufferedImage image = ahead.poll().get();
               long wait = start + times.poll() - System.currentTimeMillis();
               if (wait > 0L) {
                  Thread.sleep(wait);
               }

               if (this.running && image != null) {
                  to.accept(image);
               }
            }
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         } catch (IOException | ExecutionException e) {
            AkhuPhoneMod.LOG.warn("The sharp video cannot be played", e);
         } finally {
            readers.shutdownNow();
         }
      }
   }
}
