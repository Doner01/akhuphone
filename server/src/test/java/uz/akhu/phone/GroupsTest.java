package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class GroupsTest {
   private final UUID ann = new UUID(1L, 1L);
   private final UUID bob = new UUID(2L, 2L);
   private final UUID cat = new UUID(3L, 3L);
   private final PhonePlugin plugin = mock(PhonePlugin.class, CALLS_REAL_METHODS);
   private final AppChannel app = mock(AppChannel.class);
   private MockedStatic<Bukkit> bukkit;
   private Path folder;
   private Store store;
   private Groups groups;

   private void set(String name, Object value) throws Exception {
      Field field = PhonePlugin.class.getDeclaredField(name);
      field.setAccessible(true);
      field.set(this.plugin, value);
   }

   @BeforeEach
   void start(@TempDir Path folder) throws Exception {
      this.folder = folder;
      this.bukkit = mockStatic(Bukkit.class);
      this.store = new Store(folder, Logger.getAnonymousLogger());
      for (UUID id : List.of(this.ann, this.bob, this.cat)) {
         this.store.person(id).name = id.equals(this.ann) ? "Ann" : (id.equals(this.bob) ? "Bob" : "Cat");
         this.store.save(id);
      }

      this.set("store", this.store);
      this.set("app", this.app);
      this.groups = new Groups(this.plugin);
   }

   @AfterEach
   void stop() {
      this.bukkit.close();
      this.store.close();
   }

   private List<String> texts(UUID who, UUID chat) {
      return this.store.chat(who, chat).stream().map(Store.Message::text).toList();
   }

   @Test
   void onlyMembersReadAndWrite() {
      UUID group = this.groups.create(this.ann, "  Castle\n ", Set.of(this.bob));
      assertEquals("Castle", this.store.name(group));
      assertNull(this.plugin.send(this.bob, "Bob", group, 't', "hello"));
      assertNotNull(this.plugin.send(this.cat, "Cat", group, 't', "let me in"));
      assertEquals(List.of("Ann made the group", "hello"), this.texts(this.ann, group));
      assertEquals(List.of(), this.texts(this.cat, group));
      assertFalse(this.store.reaches(this.cat, group));
      assertTrue(this.store.partners(this.bob).contains(group));
      assertFalse(this.store.partners(this.cat).contains(group));
      assertEquals(1, this.store.unread(this.ann, group));
   }

   @Test
   void newMembersDoNotSeeWhatWasWrittenBefore() throws Exception {
      UUID group = this.groups.create(this.ann, "Castle", Set.of(this.bob));
      this.plugin.send(this.ann, "Ann", group, 't', "secret");
      Thread.sleep(20L);
      assertNull(this.groups.add(this.bob, group, this.cat));
      assertEquals(List.of("Bob added Cat"), this.texts(this.cat, group));
      assertEquals(4 - 1, this.texts(this.ann, group).size());
   }

   @Test
   void onlyTheOwnerRemovesAndTheGroupGetsANewOwner() {
      UUID group = this.groups.create(this.ann, "Castle", Set.of(this.bob, this.cat));
      assertNotNull(this.groups.remove(this.bob, group, this.cat));
      assertNull(this.groups.remove(this.ann, group, this.cat));
      verify(this.app).gone(this.cat, group);
      assertNull(this.groups.remove(this.ann, group, this.ann));
      assertEquals(this.bob, this.store.group(group).owner);
      assertNull(this.groups.remove(this.bob, group, this.bob));
      assertNull(this.store.group(group));
      this.store.close();
      assertFalse(Files.exists(this.folder.resolve("groups").resolve(group + ".yml")));
      assertFalse(Files.exists(this.folder.resolve("chats").resolve("group_" + group)));
   }

   @Test
   void groupsSurviveARestart() throws Exception {
      UUID group = this.groups.create(this.ann, "Castle", Set.of(this.bob));
      this.plugin.send(this.bob, "Bob", group, 't', "hello");
      this.store.close();
      Store again = new Store(this.folder, Logger.getAnonymousLogger());
      assertEquals("Castle", again.name(group));
      assertEquals(this.ann, again.group(group).owner);
      assertEquals(2, again.chat(this.bob, group).size());
      again.close();
   }

   @Test
   void groupsHaveRules() {
      assertNotNull(this.groups.problem(this.ann, " ", Set.of(this.bob)));
      assertNotNull(this.groups.problem(this.ann, "Castle", Set.of()));
      assertNotNull(this.groups.problem(this.ann, "Castle", Set.of(new UUID(9L, 9L))));
      this.store.person(this.bob).blocked.add(this.ann);
      assertNotNull(this.groups.problem(this.ann, "Castle", Set.of(this.bob)));
      assertNull(this.groups.problem(this.ann, "Castle", Set.of(this.cat)));
   }

   @Test
   void onlyOwnMessagesAreDeleted() throws Exception {
      this.plugin.send(this.ann, "Ann", this.bob, 't', "one");
      this.plugin.send(this.bob, "Bob", this.ann, 't', "two");
      long one = this.store.chat(this.ann, this.bob).getFirst().time();
      long two = this.store.chat(this.ann, this.bob).getLast().time();
      assertFalse(this.store.delete(this.ann, this.bob, two));
      assertTrue(this.store.delete(this.ann, this.bob, one));
      assertFalse(this.store.delete(this.ann, this.bob, one));
      this.store.close();
      Store again = new Store(this.folder, Logger.getAnonymousLogger());
      assertEquals(List.of("two"), again.chat(this.ann, this.bob).stream().map(Store.Message::text).toList());
      again.close();
   }

   @Test
   void theOtherOneHearsThatItWasRead() {
      this.plugin.send(this.ann, "Ann", this.bob, 't', "one");
      this.plugin.read(this.bob, this.ann);
      long time = this.store.chat(this.ann, this.bob).getLast().time();
      verify(this.app).read(this.ann, this.bob, time);
      assertEquals(time, this.store.readBy(this.bob, this.ann));
      this.plugin.read(this.bob, this.ann);
      verify(this.app, times(1)).read(any(), any(), anyLong());
   }

   @Test
   void recentCallsAreNewestFirst() {
      this.store.add(this.bob, this.ann, 'c', "Call 00:10");
      this.store.add(this.bob, this.ann, 't', "hi");
      this.store.add(this.bob, this.ann, 'c', "Missed call");
      assertEquals(List.of("Missed call", "Call 00:10"), this.store.calls(this.bob).stream().map(r -> r.line().text()).toList());
   }
}
