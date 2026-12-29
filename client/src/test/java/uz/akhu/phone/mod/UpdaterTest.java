package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdaterTest {
   private HttpServer web;
   private String here;
   private String tag = "v2.0.1";
   private String sum;
   private byte[] jar;

   @BeforeEach
   void start() throws Exception {
      this.jar = jar("akhuphone", "2.0.1", "~26.3");
      this.web = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      this.here = "http://127.0.0.1:" + this.web.getAddress().getPort() + "/";
      this.web.createContext("/", call -> {
         byte[] body = call.getRequestURI().getPath().endsWith(".jar") ? this.jar : this.release().getBytes();
         call.sendResponseHeaders(200, body.length);
         call.getResponseBody().write(body);
         call.close();
      });
      this.web.start();
   }

   @AfterEach
   void stop() {
      this.web.stop(0);
   }

   private String release() {
      String name = "AkhuPhone-mod-" + this.tag.substring(1) + ".jar";
      String real = this.sum == null ? sum(this.jar) : this.sum;
      return "{\"tag_name\":\"" + this.tag + "\",\"assets\":[{\"name\":\"" + name + "\",\"size\":" + this.jar.length + ",\"digest\":\"sha256:" + real + "\",\"browser_download_url\":\"" + this.here + "files/" + name + "\"}]}";
   }

   private static String sum(byte[] data) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
      } catch (Exception e) {
         throw new IllegalStateException(e);
      }
   }

   private static byte[] jar(String id, String version, String minecraft) throws Exception {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      try (ZipOutputStream zip = new ZipOutputStream(out)) {
         zip.putNextEntry(new ZipEntry("fabric.mod.json"));
         zip.write(("{\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"depends\":{\"minecraft\":\"" + minecraft + "\"}}").getBytes());
         zip.putNextEntry(new ZipEntry("uz/akhu/phone/mod/Swap.class"));
         zip.write(Swap.class.getResourceAsStream("Swap.class").readAllBytes());
      }

      return out.toByteArray();
   }

   private Path get(Path folder, String version) throws Exception {
      return new Updater(URI.create(this.here), this.here + "files/", folder, version, "~26.3"::equals).get();
   }

   @Test
   void onlyNewerVersionsCount() {
      assertTrue(Updater.newer("2.0.1", "2.0.0"));
      assertTrue(Updater.newer("2.10.0", "2.9.9"));
      assertTrue(Updater.newer("3.0", "2.0.5"));
      assertFalse(Updater.newer("2.0.0", "2.0.0"));
      assertFalse(Updater.newer("1.9.9", "2.0.0"));
      assertFalse(Updater.newer("../../evil", "2.0.0"));
      assertFalse(Updater.newer("2.1-beta", "2.0.0"));
   }

   @Test
   void anythingStrangeIsNotInstalled(@TempDir Path folder) throws Exception {
      assertNotNull(this.get(folder, "2.0.0"));
      assertNull(this.get(folder, "2.0.1"));
      this.sum = "00";
      assertThrows(java.io.IOException.class, () -> this.get(folder, "2.0.0"));
      this.sum = null;
      this.jar = jar("other", "2.0.1", "~26.3");
      assertNull(this.get(folder, "2.0.0"));
      this.jar = jar("akhuphone", "2.0.1", "~26.4");
      assertNull(this.get(folder, "2.0.0"), "a mod for another Minecraft would stop the game from starting");
      this.jar = "not a jar".getBytes();
      assertNull(this.get(folder, "2.0.0"));
   }

   /** The whole way: found, downloaded, and changed by the small program after the "game" has closed. */
   @Test
   void theNewVersionReplacesTheOldOne(@TempDir Path folder) throws Exception {
      Path mods = Files.createDirectories(folder.resolve("my mods"));
      Path old = Files.write(mods.resolve("AkhuPhone-mod-2.0.0 (1).jar"), new byte[]{1, 2, 3});
      Path fresh = this.get(folder.resolve("update"), "2.0.0");
      Process game = new ProcessBuilder("sleep", "2").start();
      Process swap = Updater.later(game.pid(), old, fresh);
      Thread.sleep(700L);
      assertTrue(Files.exists(old), "nothing changes while the game runs");
      assertTrue(swap.waitFor(30L, TimeUnit.SECONDS));
      try (var all = Files.list(mods)) {
         assertEquals(java.util.List.of("AkhuPhone-mod-2.0.1.jar"), all.map(p -> p.getFileName().toString()).toList());
      }

      assertArrayEquals(this.jar, Files.readAllBytes(mods.resolve("AkhuPhone-mod-2.0.1.jar")));
   }
}
