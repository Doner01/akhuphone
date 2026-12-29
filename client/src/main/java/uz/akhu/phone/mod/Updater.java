package uz.akhu.phone.mod;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Looks for a new version among the releases on GitHub and gets it ready for the next start. */
final class Updater {
   static final URI NEWEST = URI.create("https://api.github.com/repos/Doner01/akhuphone/releases/latest");
   static final String FILES = "https://github.com/Doner01/akhuphone/releases/download/";
   private static final int BIGGEST = 40_000_000;
   private final URI newest;
   private final String files;
   private final Path folder;
   private final String version;
   /** Whether a mod for these versions of Minecraft runs here. */
   private final Predicate<String> fits;

   Updater(URI newest, String files, Path folder, String version, Predicate<String> fits) {
      this.newest = newest;
      this.files = files;
      this.folder = folder;
      this.version = version;
      this.fits = fits;
   }

   static boolean newer(String a, String b) {
      if (!a.matches("\\d{1,6}(\\.\\d{1,6}){1,3}") || !b.matches("\\d{1,6}(\\.\\d{1,6}){1,3}")) {
         return false;
      }

      String[] x = a.split("\\.");
      String[] y = b.split("\\.");
      for (int i = 0; i < Math.max(x.length, y.length); i++) {
         int n = Integer.compare(i < x.length ? Integer.parseInt(x[i]) : 0, i < y.length ? Integer.parseInt(y[i]) : 0);
         if (n != 0) {
            return n > 0;
         }
      }

      return false;
   }

   /** Downloads the newest version if it is newer than this one. Returns its file, or null when there is nothing to do. */
   Path get() throws IOException, InterruptedException {
      Files.createDirectories(this.folder);
      try (Stream<Path> old = Files.list(this.folder)) {
         for (Path file : old.filter(f -> f.toString().endsWith(".jar")).toList()) {
            Files.deleteIfExists(file);
         }
      }

      try (HttpClient web = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15L)).build()) {
         HttpResponse<String> answer = web.send(this.ask(this.newest), BodyHandlers.ofString());
         if (answer.statusCode() != 200) {
            return null;
         }

         JsonObject release = JsonParser.parseString(answer.body()).getAsJsonObject();
         String tag = release.get("tag_name").getAsString().replaceFirst("^v", "");
         if (!newer(tag, this.version)) {
            return null;
         }

         String name = "AkhuPhone-mod-" + tag + ".jar";
         for (JsonElement element : release.getAsJsonArray("assets")) {
            JsonObject asset = element.getAsJsonObject();
            if (asset.get("name").getAsString().equals(name)) {
               String from = asset.get("browser_download_url").getAsString();
               String sum = asset.has("digest") && !asset.get("digest").isJsonNull() ? asset.get("digest").getAsString() : "";
               if (!from.startsWith(this.files) || !sum.startsWith("sha256:") || asset.get("size").getAsLong() > BIGGEST) {
                  return null;
               }

               HttpResponse<byte[]> data = web.send(this.ask(URI.create(from)), BodyHandlers.ofByteArray());
               if (data.statusCode() != 200 || !sum.equals("sha256:" + sum(data.body()))) {
                  throw new IOException("The download of " + name + " is damaged");
               }

               Path file = this.folder.resolve(name);
               Files.write(file, data.body());
               if (this.good(file, tag)) {
                  return file;
               }

               Files.deleteIfExists(file);
               return null;
            }
         }

         return null;
      }
   }

   private HttpRequest ask(URI where) {
      return HttpRequest.newBuilder(where).header("User-Agent", "AkhuPhone/" + this.version).timeout(Duration.ofMinutes(3L)).build();
   }

   private static String sum(byte[] data) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
      } catch (java.security.NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   /** Only this mod, in the version it says, for the Minecraft that is installed. */
   private boolean good(Path file, String tag) {
      try (ZipFile zip = new ZipFile(file.toFile())) {
         ZipEntry entry = zip.getEntry("fabric.mod.json");
         if (entry == null) {
            return false;
         }

         JsonObject mod = JsonParser.parseReader(new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)).getAsJsonObject();
         return mod.get("id").getAsString().equals("akhuphone")
            && mod.get("version").getAsString().equals(tag)
            && this.fits.test(mod.getAsJsonObject("depends").get("minecraft").getAsString());
      } catch (IOException | RuntimeException e) {
         return false;
      }
   }

   /** Starts the program that changes the files once the game is closed. */
   static Process later(long game, Path old, Path fresh) throws IOException {
      Path java = Path.of(System.getProperty("java.home"), "bin", System.getProperty("os.name").startsWith("Windows") ? "javaw.exe" : "java");
      return new ProcessBuilder(java.toString(), "-cp", fresh.toString(), "uz.akhu.phone.mod.Swap", String.valueOf(game), old.toString(), fresh.toString())
         .directory(fresh.getParent().toFile())
         .redirectErrorStream(true)
         .redirectOutput(ProcessBuilder.Redirect.DISCARD)
         .start();
   }
}
