package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BrowserEngineTest {
   @TempDir
   Path folder;

   private static ByteArrayInputStream tar(String... names) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      try (TarArchiveOutputStream tar = new TarArchiveOutputStream(out)) {
         for (String name : names) {
            TarArchiveEntry entry = new TarArchiveEntry(name);
            entry.setSize(name.length());
            tar.putArchiveEntry(entry);
            tar.write(name.getBytes());
            tar.closeArchiveEntry();
         }
      }

      return new ByteArrayInputStream(out.toByteArray());
   }

   @Test
   void unpacksOnlyTheProgram() throws Exception {
      BrowserEngine.unpack(tar("windows_amd64/libcef.dll", "windows_amd64/locales/en-US.pak"), this.folder, List.of("windows_amd64/"));
      BrowserEngine.unpack(tar("cef/Release/libcef.dll", "cef/Resources/locales/uz.pak", "cef/include/a.h"), this.folder, List.of("Release/", "Resources/"));
      assertEquals("cef/Release/libcef.dll", Files.readString(this.folder.resolve("libcef.dll")));
      assertTrue(Files.exists(this.folder.resolve("locales/en-US.pak")));
      assertTrue(Files.exists(this.folder.resolve("locales/uz.pak")));
      assertEquals(2, this.folder.toFile().list().length);
      assertThrows(IOException.class, () -> BrowserEngine.unpack(tar("cef/Release/../../../a"), this.folder, List.of("Release/")));
   }

   @Test
   void oneThatStopsTheGameIsRemoved() throws Exception {
      Path home = Files.createDirectories(this.folder.resolve("home"));
      BrowserEngine.check(home);
      BrowserEngine.check(home);
      assertTrue(Files.exists(home), "the one of Rinku is not touched");
      Files.createFile(home.resolve("akhuphone.codecs"));
      BrowserEngine.check(home);
      assertTrue(Files.exists(home.resolve("akhuphone.trying")));
      Files.createFile(home.resolve("akhuphone.proven"));
      BrowserEngine.check(home);
      assertTrue(Files.exists(home), "it has worked before");
      Files.delete(home.resolve("akhuphone.proven"));
      BrowserEngine.check(home);
      assertFalse(Files.exists(home));
   }
}
