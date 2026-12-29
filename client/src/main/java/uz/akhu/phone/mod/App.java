package uz.akhu.phone.mod;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import uz.akhu.phone.mod.ui.Host;
import uz.akhu.phone.mod.ui.Phone;

final class App implements Host {
   private static final int PART = 28000;
   private static final int PARTS = 8;
   private static final Gson GSON = new Gson();
   private final App.Game game;
   private final Path folder;
   private final Link link;
   private final Film film;
   private final Glass glass;
   private final ScheduledExecutorService thread = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone");
      t.setDaemon(true);
      return t;
   });
   private final Phone phone;
   private final BufferedImage screen = new BufferedImage(540, 960, 3);
   private final Properties saved = new Properties();
   private ScheduledFuture<?> next;
   private volatile boolean shown;
   private double zoom = 1.0;
   private volatile boolean typing;
   private volatile boolean ringing;
   private volatile boolean small;
   private boolean home;
   private String me;
   private int number;
   private long asked;
   private final Map<Integer, Consumer<JsonObject>> open = new HashMap<>();
   private List<Host.Chat> chats = List.of();
   private List<Host.Person> people = List.of();
   private final Map<String, List<Host.Line>> lines = new HashMap<>();
   private final Map<String, Boolean> older = new HashMap<>();
   private final Deque<String[]> outbox = new ArrayDeque<>();
   private String problem = "";
   private Host.Call call;
   private boolean muted;
   private boolean canSeen;
   private int server = 1;
   private long typed;
   private List<Host.Recent> calls = List.of();
   private String id = "";
   private final Map<String, Host.Group> groups = new HashMap<>();
   private final Map<String, Long> reads = new HashMap<>();
   private final Map<String, Long> writing = new HashMap<>();
   private boolean refreshing;
   private Host.Cam cam = Host.Cam.OFF;
   private List<String> gallery;
   private Boolean webcam;
   private List<String> mics;
   private final Map<String, BufferedImage> heads = new HashMap<>();
   private final Map<String, byte[][]> coming = new HashMap<>();
   private final Map<String, BufferedImage> photos = new LinkedHashMap<String, BufferedImage>(16, 0.75F, true) {
      {
         Objects.requireNonNull(App.this);
      }

      @Override
      protected boolean removeEldestEntry(Entry<String, BufferedImage> eldest) {
         return this.size() > 24;
      }
   };

   App(App.Game game, Path folder, URI relay, Film film, Glass glass) {
      this.game = game;
      this.folder = folder;
      this.film = film;
      this.glass = glass;
      this.link = new Link(relay, this::run, (chat, name, text) -> {
         this.message(chat, name, text);
         this.changed();
      });

      try {
         Files.createDirectories(folder.resolve("photos"));
         if (Files.exists(this.file())) {
            try (Reader in = Files.newBufferedReader(this.file())) {
               this.saved.load(in);
            }
         }
      } catch (IllegalArgumentException | IOException var11) {
         AkhuPhoneMod.LOG.warn("The phone settings cannot be read", var11);
      }

      this.phone = new Phone(this);
      this.thread.scheduleWithFixedDelay(() -> this.safe(this::tick), 500L, 500L, TimeUnit.MILLISECONDS);
      this.run(() -> {
         this.voice();
         this.changed();
      });
   }

   void run(Runnable what) {
      try {
         this.thread.execute(() -> this.safe(what));
      } catch (RejectedExecutionException var3) {
      }
   }

   private void safe(Runnable what) {
      try {
         what.run();
      } catch (RuntimeException var3) {
         AkhuPhoneMod.LOG.warn("Phone", var3);
      }
   }

   void input(Consumer<Phone> what) {
      this.run(() -> {
         what.accept(this.phone);
         this.changed();
      });
   }

   boolean shown() {
      return this.shown;
   }

   boolean typing() {
      return this.typing;
   }

   boolean ringing() {
      return this.ringing;
   }

   boolean small() {
      return this.small;
   }

   void show(boolean yes) {
      this.shown = yes;
      this.input(p -> {
         if (yes) {
            // A camera or microphone may have been plugged in since the last time.
            this.webcam = this.webcam == Boolean.FALSE ? null : this.webcam;
            this.mics = null;
            p.open();
         } else {
            p.close();
         }

         this.link.watch(yes && !this.home);
         this.idle();
      });
   }

   void use(Secret key) {
      this.run(() -> this.link.use(key));
   }

   void visit() {
      this.run(() -> {
         this.me = null;
         this.asked = 0L;
         this.open.clear();
         this.chats = List.of();
         this.people = List.of();
         this.lines.clear();
         this.older.clear();
         this.coming.clear();
         this.heads.clear();
         this.groups.clear();
         this.reads.clear();
         this.writing.clear();
         this.calls = List.of();
         this.photos.values().removeIf(p -> p == null);
         this.muted = false;
         this.end();
         this.call = null;
         this.changed();
      });
   }

   void quit() {
      this.thread.shutdownNow();
   }

   private void changed() {
      if (this.next != null) {
         this.next.cancel(false);
      }

      this.next = this.thread.schedule(() -> this.safe(this::paint), 0L, TimeUnit.MILLISECONDS);
   }

   private void paint() {
      this.ringing = this.call != null && this.call.state().equals("ringing");
      this.small = this.call != null && (this.call.state().equals("on") || this.call.state().equals("calling"));
      int wait = 250;

      try {
         if (this.shown || this.small) {
            wait = Math.clamp((long)this.phone.paint(this.screen), 10, 1000);
            this.glass.screen(this.screen, this.phone.video(), this.get("case", "E02020"));
         }

         this.typing = this.phone.typing();
         this.glass.banner(this.phone.banner());
      } finally {
         // One bad picture must not freeze the phone.
         this.next = this.thread.schedule(() -> this.safe(this::paint), (long)wait, TimeUnit.MILLISECONDS);
      }
   }

   private void tick() {
      boolean now = this.game.home();
      if (now != this.home) {
         this.home = now;
         this.link.watch(this.shown && !this.home);
         if (this.shown && !this.home) {
            this.phone.again();
         }

         this.changed();
      }

      if (!this.home) {
         this.link.tick(true);
         if (!this.outbox.isEmpty() && !this.link.sending()) {
            String[] text = this.outbox.poll();
            this.link.send(text[0], text[1]);
         }

         String[] lost = this.link.returned();
         if (lost != null) {
            this.phone.restore(lost[0], lost[1]);
         }

         String wrong = this.link.problem();
         if (!wrong.equals(this.problem) || lost != null) {
            this.problem = wrong;
            if (this.shown && !wrong.isEmpty()) {
               this.phone.note(wrong);
            }
         }

         this.changed();
      } else if (this.me == null && System.currentTimeMillis() - this.asked > 3000L) {
         this.asked = System.currentTimeMillis();
         this.open.clear();
         this.ask("hello", null, a -> {
            if (a.has("me")) {
               this.me = a.get("name").getAsString();
               this.id = a.get("me").getAsString();
               this.canSeen = a.has("seen");
               this.server = a.has("version") ? a.get("version").getAsInt() : 1;
               if (this.get("quiet-away", "no").equals("yes")) {
                  // Changed while away from the server, so the server does not know it yet.
                  this.order("quiet", "on", this.get("quiet", "off").equals("on"));
                  this.set("quiet-away", "no", false);
               } else {
                  this.set("quiet", a.get("quiet").getAsBoolean() ? "on" : "off", false);
               }

               this.refresh();
               if (this.shown) {
                  this.phone.again();
               }

               String[] left = this.link.unsent();
               if (left != null) {
                  this.outbox.addFirst(left);
               }

               for (String[] text = this.outbox.poll(); text != null; text = this.outbox.poll()) {
                  this.send(text[0], text[1]);
               }

               this.ask("people", null, p -> {
                  if (p.has("people")) {
                     this.people = list(p.getAsJsonArray("people"), Host.Person.class);
                  }
               });
            }
         });
      }
   }

   /** Asks for the chat list, at most once in 200 ms, however many messages come in. */
   private void refresh() {
      if (!this.refreshing) {
         this.refreshing = true;
         this.thread.schedule(() -> this.safe(() -> {
            this.refreshing = false;
            if (this.home) {
               this.ask("chats", null, a -> {
                  if (a.has("chats")) {
                     this.chats = list(a.getAsJsonArray("chats"), Host.Chat.class);
                  }
               });
            }
         }), 200L, TimeUnit.MILLISECONDS);
      }
   }

   /** A message in the chat on the screen is a message read. */
   private void seen(String chat) {
      if (this.shown && chat.equals(this.phone.reading())) {
         if (this.canSeen) {
            this.order("seen", "chat", chat);
         } else {
            this.open(chat);
         }
      }
   }

   private static <T> List<T> list(JsonArray from, Class<T> type) {
      List<T> all = new ArrayList<>();
      from.forEach(e -> all.add((T)GSON.fromJson(e, type)));
      return all;
   }

   private static JsonObject with(Object... pairs) {
      JsonObject o = new JsonObject();

      for (int i = 0; i < pairs.length; i += 2) {
         o.add((String)pairs[i], GSON.toJsonTree(pairs[i + 1]));
      }

      return o;
   }

   private void ask(String what, JsonObject more, Consumer<JsonObject> answer) {
      JsonObject o = more == null ? new JsonObject() : more;
      o.addProperty("n", ++this.number);
      o.addProperty("do", what);
      this.open.put(this.number, answer);
      this.game.send(GSON.toJson(o).getBytes(StandardCharsets.UTF_8));
   }

   private void order(String what, Object... pairs) {
      this.ask(what, with(pairs), a -> {});
   }

   void json(byte[] data) {
      this.run(() -> {
         JsonObject o;
         try {
            o = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
         } catch (IllegalStateException | JsonParseException var4) {
            return;
         }

         if (o.has("n")) {
            Consumer<JsonObject> to = this.open.remove(o.get("n").getAsInt());
            if (to != null) {
               if (o.has("error")) {
                  this.phone.note(o.get("error").getAsString());
               }

               to.accept(o);
            }
         } else if (o.has("event")) {
            this.event(o);
         }

         this.changed();
      });
   }

   private void event(JsonObject o) {
      String var2 = o.get("event").getAsString();
      switch (var2) {
         case "message":
            String chat = o.get("chat").getAsString();
            Host.Line line = (Host.Line)GSON.fromJson(o.get("line"), Host.Line.class);
            List<Host.Line> known = this.lines.get(chat);
            if (known != null) {
               this.lines.put(chat, Stream.concat(known.stream(), Stream.of(line)).toList());
            }

            this.refresh();
            this.writing.remove(chat);
            if (line.kind().equals("s") && this.groups.containsKey(chat)) {
               this.loadGroup(chat);
            }

            if (!line.mine()) {
               this.seen(chat);
               this.message(chat, o.get("name").getAsString(), line.kind().equals("p") ? "Photo" : line.text());
            }
            break;
         case "typing":
            this.writing.put(o.get("chat").getAsString(), System.currentTimeMillis());
            break;
         case "read":
            this.reads.merge(o.get("chat").getAsString(), o.get("time").getAsLong(), Math::max);
            break;
         case "deleted":
            long time = o.get("time").getAsLong();
            this.lines.computeIfPresent(o.get("chat").getAsString(), (id, all) -> all.stream().filter(l -> l.time() != time).toList());
            this.refresh();
            break;
         case "gone":
            String left = o.get("chat").getAsString();
            this.lines.remove(left);
            this.groups.remove(left);
            this.chats = this.chats.stream().filter(c -> !c.id().equals(left)).toList();
            this.phone.gone(left);
            this.refresh();
            break;
         case "online":
            Host.Person p = (Host.Person)GSON.fromJson(o, Host.Person.class);
            this.people = Stream.concat(this.people.stream().filter(q -> !q.id().equals(p.id())), Stream.of(p))
               .sorted(Comparator.<Host.Person, Boolean>comparing(q -> !q.online()).thenComparing(q -> q.name().toLowerCase()))
               .toList();
            this.chats = this.chats
               .stream()
               .map(c -> c.id().equals(p.id()) ? new Host.Chat(c.id(), c.name(), p.online(), c.unread(), c.time(), c.last(), c.mine(), c.group()) : c)
               .toList();
            this.heads.remove(p.id());
            break;
         case "call":
            this.call(o);
            break;
         case "note":
            this.phone.note(o.get("text").getAsString());
            break;
         case "open":
            this.game.open();
      }
   }

   private void message(String chat, String name, String text) {
      if (!this.get("quiet", "off").equals("on")) {
         this.phone.message(chat, name, text);
         this.sound("message");
      }
   }

   private void call(JsonObject o) {
      String state = o.get("state").getAsString();
      boolean video = o.get("video").getAsBoolean();
      long since = o.has("seconds") ? System.currentTimeMillis() - o.get("seconds").getAsLong() * 1000L : 0L;
      boolean before = this.call != null && this.call.state().equals("on");
      if (state.equals("on") && before) {
         since = this.call.since();
      }

      this.call = new Host.Call(
         state,
         o.get("id").getAsString(),
         o.get("name").getAsString(),
         video,
         since,
         o.get("camera").getAsBoolean(),
         o.get("muted").getAsBoolean(),
         o.has("why") ? o.get("why").getAsString() : ""
      );
      if (state.equals("on") && !before) {
         this.film.live(true);
         this.order("camera", "on", this.cam != Host.Cam.OFF);
         if (this.muted) {
            this.order("mute", "on", true);
         }
      } else if (state.equals("ended")) {
         Host.Call old = this.call;
         this.end();
         this.refresh();
         this.thread.schedule(() -> this.run(() -> {
            if (this.call == old) {
               this.call = null;
               if (this.shown) {
                  this.phone.again();
               }

               this.changed();
            }
         }), 2L, TimeUnit.SECONDS);
      }
   }

   private void end() {
      this.film.live(false);
      this.muted = false;
      this.game.mute(false);
      this.film(Host.Cam.OFF);
   }

   private void idle() {
      if (!this.shown && (this.call == null || this.call.state().equals("ended"))) {
         this.film(Host.Cam.OFF);
      }
   }

   @Override
   public double zoom() {
      return this.zoom;
   }

   @Override
   public void zoom(double to) {
      this.zoom = Math.clamp(to, 1.0, 4.0);
      this.lens();
   }

   private void lens() {
      this.film.zoom(this.zoom);
      this.game.camera(this.zoom, this.get("smooth", "on").equals("on"));
   }

   private void film(Host.Cam to) {
      if (this.cam != to) {
         this.cam = to;
         if (to == Host.Cam.OFF) {
            this.zoom = 1.0;
         }

         this.lens();
         this.film.cam(to);
         this.game.cam(to);
         if (this.call != null && !this.call.state().equals("ended")) {
            this.order("camera", "on", to != Host.Cam.OFF);
         }
      }
   }

   void webcamGone(String why) {
      this.input(p -> {
         p.note(why);
         if (this.cam == Host.Cam.WEBCAM) {
            this.film(this.call != null && !this.call.state().equals("ended") ? Host.Cam.SELFIE : Host.Cam.OFF);
         }
      });
   }

   void photoPart(byte[] data) {
      this.run(() -> {
         if (data.length > 18 && data.length <= 28018) {
            String id = HexFormat.of().formatHex(data, 0, 16);
            int part = data[16];
            int count = data[17];
            if (count >= 1 && count <= 8 && part >= 0 && part < count && this.photos.containsKey(id) && this.photos.get(id) == null) {
               byte[][] all = this.coming.compute(id, (k, v) -> (byte[][])(v != null && v.length == count ? v : new byte[count][]));
               all[part] = Arrays.copyOfRange(data, 18, data.length);
               if (Arrays.stream(all).allMatch(p -> p != null)) {
                  this.coming.remove(id);
                  ByteBuffer whole = ByteBuffer.allocate(Arrays.stream(all).mapToInt(p -> p.length).sum());
                  Arrays.stream(all).forEach(whole::put);
                  this.photos.put(id, Pictures.read(whole.array()));
                  this.changed();
               }
            }
         }
      });
   }

   @Override
   public String me() {
      return this.home ? this.me : this.game.name();
   }

   @Override
   public String noCalls() {
      return !this.home ? "Calls work on AKHU SMP only." : (this.me == null ? "Connecting..." : null);
   }

   @Override
   public List<Host.Chat> chats() {
      return this.home ? this.chats : this.link.chats();
   }

   @Override
   public List<Host.Person> people() {
      return this.home ? this.people : this.link.people();
   }

   @Override
   public List<Host.Line> lines(String chat) {
      return this.home ? this.lines.get(chat) : this.link.lines(chat);
   }

   @Override
   public void open(String chat) {
      if (!this.home) {
         this.link.open(chat);
      } else {
         this.ask("open", with("chat", chat), a -> {
            if (a.has("lines")) {
               List<Host.Line> fresh = list(a.getAsJsonArray("lines"), Host.Line.class);
               if (a.has("read")) {
                  this.reads.merge(chat, a.get("read").getAsLong(), Math::max);
               }

               List<Host.Line> known = this.lines.getOrDefault(chat, List.of());
               long from = fresh.isEmpty() ? Long.MAX_VALUE : fresh.getFirst().time();
               this.lines.put(chat, Stream.concat(known.stream().filter(l -> l.time() < from), fresh.stream()).toList());
               this.refresh();
            }
         });
      }
   }

   @Override
   public String noExtras() {
      if (!this.home) {
         return "This works on AKHU SMP only.";
      } else {
         return this.me == null ? "Connecting..." : (this.server < 2 ? "This needs a newer server." : null);
      }
   }

   @Override
   public long read(String chat) {
      return this.home ? this.reads.getOrDefault(chat, 0L) : 0L;
   }

   @Override
   public boolean writes(String chat) {
      return this.home && System.currentTimeMillis() - this.writing.getOrDefault(chat, 0L) < 4000L;
   }

   @Override
   public void typing(String chat) {
      long now = System.currentTimeMillis();
      if (now - this.typed > 2000L && this.noExtras() == null && !chat.equals(Link.ALL) && this.chats.stream().noneMatch(c -> c.group() && c.id().equals(chat))) {
         this.typed = now;
         this.order("typing", "chat", chat);
      }
   }

   private boolean extras() {
      if (this.noExtras() != null) {
         this.phone.note(this.noExtras());
      }

      return this.noExtras() == null;
   }

   @Override
   public void deleteLine(String chat, long time) {
      if (this.extras()) {
         this.order("delete", "chat", chat, "time", time);
      }
   }

   @Override
   public void sendPlace(String chat) {
      if (this.extras()) {
         this.order("where", "to", chat);
      }
   }

   @Override
   public List<Host.Recent> calls() {
      return this.home ? this.calls : List.of();
   }

   @Override
   public void loadCalls() {
      if (this.noExtras() == null) {
         this.ask("calls", null, a -> {
            if (a.has("calls")) {
               this.calls = list(a.getAsJsonArray("calls"), Host.Recent.class);
            }
         });
      }
   }

   @Override
   public Host.Group group(String chat) {
      return this.groups.get(chat);
   }

   @Override
   public void loadGroup(String chat) {
      if (this.noExtras() == null) {
         this.ask("group", with("chat", chat), a -> {
            if (a.has("members")) {
               this.groups.put(chat, GSON.fromJson(a, Host.Group.class));
            }
         });
      }
   }

   @Override
   public void newGroup(String name, List<String> members, Consumer<String> made) {
      if (this.extras()) {
         this.ask("group-new", with("name", name, "members", members), a -> {
            if (a.has("chat")) {
               String id = a.get("chat").getAsString();
               if (this.chats.stream().noneMatch(c -> c.id().equals(id))) {
                  this.chats = Stream.concat(Stream.of(new Host.Chat(id, name, false, 0, System.currentTimeMillis(), "", true, true)), this.chats.stream()).toList();
               }

               made.accept(id);
            }
         });
      }
   }

   @Override
   public void groupAdd(String chat, String who) {
      if (this.extras()) {
         this.ask("group-add", with("chat", chat, "who", who), a -> this.loadGroup(chat));
      }
   }

   @Override
   public void groupRemove(String chat, String who) {
      if (this.extras()) {
         this.order("group-remove", "chat", chat, "who", who);
      }
   }

   @Override
   public void groupLeave(String chat) {
      this.groupRemove(chat, this.id);
   }

   @Override
   public void older(String chat) {
      List<Host.Line> known = this.lines.get(chat);
      if (this.home && known != null && !known.isEmpty() && this.older.putIfAbsent(chat, true) == null) {
         this.ask(
            "open",
            with("chat", chat, "before", known.getFirst().time()),
            a -> {
               if (a.has("lines") && !a.getAsJsonArray("lines").isEmpty()) {
                  this.lines
                     .put(
                        chat,
                        Stream.concat(list(a.getAsJsonArray("lines"), Host.Line.class).stream(), this.lines.getOrDefault(chat, List.of()).stream()).toList()
                     );
                  this.older.remove(chat);
               }
            }
         );
      }
   }

   @Override
   public void send(String chat, String text) {
      if (this.home) {
         this.ask("send", with("to", chat, "text", text), a -> {
            if (a.has("error")) {
               this.phone.restore(chat, text);
            } else {
               this.open(chat);
            }
         });
      } else {
         this.outbox.add(new String[]{chat, text});
      }
   }

   @Override
   public void sendPhoto(String chat, String photo) {
      if (!this.home) {
         this.phone.note("Photos work on AKHU SMP only.");
      } else {
         try {
            byte[] data = Files.readAllBytes(this.photoFile(photo));
            int count = (data.length + 28000 - 1) / 28000;

            for (int i = 0; i < count; i++) {
               byte[] part = Arrays.copyOfRange(data, i * 28000, Math.min(data.length, (i + 1) * 28000));
               this.game.sendPhoto(ByteBuffer.allocate(18 + part.length).put(HexFormat.of().parseHex(photo)).put((byte)i).put((byte)count).put(part).array());
            }

            this.order("photo", "to", chat, "photo", photo);
         } catch (IOException var7) {
            this.phone.note("This photo is gone.");
         }
      }
   }

   @Override
   public BufferedImage head(String id) {
      if (!this.heads.containsKey(id)) {
         this.heads.put(id, null);
         this.game.head(id, (image, sure) -> this.run(() -> {
            this.heads.put(id, this.savedHead(id, image, sure));
            this.changed();
         }));
      }

      return this.heads.get(id);
   }

   private BufferedImage savedHead(String id, BufferedImage image, boolean sure) {
      try {
         Path file = this.folder.resolve("heads").resolve(UUID.fromString(id) + ".png");
         if (image == null || !sure) {
            return Files.exists(file) ? ImageIO.read(file.toFile()) : image;
         }

         Files.createDirectories(file.getParent());
         ImageIO.write(image, "png", file.toFile());
      } catch (IllegalArgumentException | IOException var5) {
         AkhuPhoneMod.LOG.debug("Head", var5);
      }

      return image;
   }

   private static boolean ours(String photo) {
      return photo.matches("[0-9a-f]{32}");
   }

   private Path photoFile(String photo) throws IOException {
      if (!ours(photo)) {
         throw new IOException("Not a photo name");
      } else {
         return this.folder.resolve("photos").resolve(photo + ".jpg");
      }
   }

   @Override
   public BufferedImage photo(String photo) {
      if (ours(photo) && !this.photos.containsKey(photo)) {
         this.photos.put(photo, null);

         try {
            if (Files.exists(this.photoFile(photo))) {
               this.photos.put(photo, Pictures.read(Files.readAllBytes(this.photoFile(photo))));
            } else if (this.home) {
               this.order("get", "photo", photo);
            }
         } catch (IOException var3) {
            AkhuPhoneMod.LOG.debug("Photo", var3);
         }

         return this.photos.get(photo);
      } else {
         return this.photos.get(photo);
      }
   }

   @Override
   public List<String> gallery() {
      if (this.gallery == null) {
         try (Stream<Path> files = Files.list(this.folder.resolve("photos"))) {
            this.gallery = files.filter(f -> f.toString().endsWith(".jpg"))
               .sorted(Comparator.<Path, Long>comparing(f -> f.toFile().lastModified()).reversed())
               .map(f -> f.getFileName().toString().replace(".jpg", ""))
               .filter(App::ours)
               .toList();
         } catch (IOException var6) {
            this.gallery = List.of();
         }
      }

      return this.gallery;
   }

   @Override
   public void takePhoto() {
      this.game.photo(image -> this.run(() -> {
         byte[] name = new byte[16];
         ThreadLocalRandom.current().nextBytes(name);
         String id = HexFormat.of().formatHex(name);

         try {
            if (image == null) {
               throw new IOException("No picture");
            }

            Files.write(this.photoFile(id), Pictures.jpeg(image, 0.85F, 204800));
            this.photos.put(id, image);
            this.gallery = null;
         } catch (IOException var5) {
            this.phone.note("The photo did not work.");
         }

         this.changed();
      }));
   }

   @Override
   public void deletePhoto(String photo) {
      try {
         Files.deleteIfExists(this.photoFile(photo));
      } catch (IOException var3) {
         this.phone.note("The photo cannot be deleted.");
      }

      this.photos.remove(photo);
      this.gallery = null;
   }

   @Override
   public Host.Call call() {
      return this.call;
   }

   @Override
   public void call(String id, boolean video) {
      if (this.noCalls() != null) {
         this.phone.note(this.noCalls());
      } else {
         this.film(video ? Host.Cam.SELFIE : Host.Cam.OFF);
         this.ask("call", with("to", id, "video", video), a -> this.thread.schedule(() -> this.safe(() -> {
            // The other one is offline or busy: do not keep filming for nothing.
            if (video && this.call == null && this.cam == Host.Cam.SELFIE) {
               this.film(Host.Cam.OFF);
               this.changed();
            }
         }), 1L, TimeUnit.SECONDS));
      }
   }

   @Override
   public void answer() {
      if (this.call != null && this.call.state().equals("ringing")) {
         this.film(this.call.video() ? Host.Cam.SELFIE : Host.Cam.OFF);
         this.order("answer");
      }
   }

   @Override
   public void hangup() {
      this.order("hangup");
   }

   @Override
   public boolean muted() {
      return this.muted;
   }

   @Override
   public void mute(boolean on) {
      this.muted = on;
      this.game.mute(on);
      this.order("mute", "on", on);
   }

   @Override
   public Host.Cam cam() {
      return this.cam;
   }

   @Override
   public void cam(Host.Cam to) {
      if (to != Host.Cam.WEBCAM || this.shown && this.hasWebcam()) {
         this.film(to);
      }
   }

   @Override
   public boolean hasWebcam() {
      if (this.webcam == null) {
         this.webcam = false;
         Thread t = new Thread(() -> {
            boolean has = this.game.hasWebcam();
            this.run(() -> {
               this.webcam = has;
               this.changed();
            });
         }, "AkhuPhone camera list");
         t.setDaemon(true);
         t.start();
      }

      return this.webcam;
   }

   @Override
   public List<String> microphones() {
      if (this.mics == null) {
         this.mics = Stream.concat(Stream.of("Standard"), this.game.microphones().stream()).toList();
      }

      return this.mics;
   }

   private Path file() {
      return this.folder.resolve("phone.properties");
   }

   @Override
   public String get(String key, String standard) {
      return this.saved.getProperty(key, standard);
   }

   @Override
   public void set(String key, String value) {
      this.set(key, value, true);
   }

   private void set(String key, String value, boolean tell) {
      if (!value.equals(this.saved.getProperty(key))) {
         this.saved.setProperty(key, value);

         try (Writer out = Files.newBufferedWriter(this.file())) {
            this.saved.store(out, null);
         } catch (IOException var9) {
            AkhuPhoneMod.LOG.warn("The phone settings cannot be saved", var9);
         }

         if (key.equals("smooth")) {
            this.lens();
         }

         if (key.equals("quiet") && tell) {
            if (this.home) {
               this.order("quiet", "on", value.equals("on"));
            } else {
               this.set("quiet-away", "yes", false);
            }
         }

         this.voice();
      }
   }

   private void voice() {
      float volume;
      try {
         volume = Math.clamp(Float.parseFloat(this.get("volume", "100")) / 100.0F, 0.0F, 1.0F);
      } catch (NumberFormatException var3) {
         volume = 1.0F;
      }

      String mic = this.get("microphone", "Standard");
      this.game.voice(this.get("speaker", "on").equals("on"), volume, mic.equals("Standard") ? "" : mic);
   }

   @Override
   public void sound(String name) {
      if (this.get("sound", "on").equals("on")) {
         this.game.sound(name);
      }
   }

   interface Game {
      boolean home();

      String name();

      void send(byte[] var1);

      void sendPhoto(byte[] var1);

      void cam(Host.Cam var1);

      void photo(Consumer<BufferedImage> var1);

      void head(String var1, BiConsumer<BufferedImage, Boolean> var2);

      void mute(boolean var1);

      void voice(boolean var1, float var2, String var3);

      List<String> microphones();

      boolean hasWebcam();

      void sound(String var1);

      void open();

      default void camera(double zoom, boolean smooth) {
      }
   }
}
