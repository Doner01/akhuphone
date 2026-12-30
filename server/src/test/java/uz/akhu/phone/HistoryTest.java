package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What was written before an update is there after it, and what is new does not get in its way. */
class HistoryTest {
   private static final String HEART = "\u2764\uFE0F";
   private final Logger log = Logger.getAnonymousLogger();
   private final UUID ann = new UUID(1L, 1L);
   private final UUID bob = new UUID(2L, 2L);
   private final UUID cat = new UUID(3L, 3L);
   private final UUID castle = new UUID(0L, 4L);

   private String line(long time, UUID from, char kind, String text) {
      return time + " " + from + " " + kind + " " + Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)) + "\n";
   }

   private Map<String, byte[]> all(Path folder) throws Exception {
      Map<String, byte[]> out = new TreeMap<>();
      try (var files = Files.walk(folder)) {
         for (Path file : files.filter(Files::isRegularFile).toList()) out.put(folder.relativize(file).toString(), Files.readAllBytes(file));
      }
      return out;
   }

   /** The files as the plugin 2.0.0 writes them, with every kind of message. */
   private void old(Path folder) throws Exception {
      for (String name : List.of("chats", "people", "photos", "groups")) Files.createDirectories(folder.resolve(name));
      String jpeg = "0123456789abcdef0123456789abcdef";
      String clip = "f".repeat(32);
      String map = "a".repeat(40);
      StringBuilder chat = new StringBuilder();
      // 2.0.0 lets a file grow to 199 lines before it writes the last 100 again.
      for (int i = 0; i < 193; i++) chat.append(line(1000L + i, i % 2 == 0 ? ann : bob, 't', "Salom Привет \uD83D\uDE02 " + i));
      chat.append(line(2000L, ann, 'p', jpeg)).append(line(2001L, bob, 'a', clip)).append(line(2002L, bob, 'p', map))
         .append(line(2003L, ann, 'l', "Overworld  12 64 -3")).append(line(2004L, bob, 'c', "Call 01:05")).append(line(2005L, ann, 'c', "Missed call"));
      Files.writeString(folder.resolve("chats").resolve(ann + "_" + bob), chat, StandardCharsets.ISO_8859_1);
      Files.writeString(folder.resolve("chats").resolve("all"), line(500L, cat, 't', "to everybody"));
      Files.writeString(folder.resolve("chats").resolve("group_" + castle), line(600L, ann, 's', "Ann made the group") + line(700L, ann, 't', "before Bob") + line(900L, bob, 't', "in the castle"));
      Files.writeString(folder.resolve("groups").resolve(castle + ".yml"), "name: Castle\nowner: " + ann + "\nmembers:\n  " + ann + ": 600\n  " + bob + ": 800\n");
      for (UUID id : List.of(ann, bob, cat)) {
         Files.writeString(folder.resolve("people").resolve(id + ".yml"),
            "name: " + (id.equals(ann) ? "Ann" : id.equals(bob) ? "Bob" : "Cat") + "\nwallpaper: 2\npicture: ''\nquiet: true\nmap: 7\nphotos:\n- " + "b".repeat(40)
               + "\nblocked: []\nfriends:\n- " + (id.equals(ann) ? bob : ann) + "\nasked: []\nonly-friends: false\nhide-seen: true\nread:\n  " + ann + "_" + bob + ": 1100\n");
      }
      for (String photo : List.of(jpeg, clip, map, "b".repeat(40))) Files.write(folder.resolve("photos").resolve(photo), photo.getBytes(StandardCharsets.US_ASCII));
   }

   @Test
   void everythingFromTwoPointZeroLoadsAndStaysAsItWas(@TempDir Path folder) throws Exception {
      this.old(folder);
      Map<String, byte[]> before = this.all(folder);
      for (int start = 0; start < 2; start++) {
         Store store = new Store(folder, this.log);
         List<Store.Message> chat = store.chat(ann, bob);
         assertEquals(199, chat.size());
         assertEquals("Salom Привет \uD83D\uDE02 0", chat.getFirst().text());
         assertEquals("ttpaplcc", chat.subList(191, 199).stream().map(m -> String.valueOf(m.kind())).reduce("", String::concat));
         assertEquals("to everybody", store.chat(bob, Store.ALL).getFirst().text());
         assertEquals(3, store.chat(ann, castle).size());
         assertEquals(List.of("in the castle"), store.chat(bob, castle).stream().map(Store.Message::text).toList(), "Bob came later");
         assertEquals("Castle", store.name(castle));
         assertTrue(store.person(ann).friends.contains(bob) && store.person(ann).quiet && store.person(ann).hideSeen);
         assertEquals(1100L, store.readBy(ann, bob));
         assertEquals(2, store.calls(ann).size());
         assertEquals(32L, store.part("f".repeat(32), 0L, 1000).size());
         assertNotNull(store.photo("a".repeat(40)));
         store.close();
         Map<String, byte[]> after = this.all(folder);
         assertEquals(before.keySet(), after.keySet());
         before.forEach((name, bytes) -> assertArrayEquals(bytes, after.get(name), name));
      }

      Store store = new Store(folder, this.log);
      Store.Message now = store.add(bob, ann, 't', "after the update", 1000L, false);
      store.react(bob, ann, 1000L, HEART);
      store.close();
      String text = Files.readString(folder.resolve("chats").resolve(ann + "_" + bob), StandardCharsets.ISO_8859_1);
      assertEquals(new String(before.get("chats/" + ann + "_" + bob), StandardCharsets.ISO_8859_1) + line(now.time(), ann, 't', "after the update"), text, "a 2.0.0 plugin can still read this");
      Store again = new Store(folder, this.log);
      assertEquals(200, again.chat(ann, bob).size());
      assertEquals(1000L, again.extra(ann, bob, now.time()).replyTo);
      assertEquals(Map.of(bob, HEART), again.extra(ann, bob, 1000L).reactions);
      again.close();
   }

   @Test
   void keepsTwoThousandMessagesAndTheirReactions(@TempDir Path folder) throws Exception {
      Store store = new Store(folder, this.log);
      long first = 0L;
      for (int i = 0; i < Store.KEEP + 450; i++) {
         Store.Message m = store.add(bob, ann, 't', "m" + i, 0L, i % 100 == 0);
         first = i == 0 ? m.time() : first;
         if (i % 10 == 0) store.react(bob, ann, m.time(), HEART);
      }

      assertEquals(Store.KEEP, store.chat(ann, bob).size());
      assertNull(store.extra(ann, bob, first), "gone with its message");
      store.close();
      long lines;
      try (var all = Files.lines(folder.resolve("chats").resolve(ann + "_" + bob))) { lines = all.count(); }
      assertTrue(lines >= Store.KEEP && lines < Store.KEEP + 200, "lines in the file: " + lines);
      Store again = new Store(folder, this.log);
      List<Store.Message> chat = again.chat(ann, bob);
      assertEquals(Store.KEEP, chat.size());
      assertEquals("m450", chat.getFirst().text());
      assertEquals("m" + (Store.KEEP + 449), chat.getLast().text());
      assertEquals(200, chat.stream().filter(m -> again.extra(ann, bob, m.time()) != null).count());
      Store.Message one = chat.getFirst();
      again.react(bob, ann, one.time(), HEART);
      assertTrue(again.delete(ann, bob, chat.get(1).time()));
      again.close();
      Store third = new Store(folder, this.log);
      assertEquals(Store.KEEP - 1, third.chat(ann, bob).size());
      assertNull(third.extra(ann, bob, one.time()), "the same reaction again takes it back");
      third.close();
   }

   @Test
   void damagedExtrasNeverCostMessages(@TempDir Path folder) throws Exception {
      Store store = new Store(folder, this.log);
      long time = store.add(bob, ann, 't', "hello").time();
      store.react(bob, ann, time, HEART);
      store.close();
      Path extras = folder.resolve("extras").resolve(ann + "_" + bob);
      Files.write(extras, (new String(Files.readAllBytes(extras), StandardCharsets.UTF_8) + "rubbish\n" + time + " + nobody\n" + time + " ? x\n\u0000\n99 f\n").getBytes(StandardCharsets.UTF_8));
      Store again = new Store(folder, this.log);
      assertEquals(1, again.chat(ann, bob).size());
      assertEquals(HEART, again.extra(ann, bob, time).reactions.get(bob));
      again.close();
      assertEquals(1, Files.readAllLines(extras).size(), "cleaned up");
   }

   @Test
   void aForwardedPhotoStaysWhenTheFirstOneIsDeleted(@TempDir Path folder) throws Exception {
      Store store = new Store(folder, this.log);
      String photo = "c".repeat(32);
      byte[] data = new byte[1000];
      Arrays.fill(data, (byte)5);
      assertTrue(store.keep(photo, data));
      long time = store.add(bob, ann, 'p', photo).time();
      store.add(cat, bob, 'p', photo, 0L, true);
      assertTrue(store.delete(ann, bob, time));
      List<Byte> got = new ArrayList<>();
      for (long from = 0L; from < 1000L; ) {
         Store.Part part = store.part(photo, from, 300);
         assertEquals(1000L, part.size());
         for (byte b : part.data()) got.add(b);
         from += part.data().length;
      }
      assertEquals(1000, got.size());
      assertNull(store.part(photo, 1000L, 300));
      assertNull(store.part("../people/x", 0L, 300));
      store.close();
   }
}
