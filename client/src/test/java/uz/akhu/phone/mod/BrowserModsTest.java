package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BrowserModsTest {
   @TempDir
   Path mods;

   @Test
   void bothOrNothing() throws Exception {
      byte[] jar = "a mod".getBytes();
      HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
      server.createContext("/", call -> {
         call.sendResponseHeaders(200, jar.length);
         call.getResponseBody().write(jar);
         call.close();
      });
      server.start();
      try {
         String from = "http://127.0.0.1:" + server.getAddress().getPort() + "/a.jar";
         String sum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(jar));
         BrowserMods.Part good = new BrowserMods.Part("good.jar", from, sum);
         BrowserMods.Part bad = new BrowserMods.Part("bad.jar", from, "0".repeat(128));
         assertThrows(IOException.class, () -> BrowserMods.get(this.mods, List.of(good, bad)));
         assertEquals(0, this.mods.toFile().list().length);
         BrowserMods.get(this.mods, List.of(good));
         assertArrayEquals(jar, Files.readAllBytes(this.mods.resolve("good.jar")));
         assertEquals(1, this.mods.toFile().list().length);
      } finally {
         server.stop(0);
      }
   }
}
