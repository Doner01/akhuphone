package uz.akhu.phone;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class Store {
   static final UUID ALL = new UUID(0L, 0L);
   static final int PHOTOS = 24;
   /** How many messages of a chat stay. Until 2.0 it was 100. */
   static final int KEEP = 2000;
   /** So many old lines may wait in a file before it is written anew. */
   private static final int SPARE = 200;
   private final Path chatFolder;
   private final Path peopleFolder;
   private final Path photoFolder;
   private final Path groupFolder;
   private final Path extraFolder;
   private final Logger log;
   private final Map<String, List<Store.Message>> chats = new HashMap<>();
   private final Map<UUID, Store.Person> people = new HashMap<>();
   private final Map<UUID, Set<UUID>> partners = new HashMap<>();
   private final Map<UUID, Group> groups = new HashMap<>();
   private static final int CACHED = 300;
   private static final int[] GONE = new int[0];
   private final Map<String, int[]> photos = new LinkedHashMap<String, int[]>(16, 0.75F, true) {
      {
         Objects.requireNonNull(Store.this);
      }

      @Override
      protected boolean removeEldestEntry(Entry<String, int[]> var1) {
         return this.size() > 300;
      }
   };
   private final Map<String, Integer> old = new HashMap<>();
   private final Map<String, Map<Long, Store.Extra>> extras = new HashMap<>();
   private boolean damaged;
   private final long started = System.currentTimeMillis();
   private final Map<String, Long> edits = new HashMap<>();
   private final Map<String, byte[]> kept = new HashMap<>();
   private final ExecutorService disk = Executors.newSingleThreadExecutor(var0 -> new Thread(var0, "AkhuPhone saving"));

   Store(Path var1, Logger var2) throws IOException {
      this.log = var2;
      this.chatFolder = Files.createDirectories(var1.resolve("chats"));
      this.peopleFolder = Files.createDirectories(var1.resolve("people"));
      this.photoFolder = Files.createDirectories(var1.resolve("photos"));
      this.groupFolder = Files.createDirectories(var1.resolve("groups"));
      this.extraFolder = Files.createDirectories(var1.resolve("extras"));

      for (Path file : files(this.groupFolder)) {
         this.readGroup(file);
      }

      for (Path var4 : files(this.chatFolder)) {
         this.readChat(var4);
      }

      for (Path file : files(this.extraFolder)) {
         this.readExtras(file);
      }

      for (Path var8 : files(this.peopleFolder)) {
         this.readPerson(var8);
      }

      // A person whose settings were damaged is not loaded, so their photos look unused. Keep every photo until an admin has repaired or removed the .bad file.
      if (!this.damaged && !this.hasDamagedPeople()) {
         Set var7 = this.used();

         for (Path var5 : files(this.photoFolder)) {
            if (!var7.contains(var5.getFileName().toString())) {
               Files.delete(var5);
            }
         }
      }
   }

   private boolean hasDamagedPeople() throws IOException {
      try (Stream<Path> all = Files.list(this.peopleFolder)) {
         return all.anyMatch(file -> file.toString().endsWith(".bad"));
      }
   }

   /** Whether messages of this kind have a file: photos, videos and voice messages. */
   static boolean file(char kind) {
      return kind == 'p' || kind == 'v' || kind == 'a';
   }

   private Set<String> used() {
      HashSet<String> var1 = new HashSet<>();

      for (Store.Person var3 : this.people.values()) {
         var1.addAll(var3.photos);
         var1.add(var3.picture);
      }

      this.chats.values().forEach(var1x -> var1x.stream().filter(var0x -> file(var0x.kind)).forEach(var1xx -> var1.add(var1xx.text)));
      return var1;
   }

   private static List<Path> files(Path var0) throws IOException {
      List<Path> var2;
      try (Stream<Path> var1 = Files.list(var0)) {
         var2 = var1.filter(var0x -> Files.isRegularFile(var0x) && !var0x.toString().matches(".*\\.(part|bad)")).toList();
      }

      return var2;
   }

   private void readChat(Path var1) throws IOException {
      ArrayList<Store.Message> var2 = new ArrayList<>();
      boolean var3 = false;

      for (String var5 : Files.readAllLines(var1, StandardCharsets.ISO_8859_1)) {
         try {
            String[] var6 = var5.split(" ", 4);
            var2.add(
               new Store.Message(
                  Long.parseLong(var6[0]), UUID.fromString(var6[1]), var6[2].charAt(0), new String(Base64.getDecoder().decode(var6[3]), StandardCharsets.UTF_8)
               )
            );
         } catch (RuntimeException var7) {
            var3 = true;
            this.log.warning("Skipped a damaged line in " + var1.getFileName());
         }
      }

      if (var3 || var2.size() > KEEP) {
         var2 = new ArrayList<>(var2.subList(Math.max(0, var2.size() - KEEP), var2.size()));
         replace(var1, String.join("", var2.stream().map(Store::line).toList()));
      }

      this.chats.put(var1.getFileName().toString(), var2);
      this.connect(var1.getFileName().toString());
   }

   /** Answers, reactions and forwarded messages. They have files of their own, so a 2.0 plugin still reads the chats. */
   private void readExtras(Path file) throws IOException {
      String chat = file.getFileName().toString();
      Set<Long> times = new HashSet<>();
      this.chats.getOrDefault(chat, List.of()).forEach(line -> times.add(line.time));
      Map<Long, Store.Extra> all = new HashMap<>();
      int lines = 0;

      for (String line : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\n")) {
         try {
            String[] part = line.split(" ");
            long time = Long.parseLong(part[0]);
            lines++;
            if (times.contains(time)) {
               Store.Extra extra = all.computeIfAbsent(time, t -> new Store.Extra());
               switch (part[1]) {
                  case "r" -> extra.replyTo = Long.parseLong(part[2]);
                  case "f" -> extra.forwarded = true;
                  case "+" -> extra.reactions.put(UUID.fromString(part[2]), part[3]);
                  case "-" -> extra.reactions.remove(UUID.fromString(part[2]));
                  default -> throw new IllegalArgumentException();
               }
            }
         } catch (RuntimeException e) {
            if (!line.isBlank()) {
               this.log.warning("Skipped a damaged line in extras/" + chat);
            }
         }
      }

      all.values().removeIf(Store.Extra::empty);
      this.extras.put(chat, all);
      StringBuilder text = new StringBuilder();
      all.forEach((time, extra) -> text.append(extra.lines(time)));
      if (text.isEmpty()) {
         Files.deleteIfExists(file);
      } else if (lines > text.chars().filter(c -> c == '\n').count()) {
         replace(file, text.toString());
      }
   }

   /** What belongs to this message besides its text, or null. */
   Store.Extra extra(UUID me, UUID chat, long time) {
      return this.extras.getOrDefault(this.key(me, chat), Map.of()).get(time);
   }

   private void extra(String chat, String line) {
      this.later(() -> Files.writeString(this.extraFolder.resolve(chat), line, StandardOpenOption.CREATE, StandardOpenOption.APPEND));
   }

   /** Another number after every deleted message and every reaction, so that a phone knows when its older pages are not true any more. */
   long edits(UUID me, UUID chat) {
      return this.edits.getOrDefault(this.key(me, chat), this.started);
   }

   private void edited(String chat) {
      this.edits.merge(chat, this.started + 1L, (old, one) -> old + 1L);
   }

   /** Reacts to a message. The same reaction again takes it back. */
   void react(UUID me, UUID chat, long time, String emoji) {
      String key = this.key(me, chat);
      Map<Long, Store.Extra> all = this.extras.computeIfAbsent(key, k -> new HashMap<>());
      Store.Extra extra = all.computeIfAbsent(time, t -> new Store.Extra());
      if (emoji.equals(extra.reactions.get(me))) {
         extra.reactions.remove(me);
         this.extra(key, time + " - " + me + "\n");
      } else {
         extra.reactions.put(me, emoji);
         this.extra(key, time + " + " + me + " " + emoji + "\n");
      }

      if (extra.empty()) {
         all.remove(time);
      }

      this.edited(key);
   }

   private void readPerson(Path var1) throws IOException {
      try {
         YamlConfiguration var2 = new YamlConfiguration();
         var2.load(var1.toFile());
         Store.Person var3 = new Store.Person();
         var3.name = var2.getString("name", "?");
         var3.wallpaper = var2.getInt("wallpaper");
         var3.picture = var2.getString("picture", "");
         var3.quiet = var2.getBoolean("quiet");
         var3.map = var2.getInt("map", -1);
         var3.photos.addAll(var2.getStringList("photos"));
         var2.getStringList("blocked").forEach(id -> var3.blocked.add(UUID.fromString(id)));
         var2.getStringList("friends").forEach(id -> var3.friends.add(UUID.fromString(id)));
         var2.getStringList("asked").forEach(id -> var3.asked.add(UUID.fromString(id)));
         var3.onlyFriends = var2.getBoolean("only-friends");
         var3.hideSeen = var2.getBoolean("hide-seen");
         ConfigurationSection var4 = var2.getConfigurationSection("read");
         if (var4 != null) {
            var4.getKeys(false).forEach(var2x -> var3.read.put(var2x, var4.getLong(var2x)));
         }

         this.people.put(UUID.fromString(var1.getFileName().toString().replace(".yml", "")), var3);
      } catch (InvalidConfigurationException | RuntimeException var5) {
         this.damaged = true;
         Files.move(var1, var1.resolveSibling(var1.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
         this.log.severe("Damaged settings, kept as " + var1.getFileName() + ".bad: " + var5.getMessage());
      }
   }

   private void readGroup(Path file) throws IOException {
      try {
         YamlConfiguration in = new YamlConfiguration();
         in.load(file.toFile());
         UUID id = UUID.fromString(file.getFileName().toString().replace(".yml", ""));
         Group group = new Group(id, Objects.requireNonNull(in.getString("name")), UUID.fromString(Objects.requireNonNull(in.getString("owner"))));
         ConfigurationSection members = Objects.requireNonNull(in.getConfigurationSection("members"));
         members.getKeys(false).forEach(member -> group.members.put(UUID.fromString(member), members.getLong(member)));
         this.groups.put(id, group);
      } catch (InvalidConfigurationException | RuntimeException e) {
         Files.move(file, file.resolveSibling(file.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
         this.log.severe("Damaged group, kept as " + file.getFileName() + ".bad: " + e.getMessage());
      }
   }

   Group group(UUID id) {
      return this.groups.get(id);
   }

   List<Group> groupsOf(UUID member) {
      return this.groups.values().stream().filter(group -> group.members.containsKey(member)).toList();
   }

   void put(Group group) {
      this.groups.put(group.id, group);
      YamlConfiguration out = new YamlConfiguration();
      out.set("name", group.name);
      out.set("owner", group.owner.toString());
      group.members.forEach((member, joined) -> out.set("members." + member, joined));
      String text = out.saveToString();
      this.later(() -> replace(this.groupFolder.resolve(group.id + ".yml"), text));
   }

   void drop(Group group) {
      String chat = this.key(group.id, group.id);
      this.groups.remove(group.id);
      this.chats.remove(chat);
      this.old.remove(chat);
      this.extras.remove(chat);
      this.later(() -> {
         Files.deleteIfExists(this.extraFolder.resolve(chat));
         Files.deleteIfExists(this.groupFolder.resolve(group.id + ".yml"));
         Files.deleteIfExists(this.chatFolder.resolve(chat));
      });
   }

   /** Whether this player may open this chat: the server's group, an own group, or somebody known. */
   boolean reaches(UUID me, UUID chat) {
      Group group = this.groups.get(chat);
      return chat.equals(ALL) || (group == null ? this.knows(chat) : group.members.containsKey(me));
   }

   /** Until when somebody has read the chat with this player. */
   long readBy(UUID who, UUID me) {
      Store.Person person = this.people.get(who);
      return person == null ? 0L : person.read.getOrDefault(this.key(who, me), 0L);
   }

   /** The last calls of this player, newest first. */
   List<Store.Recent> calls(UUID me) {
      List<Store.Recent> all = new ArrayList<>();
      for (UUID other : this.partners.getOrDefault(me, Set.of())) {
         this.chat(me, other).stream().filter(line -> line.kind == 'c').forEach(line -> all.add(new Store.Recent(other, line)));
      }

      all.sort(Comparator.<Store.Recent>comparingLong(recent -> recent.line.time).reversed());
      return all.size() > 50 ? all.subList(0, 50) : all;
   }

   record Recent(UUID other, Store.Message line) {
   }

   private static String line(Store.Message var0) {
      return var0.time + " " + var0.from + " " + var0.kind + " " + Base64.getEncoder().encodeToString(var0.text.getBytes(StandardCharsets.UTF_8)) + "\n";
   }

   private static void replace(Path var0, String var1) throws IOException {
      Path var2 = var0.resolveSibling(var0.getFileName() + ".part");
      Files.writeString(var2, var1, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
      Files.move(var2, var0, StandardCopyOption.REPLACE_EXISTING);
   }

   private void later(Store.Job var1) {
      this.disk.execute(() -> {
         try {
            var1.run();
         } catch (IOException var3) {
            this.log.severe("Could not save: " + var3);
         }
      });
   }

   void close() {
      this.disk.shutdown();

      try {
         this.disk.awaitTermination(10L, TimeUnit.SECONDS);
      } catch (InterruptedException var2) {
         Thread.currentThread().interrupt();
      }
   }

   Store.Person person(UUID var1) {
      return this.people.computeIfAbsent(var1, var0 -> new Store.Person());
   }

   String name(UUID var1) {
      Group group = this.groups.get(var1);
      return group != null ? group.name : (var1.equals(ALL) ? "AKHU SMP" : this.person(var1).name);
   }

   /** Everybody who waits for an answer from somebody this player asked. */
   List<UUID> askedBy(UUID me) {
      return this.people.entrySet().stream().filter(entry -> entry.getValue().asked.contains(me)).map(Entry::getKey).toList();
   }

   List<UUID> everybody() {
      return this.people
         .entrySet()
         .stream()
         .filter(var0 -> !var0.getValue().name.equals("?"))
         .sorted(Comparator.comparing(var0 -> var0.getValue().name.toLowerCase(Locale.ROOT)))
         .map(Entry::getKey)
         .toList();
   }

   void save(UUID var1) {
      Store.Person var2 = this.person(var1);
      YamlConfiguration var3 = new YamlConfiguration();
      var3.set("name", var2.name);
      var3.set("wallpaper", var2.wallpaper);
      var3.set("picture", var2.picture);
      var3.set("quiet", var2.quiet);
      var3.set("map", var2.map);
      var3.set("photos", new ArrayList<>(var2.photos));
      var3.set("blocked", var2.blocked.stream().map(UUID::toString).toList());
      var3.set("friends", var2.friends.stream().map(UUID::toString).toList());
      var3.set("asked", var2.asked.stream().map(UUID::toString).toList());
      var3.set("only-friends", var2.onlyFriends);
      var3.set("hide-seen", var2.hideSeen);
      var2.read.forEach((var1x, var2x) -> var3.set("read." + var1x, var2x));
      String var4 = var3.saveToString();
      this.later(() -> replace(this.peopleFolder.resolve(var1 + ".yml"), var4));
   }

   private String key(UUID var0, UUID var1) {
      if (this.groups.containsKey(var0) || this.groups.containsKey(var1)) {
         return "group_" + (this.groups.containsKey(var0) ? var0 : var1);
      }

      if (!var0.equals(ALL) && !var1.equals(ALL)) {
         return var0.compareTo(var1) < 0 ? var0 + "_" + var1 : var1 + "_" + var0;
      } else {
         return "all";
      }
   }

   List<Store.Message> chat(UUID var1, UUID var2) {
      List<Store.Message> all = this.chats.getOrDefault(this.key(var1, var2), List.of());
      Group group = this.groups.get(var2);
      if (group == null) {
         return all;
      } else {
         long joined = group.members.getOrDefault(var1, Long.MAX_VALUE);
         return all.stream().filter(line -> line.time >= joined).toList();
      }
   }

   Store.Message add(UUID to, UUID from, char kind, String text) {
      return this.add(to, from, kind, text, 0L, false);
   }

   Store.Message add(UUID var1, UUID var2, char var3, String var4, long replyTo, boolean forwarded) {
      String var5 = key(var2, var1);
      List<Store.Message> var6 = this.chats.computeIfAbsent(var5, name -> {
         this.connect(name);
         return new ArrayList<>();
      });
      long var7 = Math.max(System.currentTimeMillis(), var6.isEmpty() ? 0L : var6.getLast().time + 1L);
      Store.Message var9 = new Store.Message(var7, var2, var3, var4);
      var6.add(var9);
      if (replyTo != 0L || forwarded) {
         Store.Extra extra = new Store.Extra();
         extra.replyTo = replyTo;
         extra.forwarded = forwarded;
         this.extras.computeIfAbsent(var5, k -> new HashMap<>()).put(var7, extra);
         this.extra(var5, extra.lines(var7));
      }

      if (var6.size() > KEEP) {
         this.extras.getOrDefault(var5, new HashMap<>()).remove(var6.removeFirst().time);
         if (this.old.merge(var5, 1, Integer::sum) >= SPARE) {
            this.old.remove(var5);
            String var11 = String.join("", var6.stream().map(Store::line).toList());
            this.later(() -> replace(this.chatFolder.resolve(var5), var11));
            return var9;
         }
      }

      String var10 = line(var9);
      this.later(() -> Files.writeString(this.chatFolder.resolve(var5), var10, StandardOpenOption.CREATE, StandardOpenOption.APPEND));
      return var9;
   }

   /** Remembers who writes with whom, so that nobody has to search through all chats of the server. */
   private void connect(String chat) {
      if (chat.length() == 73) {
         try {
            UUID one = UUID.fromString(chat.substring(0, 36));
            UUID two = UUID.fromString(chat.substring(37));
            this.partners.computeIfAbsent(one, id -> new HashSet<>()).add(two);
            this.partners.computeIfAbsent(two, id -> new HashSet<>()).add(one);
         } catch (IllegalArgumentException e) {
            this.log.warning("Not a chat: " + chat);
         }
      }
   }

   boolean knows(UUID id) {
      Store.Person person = this.people.get(id);
      return person != null && !person.name.equals("?");
   }

   /** Takes back an own message. Returns whether there was one to take back. */
   boolean delete(UUID me, UUID chat, long time) {
      String key = this.key(me, chat);
      List<Store.Message> all = this.chats.getOrDefault(key, List.of());
      Store.Message line = all.stream().filter(m -> m.time == time && m.from.equals(me) && (file(m.kind) || m.kind == 't' || m.kind == 'l')).findFirst().orElse(null);
      if (line == null) {
         return false;
      } else {
         all.remove(line);
         this.edited(key);
         this.old.remove(key);
         this.extras.getOrDefault(key, new HashMap<>()).remove(time);
         String text = String.join("", all.stream().map(Store::line).toList());
         this.later(() -> replace(this.chatFolder.resolve(key), text));
         if (file(line.kind)) {
            this.forget(line.text);
         }

         return true;
      }
   }

   List<UUID> partners(UUID var1) {
      List<UUID> var2 = new ArrayList<>(List.of(ALL));
      var2.addAll(this.partners.getOrDefault(var1, Set.of()));
      this.groupsOf(var1).forEach(group -> var2.add(group.id));
      Map<UUID, Long> last = new HashMap<>();
      for (UUID other : var2) {
         List<Store.Message> all = this.chat(var1, other);
         last.put(other, all.isEmpty() ? 0L : all.getLast().time);
      }

      var2.sort(Comparator.<UUID>comparingLong(last::get).reversed());
      return var2;
   }

   int unread(UUID var1, UUID var2) {
      long var3 = this.person(var1).read.getOrDefault(key(var1, var2), 0L);
      return (int)this.chat(var1, var2).stream().filter(var3x -> var3x.time > var3 && !var3x.from.equals(var1)).count();
   }

   int unread(UUID var1) {
      return this.partners(var1).stream().mapToInt(var2 -> this.unread(var1, var2)).sum();
   }

   /** Marks the chat as read. Returns whether something was unread. */
   boolean seen(UUID var1, UUID var2) {
      if (this.unread(var1, var2) > 0) {
         this.person(var1).read.put(key(var1, var2), this.chat(var1, var2).getLast().time);
         this.save(var1);
         return true;
      } else {
         return false;
      }
   }

   String photo(int[] var1) {
      byte[] var2 = new byte[var1.length];

      for (int var3 = 0; var3 < var2.length; var3++) {
         var2[var3] = Canvas.near(var1[var3]);
      }

      String var6;
      try {
         var6 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(var2));
      } catch (NoSuchAlgorithmException var5) {
         throw new IllegalStateException(var5);
      }

      this.photos.put(var6, var1);
      this.later(() -> Files.write(this.photoFolder.resolve(var6), var2));
      return var6;
   }

   void forget(String var1) {
      if (!this.used().contains(var1)) {
         this.photos.remove(var1);
         this.kept.remove(var1);
         this.later(() -> Files.deleteIfExists(this.photoFolder.resolve(var1)));
      }
   }

   private static byte[] digest(byte[] data) {
      try {
         return MessageDigest.getInstance("SHA-256").digest(data);
      } catch (NoSuchAlgorithmException var2) {
         throw new IllegalStateException(var2);
      }
   }

   static boolean jpeg(String var0) {
      return var0.matches("[0-9a-f]{32}");
   }

   boolean keep(String var1, byte[] var2) {
      if (!jpeg(var1)) {
         return false;
      }

      // Sending a photo again is fine, as long as it is byte for byte the same picture.
      byte[] had = this.kept.get(var1);
      Path file = this.photoFolder.resolve(var1);
      if (had == null && Files.exists(file)) {
         try {
            had = digest(Files.readAllBytes(file));
         } catch (IOException var5) {
            this.log.warning("Cannot read photo " + var1 + ": " + var5.getMessage());
            return false;
         }
      }

      byte[] now = digest(var2);
      if (had != null && !MessageDigest.isEqual(had, now)) {
         return false;
      }

      this.kept.put(var1, now);
      this.later(() -> {
         if (!Files.exists(file)) {
            Files.write(file, var2);
         }
      });
      return true;
   }

   void read(String var1, Consumer<byte[]> var2) {
      this.later(() -> {
         if (Files.exists(this.photoFolder.resolve(var1))) {
            var2.accept(Files.readAllBytes(this.photoFolder.resolve(var1)));
         }
      });
   }

   /** A part of a file: how big all of it is, and the bytes from there on. */
   record Part(long size, byte[] data) {
   }

   /** Reads a part of a photo, a video or a voice message. Null when it is gone. Waits for the disk, so never on the main thread. */
   Store.Part part(String id, long from, int most) throws IOException {
      try {
         return this.disk.submit(() -> {
            Path file = this.photoFolder.resolve(id);
            if (!jpeg(id) || !Files.exists(file)) {
               return null;
            }

            try (java.nio.channels.FileChannel in = java.nio.channels.FileChannel.open(file)) {
               long size = in.size();
               if (from < 0L || from >= size) {
                  return null;
               }

               java.nio.ByteBuffer data = java.nio.ByteBuffer.allocate((int)Math.min(most, size - from));
               while (data.hasRemaining() && in.read(data, from + data.position()) > 0) {
               }

               return new Store.Part(size, java.util.Arrays.copyOf(data.array(), data.position()));
            }
         }).get(5L, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
         throw new IOException(e);
      } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException | java.util.concurrent.RejectedExecutionException e) {
         throw new IOException(e);
      }
   }

   /** Saves a small file of another part of the plugin, in turn with everything else. */
   void write(Path file, String text) {
      this.later(() -> {
         Files.createDirectories(file.getParent());
         replace(file, text);
      });
   }

   void erase(Path file) {
      this.later(() -> Files.deleteIfExists(file));
   }

   int[] photo(String var1) {
      if (jpeg(var1)) {
         return null;
      } else {
         int[] var2 = this.photos.computeIfAbsent(var1, var1x -> {
            try {
               byte[] var2x = Files.readAllBytes(this.photoFolder.resolve(var1x));
               int[] var3 = new int[8784];

               for (int var4 = 0; var4 < Math.min(var2x.length, var3.length); var4++) {
                  var3[var4] = Canvas.rgb(var2x[var4]);
               }

               return var3;
            } catch (NoSuchFileException var5) {
               return GONE;
            } catch (IOException var6) {
               throw new UncheckedIOException(var6);
            }
         });
         return var2 == GONE ? null : var2;
      }
   }

   private interface Job {
      void run() throws IOException;
   }

   record Message(long time, UUID from, char kind, String text) {
   }

   static final class Extra {
      /** The time of the message this one answers, or 0. */
      long replyTo;
      boolean forwarded;
      final Map<UUID, String> reactions = new LinkedHashMap<>();

      boolean empty() {
         return this.replyTo == 0L && !this.forwarded && this.reactions.isEmpty();
      }

      private String lines(long time) {
         StringBuilder out = new StringBuilder();
         if (this.replyTo != 0L) {
            out.append(time).append(" r ").append(this.replyTo).append('\n');
         }

         if (this.forwarded) {
            out.append(time).append(" f\n");
         }

         this.reactions.forEach((who, emoji) -> out.append(time).append(" + ").append(who).append(' ').append(emoji).append('\n'));
         return out.toString();
      }
   }

   static final class Person {
      String name = "?";
      int wallpaper;
      String picture = "";
      boolean quiet;
      int map = -1;
      final List<String> photos = new ArrayList<>();
      final Set<UUID> blocked = new HashSet<>();
      final Set<UUID> friends = new java.util.LinkedHashSet<>();
      /** Players who asked this one to be friends and wait for an answer. */
      final Set<UUID> asked = new java.util.LinkedHashSet<>();
      boolean onlyFriends;
      boolean hideSeen;
      final Map<String, Long> read = new HashMap<>();
   }
}
