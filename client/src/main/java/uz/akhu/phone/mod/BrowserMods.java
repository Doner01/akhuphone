package uz.akhu.phone.mod;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** Puts the mods of the browser into the mods folder when the player asks for it. They work from the next start. */
final class BrowserMods {
   /** A file that is known by its sum, so nothing else can take its place. */
   record Part(String name, String from, String sum) {
   }

   static final Part FABRIC = new Part(
      "fabric-api-0.170.0+26.3.jar",
      "https://cdn.modrinth.com/data/P7dR8mSH/versions/uim1dISX/fabric-api-0.170.0%2B26.3.jar",
      "a6788f663f7ab3744611952a1515d61373beb09d8db2f2646003c0260773da8300f6081eb8b67d485a2a7472b42093b85fb8fade63c4cd0284e24c755c49e854"
   );
   static final Part RINKU = new Part(
      "rinku_fabric_3.0.7_MC_26.3.jar",
      "https://cdn.modrinth.com/data/bQhBuv7x/versions/ST0cKdjo/rinku_fabric_3.0.7_MC_26.3.jar",
      "85713f23a05e0c9932105b99871a1ace9344e6a8411f2a322a119f16ab918c4e0e75249d04e82ffa8f3c78adc9179982282379db58f816abeddb809c5e27c09c"
   );

   private BrowserMods() {
   }

   /** All or nothing: one of them alone could keep the game from starting. */
   static void get(Path mods, List<Part> parts) throws IOException, InterruptedException {
      List<byte[]> all = new ArrayList<>();
      try (HttpClient web = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15L)).build()) {
         for (Part part : parts) {
            byte[] data = web.send(
               HttpRequest.newBuilder(URI.create(part.from)).header("User-Agent", "Doner01/akhuphone").timeout(Duration.ofMinutes(3L)).build(), BodyHandlers.ofByteArray()
            ).body();
            if (!part.sum.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(data)))) {
               throw new IOException("The download of " + part.name + " is damaged");
            }

            all.add(data);
         }
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }

      for (int i = 0; i < all.size(); i++) {
         Path half = mods.resolve(parts.get(i).name + ".part");
         Files.write(half, all.get(i));
         Files.move(half, mods.resolve(parts.get(i).name), StandardCopyOption.REPLACE_EXISTING);
      }
   }
}
