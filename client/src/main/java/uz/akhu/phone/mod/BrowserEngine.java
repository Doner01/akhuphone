package uz.akhu.phone.mod;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.tukaani.xz.XZInputStream;

/**
 * The Chromium of Rinku cannot play H.264 and AAC, which is most video of the web. This puts a build that can in its place,
 * before Rinku gets its own. Both speak the same stable interface of CEF, 15100.
 */
public final class BrowserEngine implements PreLaunchEntrypoint {
   /** The Chromium of Rinku 3.0.7. */
   private static final String COMMIT = "8ea7ae14ab176a7064134f9e0cc3e0d20e60619e";
   private static final String RINKU = "https://github.com/Keksuccino/jcef-rinku/releases/download/java-cef-" + COMMIT + "/";
   private static final String CODECS = "https://github.com/Devolutions/cef-distro/releases/download/v158.0.7-6/";
   private static final String OURS = "akhuphone.codecs";
   private static final String TRYING = "akhuphone.trying";
   private static final String PROVEN = "akhuphone.proven";

   /** A file that is known by its size and its sum. */
   record Part(String from, long size, String sum) {
   }

   record Engine(String platform, Part rinku, Part codecs) {
   }

   private static final List<Engine> ALL = List.of(
      new Engine(
         "windows_amd64",
         new Part(RINKU + "windows_amd64.tar.gz", 189005638L, "4dd4d1a88ae98a99a5b03c419d6cfb53d9d714de79786967aa18068eabcee0ba"),
         new Part(CODECS + "cef-158.0.7-windows-x64.tar.xz", 148136076L, "ca84419feecfe77e0b42c46ff8a92dd6b0ae836c4e956b95c54b41849ffa4e8c")
      ),
      new Engine(
         "linux_amd64",
         new Part(RINKU + "linux_amd64.tar.gz", 183543633L, "135ad8eba19d02529bcd2032a8ebb3ad013699185c4ea0a2f6e5b9ed9cb48cf7"),
         new Part(CODECS + "cef-158.0.7-linux-x64.tar.xz", 141716452L, "9e7bd3e16b26edf9df49c2e0c856fd3235015985c768a8e67cc43a7a0e405f09")
      )
   );

   /** Null on a computer without such a build. There Rinku gets its own one, without these videos. */
   static Engine here() {
      String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
      String cpu = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
      String name = (os.startsWith("windows") ? "windows" : os) + "_" + (cpu.equals("x86_64") ? "amd64" : cpu);
      return ALL.stream().filter(engine -> engine.platform.equals(name)).findFirst().orElse(null);
   }

   private static Path home(Path game, Engine engine) {
      return game.resolve("rinku-libraries").resolve("jcef-v1").resolve(engine.platform).resolve(COMMIT);
   }

   /** Runs before Rinku looks for its Chromium. One that stopped the game the last time is removed, and Rinku gets its own. */
   @Override
   public void onPreLaunch() {
      Engine engine = here();
      if (engine != null && FabricLoader.getInstance().isModLoaded("rinku")) {
         try {
            check(home(FabricLoader.getInstance().getGameDir(), engine));
         } catch (IOException | RuntimeException e) {
            AkhuPhoneMod.LOG.warn("The browser could not be checked", e);
         }
      }
   }

   static void check(Path home) throws IOException {
      if (!Files.exists(home.resolve(OURS)) || Files.exists(home.resolve(PROVEN))) {
         return;
      }

      if (Files.exists(home.resolve(TRYING))) {
         AkhuPhoneMod.LOG.warn("The browser with more videos did not work here, so the normal one comes back");
         Path old = home.resolveSibling(COMMIT + ".old");
         delete(old);
         Files.move(home, old, StandardCopyOption.ATOMIC_MOVE);
         delete(old);
      } else {
         Files.createFile(home.resolve(TRYING));
      }
   }

   /** The game runs with it, or a page was drawn and it stays for good. */
   static void works(Path game, boolean drawn) {
      Engine engine = here();
      if (engine != null && Files.exists(home(game, engine).resolve(OURS))) {
         try {
            if (drawn) {
               Files.write(home(game, engine).resolve(PROVEN), new byte[0]);
            }

            Files.deleteIfExists(home(game, engine).resolve(TRYING));
         } catch (IOException e) {
            AkhuPhoneMod.LOG.warn("The browser could not be marked as working", e);
         }
      }
   }

   static void get(Path game, Engine engine, IntConsumer percent) throws IOException, InterruptedException {
      Path home = home(game, engine);
      if (Files.exists(home.resolve(OURS))) {
         return;
      }

      Path work = game.resolve("rinku-libraries").resolve("akhuphone");
      delete(work);
      Path fresh = Files.createDirectories(work.resolve("fresh"));
      try (HttpClient web = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15L)).build()) {
         long all = engine.rinku.size + engine.codecs.size;
         Path file = work.resolve("download");
         download(web, engine.rinku, file, 0L, all, percent);
         try (InputStream in = new GzipCompressorInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            unpack(in, fresh, List.of(engine.platform + "/"));
         }

         download(web, engine.codecs, file, engine.rinku.size, all, percent);
         try (InputStream in = new XZInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            unpack(in, fresh, List.of("Release/", "Resources/"));
         }

         // As Rinku marks a Chromium that is complete.
         Files.writeString(fresh.resolve(".complete"), "rinku-jcef-v1\nplatform=" + engine.platform + "\ncommit=" + COMMIT + "\n");
         Files.write(fresh.resolve(OURS), new byte[0]);
         Files.createDirectories(home.getParent());
         if (Files.exists(home)) {
            Files.move(home, work.resolve("old"), StandardCopyOption.ATOMIC_MOVE);
         }

         Files.move(fresh, home, StandardCopyOption.ATOMIC_MOVE);
      } finally {
         delete(work);
      }
   }

   private static void download(HttpClient web, Part part, Path file, long before, long all, IntConsumer percent) throws IOException, InterruptedException {
      HttpResponse<InputStream> answer = web.send(
         HttpRequest.newBuilder(URI.create(part.from)).header("User-Agent", "Doner01/akhuphone").timeout(Duration.ofMinutes(1L)).build(), BodyHandlers.ofInputStream()
      );
      MessageDigest sum;
      try {
         sum = MessageDigest.getInstance("SHA-256");
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }

      long size = 0L;
      try (InputStream in = new DigestInputStream(answer.body(), sum); OutputStream out = Files.newOutputStream(file)) {
         byte[] some = new byte[65536];
         for (int n; size <= part.size && (n = in.read(some)) > 0; size += n) {
            out.write(some, 0, n);
            percent.accept((int)((before + size) * 100L / all));
         }
      }

      if (answer.statusCode() != 200 || !part.sum.equals(HexFormat.of().formatHex(sum.digest()))) {
         throw new IOException("The download of " + part.from + " is damaged");
      }
   }

   /** Only what is below one of these folders, without the folder itself. */
   static void unpack(InputStream from, Path to, List<String> folders) throws IOException {
      TarArchiveInputStream tar = new TarArchiveInputStream(from);
      for (TarArchiveEntry entry; (entry = tar.getNextEntry()) != null; ) {
         String name = entry.getName();
         for (String folder : folders) {
            int at = name.startsWith(folder) ? 0 : name.indexOf("/" + folder) + 1;
            if (!entry.isFile() || at == 0 && !name.startsWith(folder)) {
               continue;
            }

            Path file = to.resolve(name.substring(at + folder.length())).normalize();
            if (!file.startsWith(to)) {
               throw new IOException("A file outside of the folder: " + name);
            }

            Files.createDirectories(file.getParent());
            Files.copy(tar, file, StandardCopyOption.REPLACE_EXISTING);
            if ((entry.getMode() & 64) != 0) {
               file.toFile().setExecutable(true);
            }

            break;
         }
      }
   }

   private static void delete(Path folder) throws IOException {
      if (Files.exists(folder)) {
         try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
               Files.delete(file);
            }
         }
      }
   }
}
