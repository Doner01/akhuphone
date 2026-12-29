package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StoreTest {
   private final Logger log = Logger.getAnonymousLogger();
   private final UUID ann = new UUID(1L, 1L);
   private final UUID bob = new UUID(2L, 2L);
   private final UUID cat = new UUID(3L, 3L);

   @Test
   void damagedSettingsNeverCostPhotos(@TempDir Path folder) throws Exception {
      new Store(folder, this.log).close();
      Path photo = Files.write(folder.resolve("photos").resolve("a".repeat(40)), new byte[]{1});
      Files.writeString(folder.resolve("people").resolve(this.ann + ".yml"), "name: Ann\nphotos: [" + "a".repeat(40) + "\n  : broken");
      new Store(folder, this.log).close();
      assertTrue(Files.exists(photo), "after the first start");
      new Store(folder, this.log).close();
      assertTrue(Files.exists(photo), "after the second start");
   }

   @Test
   void unusedPhotosAreStillCleanedUp(@TempDir Path folder) throws Exception {
      new Store(folder, this.log).close();
      Path photo = Files.write(folder.resolve("photos").resolve("b".repeat(40)), new byte[]{1});
      new Store(folder, this.log).close();
      assertFalse(Files.exists(photo));
   }

   @Test
   void partnersAreTheSameAfterARestart(@TempDir Path folder) throws Exception {
      Store store = new Store(folder, this.log);
      store.add(this.bob, this.ann, 't', "one");
      Thread.sleep(5L);
      store.add(this.ann, this.cat, 't', "two");
      Thread.sleep(5L);
      store.add(Store.ALL, this.cat, 't', "three");
      assertEquals(List.of(Store.ALL, this.cat, this.bob), store.partners(this.ann));
      assertEquals(List.of(Store.ALL, this.ann), store.partners(this.bob));
      store.close();
      Store again = new Store(folder, this.log);
      assertEquals(List.of(Store.ALL, this.cat, this.bob), again.partners(this.ann));
      assertEquals(List.of(Store.ALL, this.ann), again.partners(this.bob));
      again.close();
   }
}
