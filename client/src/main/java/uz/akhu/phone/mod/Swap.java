package uz.akhu.phone.mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.TimeUnit;

/**
 * Puts the new version in the place of the old one. This is a small program of its own: it waits until the game is
 * closed, because Windows does not let go of a mod while the game runs.
 */
public final class Swap {
   private Swap() {
   }

   public static void main(String[] args) throws Exception {
      ProcessHandle game = ProcessHandle.of(Long.parseLong(args[0])).orElse(null);
      if (game != null) {
         game.onExit().get(10L, TimeUnit.MINUTES);
      }

      for (int i = 0; i < 40; i++) {
         try {
            swap(Path.of(args[1]), Path.of(args[2]));
            return;
         } catch (IOException e) {
            Thread.sleep(500L);
         }
      }
   }

   /** Either the new version is in its place afterwards, or the old one still is. */
   static void swap(Path old, Path fresh) throws IOException {
      Path to = old.resolveSibling(fresh.getFileName().toString());
      Path half = old.resolveSibling(fresh.getFileName() + ".part");
      Path away = old.resolveSibling(old.getFileName() + ".old");
      Files.copy(fresh, half, StandardCopyOption.REPLACE_EXISTING);
      try {
         Files.move(old, away, StandardCopyOption.REPLACE_EXISTING);
         try {
            Files.move(half, to, StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException e) {
            Files.move(away, old);
            throw e;
         }
      } finally {
         Files.deleteIfExists(half);
      }

      Files.deleteIfExists(away);
   }
}
