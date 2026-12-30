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
   private static final int PARTS = 12;
   /** What a server before version 6 takes. */
   private static final int OLD_PARTS = 80;
   /** Milliseconds between two parts of a video: 700 KB a second. */
   private static final long EACH = 40L;
   private final Deque<Upload> uploads = new ArrayDeque<>();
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
   private final BufferedImage screen = Phone.screen();
   private final Properties saved = new Properties();
   private ScheduledFuture<?> next;
   private volatile boolean shown;
   private double zoom = 1.0;
   private volatile boolean typing;
   private volatile boolean plays;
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
   private boolean canChess;
   private final ChessClient chessClient = new ChessClient((request, answer) -> this.ask("chess", request, answer));
   private boolean wide;
   private final Recorder recorder = new Recorder();
   private final Map<String, Clip> clips = new LinkedHashMap<String, Clip>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Clip> eldest) {
         return this.size() > 8;
      }
   };
   private final java.util.Set<String> waiting = new java.util.HashSet<>();
   private String wanted = "";
   private String playing = "";
   private long playedFrom;
   private int piece;
   private BufferedImage frame;
   private int server = 1;
   private Host.Friends friends = Host.Friends.NONE;
   private final Map<UUID, Integer> holds = new java.util.concurrent.ConcurrentHashMap<>();
   private volatile int holding;
   private int told;
   private final java.util.concurrent.ConcurrentLinkedQueue<Noise> noises = new java.util.concurrent.ConcurrentLinkedQueue<>();
   private final java.util.concurrent.atomic.AtomicBoolean carrying = new java.util.concurrent.atomic.AtomicBoolean();
   private volatile boolean carries;
   private List<String> speakers;
   private long typed;
   private List<Host.Recent> calls = List.of();
   private String id = "";
   private final Map<String, Host.Group> groups = new HashMap<>();
   private final Map<String, Long> reads = new HashMap<>();
   private final Map<String, Long> writing = new HashMap<>();
   private boolean refreshing;
   private Host.Cam cam = Host.Cam.OFF;
   private List<String> gallery;

   /** A sound of the game: its name, how loud it is here, and its pitch. */
   record Noise(String name, float loud, float pitch) {
   }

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
         return this.size() > 12;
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
      this.film.filter(this.get("filter", "none"));
      this.film.recorder(this.recorder::picture);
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

   boolean plays() {
      return this.plays;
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
            this.mics = this.speakers = null;
            p.open();
         } else {
            p.close();
         }

         this.link.watch(yes && !this.home);
         this.idle();
         this.hold();
      });
   }

   void use(Secret key) {
      this.run(() -> this.link.use(key));
   }

   void visit() {
      this.run(() -> {
         this.me = null;
         this.canChess = false;
         this.chessClient.reset();
         this.asked = 0L;
         this.open.clear();
         this.chats = List.of();
         this.people = List.of();
         this.lines.clear();
         this.older.clear();
         this.coming.clear();
         this.uploads.clear();
         this.heads.clear();
         this.groups.clear();
         this.reads.clear();
         this.writing.clear();
         this.calls = List.of();
         this.friends = Host.Friends.NONE;
         this.holds.clear();
         this.waiting.clear();
         this.recordDrop();
         this.stopPlaying();
         this.told = 0;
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

   /** The mouse moves up to a thousand times a second, so the phone is drawn again only when something changes. */
   void hover(int x, int y) {
      this.run(() -> {
         if (this.phone.hover(x, y)) {
            this.changed();
         }
      });
   }

   private void paint() {
      long start = System.nanoTime();
      this.ringing = this.call != null && this.call.state().equals("ringing");
      this.carries = this.home && this.server >= 4 && this.call != null && this.call.state().equals("on") && !this.muted && this.get("callsounds", "on").equals("on");
      this.small = this.call != null && (this.call.state().equals("on") || this.call.state().equals("calling"));
      int wait = 250;

      try {
         if (this.shown || this.small) {
            wait = Math.clamp((long)this.phone.paint(this.screen), 10, 1000);
            this.glass.screen(this.screen, this.phone.video(), this.get("case", "E02020"));
         }

         if (this.wide != this.phone.wide()) {
            this.wide = this.phone.wide();
            this.game.wide(this.wide);
         }

         this.typing = this.phone.typing();
         this.plays = this.phone.plays();
         this.glass.banner(this.phone.banner());
      } finally {
         // One bad picture must not freeze the phone.
         long spent = (System.nanoTime() - start) / 1000000L;
         this.next = this.thread.schedule(() -> this.safe(this::paint), Math.max(1L, wait - spent), TimeUnit.MILLISECONDS);
      }
   }

   private void tick() {
      boolean now = this.game.home();
      if (now != this.home) {
         this.home = now;
         if (now) this.me = null;
         this.canChess = false;
         this.chessClient.reset();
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
         this.ask("hello", with("v", 4, "chess", true), a -> {
            if (a.has("me")) {
               this.me = a.get("name").getAsString();
               this.id = a.get("me").getAsString();
               this.canSeen = a.has("seen");
               this.canChess = a.has("chess") && a.get("chess").getAsBoolean();
               if (a.has("chessInvites") && !this.get("quiet", "off").equals("on")) {
                  for (var invite : a.getAsJsonArray("chessInvites")) {
                     JsonObject invitation = invite.getAsJsonObject();
                     this.phone.message("@" + invitation.get("chat").getAsString(), invitation.get("name").getAsString(), uz.akhu.phone.mod.ui.ChessWords.t("Chess invitation"));
                  }
               }
               this.server = a.has("version") ? a.get("version").getAsInt() : 1;
               if (this.get("quiet-away", "no").equals("yes")) {
                  // Changed while away from the server, so the server does not know it yet.
                  this.order("quiet", "on", this.get("quiet", "off").equals("on"));
                  this.set("quiet-away", "no", false);
               } else {
                  this.set("quiet", a.get("quiet").getAsBoolean() ? "on" : "off", false);
               }

               this.refresh();
               this.loadFriends();
               if (a.has("holds")) {
                  a.getAsJsonObject("holds").entrySet().forEach(e -> this.holds.put(UUID.fromString(e.getKey()), e.getValue().getAsInt()));
               }

               this.hold();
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
               this.message(chat, o.get("name").getAsString(), Phone.words(line));
            }
            break;
         case "chess":
            String chessChat = o.get("chat").getAsString();
            this.chessClient.invalidate(chessChat);
            String chessAction = o.get("action").getAsString();
            if ((chessAction.equals("invite") || chessAction.equals("move")) && !this.get("quiet", "off").equals("on")) {
               this.phone.message("@" + chessChat, o.get("name").getAsString(), uz.akhu.phone.mod.ui.ChessWords.t(chessAction.equals("invite") ? "Chess invitation" : "Your turn in chess"));
               this.sound("message");
            }
            break;
         case "noise":
            if (this.call != null && this.call.state().equals("on") && this.get("callsounds", "on").equals("on") && this.get("speaker", "on").equals("on")) {
               float loud = this.level();
               for (var one : o.getAsJsonArray("s")) {
                  JsonArray s = one.getAsJsonArray();
                  this.game.noise(new Noise(s.get(0).getAsString(), Math.clamp(s.get(1).getAsFloat(), 0.0F, 1.0F) * loud, s.get(2).getAsFloat()));
               }
            }
            break;
         case "hold":
            this.holds.put(UUID.fromString(o.get("id").getAsString()), o.get("how").getAsInt());
            break;
         case "friends":
            this.loadFriends();
            String did = o.get("what").getAsString();
            if (!did.equals("gone") && !this.get("quiet", "off").equals("on")) {
               this.phone.asked(o.get("id").getAsString(), o.get("name").getAsString(), did.equals("yes"));
               this.sound("message");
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
            if (!p.online()) {
               this.holds.remove(UUID.fromString(p.id()));
            }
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

      if (!state.equals("ended")) {
         this.recordDrop();
         this.stopPlaying();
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
      // A webcam cannot see more than it sees.
      this.zoom = Math.clamp(to, this.cam == Host.Cam.WEBCAM ? 1.0 : 0.5, 4.0);
      this.lens();
   }

   private void lens() {
      this.film.zoom(this.zoom);
      this.game.camera(this.zoom, this.get("smooth", "on").equals("on"));
   }

   private void film(Host.Cam to) {
      if (this.cam != to) {
         this.cam = to;
         if (to == Host.Cam.OFF || to == Host.Cam.WEBCAM && this.zoom < 1.0) {
            this.zoom = 1.0;
         }

         this.hold();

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
         if (data.length <= 18 || data.length > 28018) {
            return;
         }

         String id = HexFormat.of().formatHex(data, 0, 16);
         int part = data[16] & 255;
         int count = data[17] & 255;
         boolean clip = this.waiting.contains(id);
         boolean photo = this.photos.containsKey(id) && this.photos.get(id) == null && count <= PARTS;
         if (count < 1 || count > Clip.PARTS || part >= count || !clip && !photo) {
            return;
         }

         byte[][] all = this.coming.compute(id, (k, v) -> (byte[][])(v != null && v.length == count ? v : new byte[count][]));
         all[part] = Arrays.copyOfRange(data, 18, data.length);
         if (Arrays.stream(all).allMatch(p -> p != null)) {
            this.coming.remove(id);
            ByteBuffer whole = ByteBuffer.allocate(Arrays.stream(all).mapToInt(p -> p.length).sum());
            Arrays.stream(all).forEach(whole::put);
            if (clip) {
               this.arrived(id, Clip.read(whole.array()));
            } else {
               this.photos.put(id, Pictures.read(whole.array()));
            }

            this.changed();
         }
      });
   }

   private void arrived(String id, Clip clip) {
      this.waiting.remove(id);
      if (clip == null) {
         this.phone.note("This recording cannot be played.");
      } else {
         this.clips.put(id, clip);
         this.photos.remove(id);
         if (this.wanted.equals(id)) {
            this.play(id);
         }
      }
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
         return this.me == null ? "Connecting..." : (this.server < 3 ? "This needs a newer server." : null);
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

   /** Whether the sounds of the game go to the one on the other end right now. */
   boolean carries() {
      return this.carries;
   }

   /** Called for every sound the player hears. A few of them travel together. */
   void noise(Noise noise) {
      this.noises.add(noise);
      if (this.carrying.compareAndSet(false, true)) {
         try {
            this.thread.schedule(() -> this.safe(this::carry), 60L, TimeUnit.MILLISECONDS);
         } catch (RejectedExecutionException e) {
            this.noises.clear();
         }
      }
   }

   private void carry() {
      this.carrying.set(false);
      Map<String, Noise> loudest = new LinkedHashMap<>();
      for (Noise noise = this.noises.poll(); noise != null; noise = this.noises.poll()) {
         loudest.merge(noise.name(), noise, (a, b) -> a.loud() >= b.loud() ? a : b);
      }

      if (this.carries && !loudest.isEmpty()) {
         JsonArray all = new JsonArray();
         loudest.values().stream().sorted(Comparator.comparing(noise -> -noise.loud())).limit(10L).forEach(noise -> {
            JsonArray one = new JsonArray();
            one.add(noise.name());
            one.add(Math.round(noise.loud() * 100.0F) / 100.0F);
            one.add(Math.round(noise.pitch() * 100.0F) / 100.0F);
            all.add(one);
         });
         JsonObject o = new JsonObject();
         o.addProperty("do", "noise");
         o.add("s", all);
         this.game.send(GSON.toJson(o).getBytes(StandardCharsets.UTF_8));
      }
   }

   /** How somebody holds a phone: 0 not at all, 1 looking at it, 2 for a selfie. */
   int holds(UUID who) {
      return this.holds.getOrDefault(who, 0);
   }

   int holding() {
      return this.holding;
   }

   /** Lets the others see the phone in the hand. */
   private void hold() {
      this.holding = this.shown ? (this.cam == Host.Cam.SELFIE ? 2 : 1) : 0;
      if (this.holding != this.told && this.noExtras() == null) {
         this.told = this.holding;
         this.order("hold", "how", this.holding);
      }
   }

   @Override
   public String chess(String chat) {
      return this.home && this.canChess && this.noExtras() == null ? this.chessClient.view(chat) : "";
   }

   @Override
   public void chess(String chat, String action, String from, String to, String promotion) {
      if (this.home && this.canChess && this.noExtras() == null) this.chessClient.send(chat, action, from, to, promotion);
   }

   private void loadFriends() {
      if (this.noExtras() == null) {
         this.ask("friends", null, a -> {
            if (a.has("requests")) {
               this.friends = GSON.fromJson(a, Host.Friends.class);
               this.set("onlyfriends", this.friends.onlyFriends() ? "on" : "off", false);
               this.set("hideseen", this.friends.hideSeen() ? "on" : "off", false);
            }
         });
      }
   }

   @Override
   public Host.Friends friends() {
      return this.home ? this.friends : Host.Friends.NONE;
   }

   @Override
   public void friend(String who, String what) {
      if (this.extras()) {
         this.ask("friend", with("who", who, "what", what), a -> this.loadFriends());
      }
   }

   @Override
   public void block(String who, boolean on) {
      if (this.extras()) {
         this.ask("block", with("who", who, "on", on), a -> this.loadFriends());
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
            boolean clip = this.isClip(photo);
         if (clip && this.server < 5) {
            this.phone.note("This needs a newer server.");
            return;
         }

         byte[] data = Files.readAllBytes(clip ? this.clipFile(photo) : this.photoFile(photo));
            int count = (data.length + 28000 - 1) / 28000;

            if (count > OLD_PARTS && this.server < 6) {
               this.phone.note("This needs a newer server.");
               return;
            }

            String kind = clip ? (this.clip(photo) != null && this.clip(photo).video() ? "v" : "a") : "p";
            this.uploads.add(new Upload(chat, photo, kind, data));
            if (this.uploads.size() == 1) {
               this.upload(this.uploads.peek(), 0);
            }

            if (count > PARTS) {
               this.phone.note("Sending the video...");
            }
         } catch (IOException var7) {
            this.phone.note("This photo is gone.");
         }
      }
   }

   /** Something on its way to the server. */
   private record Upload(String chat, String photo, String kind, byte[] data) {
   }

   /** The first parts go at once, the others one by one, so that chats and calls get through between them. */
   private void upload(Upload what, int from) {
      if (this.uploads.peek() != what) {
         return;
      }

      int count = (what.data.length + PART - 1) / PART;
      int to = Math.min(count, from == 0 ? PARTS : from + 1);
      for (int i = from; i < to; i++) {
         byte[] part = Arrays.copyOfRange(what.data, i * PART, Math.min(what.data.length, (i + 1) * PART));
         this.game.sendPhoto(ByteBuffer.allocate(18 + part.length).put(HexFormat.of().parseHex(what.photo)).put((byte)i).put((byte)count).put(part).array());
      }

      if (to < count) {
         this.thread.schedule(() -> this.safe(() -> this.upload(what, to)), EACH, TimeUnit.MILLISECONDS);
      } else {
         this.uploads.poll();
         this.order("photo", "to", what.chat, "photo", what.photo, "kind", what.kind);
         if (!this.uploads.isEmpty()) {
            this.upload(this.uploads.peek(), 0);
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
            if (this.isClip(photo)) {
            Clip clip = this.clip(photo);
            this.photos.put(photo, clip == null ? null : clip.first());
         } else if (Files.exists(this.photoFile(photo))) {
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
            this.gallery = files.filter(f -> f.toString().endsWith(".jpg") || f.toString().endsWith(".clip"))
               .sorted(Comparator.<Path, Long>comparing(f -> f.toFile().lastModified()).reversed())
               .map(f -> f.getFileName().toString().replace(".jpg", "").replace(".clip", ""))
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
      // A webcam picture has its filter already.
      String filter = this.cam == Host.Cam.WEBCAM ? "none" : this.get("filter", "none");
      this.game.photo(taken -> this.run(() -> {
         BufferedImage image = taken == null ? null : Filters.apply(taken, filter);
         byte[] name = new byte[16];
         ThreadLocalRandom.current().nextBytes(name);
         String id = HexFormat.of().formatHex(name);

         try {
            if (image == null) {
               throw new IOException("No picture");
            }

            Files.write(this.photoFile(id), Pictures.jpeg(image, 0.92F, 320000));
            this.photos.put(id, image);
            this.gallery = null;
         } catch (IOException var5) {
            this.phone.note("The photo did not work.");
         }

         this.changed();
      }));
   }

   private Path clipFile(String id) throws IOException {
      return this.photoFile(id).resolveSibling(id + ".clip");
   }

   @Override
   public boolean isClip(String id) {
      try {
         return this.clips.containsKey(id) || ours(id) && Files.exists(this.clipFile(id));
      } catch (IOException e) {
         return false;
      }
   }

   private Clip clip(String id) {
      if (!this.clips.containsKey(id) && this.isClip(id)) {
         try {
            Clip clip = Clip.read(Files.readAllBytes(this.clipFile(id)));
            if (clip != null) {
               this.clips.put(id, clip);
            }
         } catch (IOException e) {
            AkhuPhoneMod.LOG.debug("Clip", e);
         }
      }

      return this.clips.get(id);
   }

   @Override
   public int clipLength(String id) {
      Clip clip = this.clips.get(id);
      return clip == null ? -1 : clip.length;
   }

   @Override
   public void record(boolean video) {
      if (this.call != null && !this.call.state().equals("ended")) {
         this.phone.note("Not during a call.");
      } else if (!video && !this.extras()) {
         return;
      } else {
         this.stopPlaying();
         this.recorder.start(video);
         this.game.record(true);
      }
   }

   void recordVoice(byte[] packet) {
      this.recorder.voice(packet);
   }

   @Override
   public String recording() {
      return !this.recorder.on() ? "" : (this.recorder.video() ? "video" : "voice");
   }

   @Override
   public int recorded() {
      return this.recorder.time();
   }

   @Override
   public boolean recordFull() {
      return this.recorder.full();
   }

   @Override
   public void recordDrop() {
      if (this.recorder.on()) {
         this.recorder.stop();
         this.game.record(false);
      }
   }

   @Override
   public void recordEnd(Consumer<String> done) {
      byte[] data = this.recorder.stop();
      this.game.record(false);
      if (data == null) {
         this.phone.note("Too short, or no sound from the microphone.");
      } else {
         byte[] name = new byte[16];
         ThreadLocalRandom.current().nextBytes(name);
         String id = HexFormat.of().formatHex(name);

         try {
            Files.write(this.clipFile(id), data);
            this.gallery = null;
            done.accept(id);
         } catch (IOException e) {
            this.phone.note("The recording did not work.");
         }
      }
   }

   @Override
   public void play(String id) {
      if (this.call != null && !this.call.state().equals("ended")) {
         this.phone.note("Not during a call.");
         return;
      }

      Clip clip = this.clip(id);
      this.wanted = id;
      if (clip == null) {
         if (this.home && this.waiting.add(id)) {
            this.order("get", "photo", id);
         }
      } else {
         this.wanted = "";
         this.playing = id;
         this.playedFrom = System.currentTimeMillis();
         this.piece = 0;
         this.frame = clip.first();
         this.playOn(id, clip);
      }
   }

   private void playOn(String id, Clip clip) {
      if (this.playing.equals(id) && this.clips.get(id) == clip) {
         long now = System.currentTimeMillis() - this.playedFrom;
         byte[] picture = null;
         while (this.piece < clip.pieces.size() && clip.pieces.get(this.piece).time() <= now) {
            Clip.Piece next = clip.pieces.get(this.piece++);
            if (next.voice()) {
               this.game.hear(next.data());
            } else {
               picture = next.data();
            }
         }

         if (picture != null) {
            BufferedImage image = Pictures.read(picture);
            this.frame = image == null ? this.frame : image;
            this.changed();
         }

         if (now >= clip.length) {
            this.playing = "";
            this.changed();
         } else {
            this.thread.schedule(() -> this.safe(() -> this.playOn(id, clip)), 15L, TimeUnit.MILLISECONDS);
         }
      }
   }

   @Override
   public void stopPlaying() {
      this.playing = this.wanted = "";
   }

   @Override
   public String playing() {
      return this.playing;
   }

   @Override
   public double progress() {
      Clip clip = this.clips.get(this.playing);
      return clip == null ? 0.0 : Math.clamp((double)(System.currentTimeMillis() - this.playedFrom) / clip.length, 0.0, 1.0);
   }

   @Override
   public BufferedImage frame(String id) {
      return this.playing.equals(id) ? this.frame : this.photo(id);
   }

   @Override
   public void savePhoto(String photo) {
      try {
         Path to = this.game.pictures();
         Files.createDirectories(to);
         String name = "phone_" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss"));
         BufferedImage image = this.photos.get(photo);
         if (Files.exists(this.photoFile(photo))) {
            Files.copy(this.photoFile(photo), to.resolve(name + ".jpg"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         } else if (image != null) {
            Files.write(to.resolve(name + ".jpg"), Pictures.jpeg(image, 0.92F));
         } else {
            throw new IOException("Not loaded");
         }

         this.phone.note("Saved in the screenshots folder.");
      } catch (IOException e) {
         AkhuPhoneMod.LOG.warn("Saving a photo", e);
         this.phone.note("The photo cannot be saved.");
      }
   }

   @Override
   public void deletePhoto(String photo) {
      try {
         Files.deleteIfExists(this.photoFile(photo));
      Files.deleteIfExists(this.clipFile(photo));
      this.clips.remove(photo);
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
            if (video && (this.call == null || this.call.state().equals("ended")) && this.cam == Host.Cam.SELFIE) {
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
   public boolean inWorld() {
      return this.game.inWorld();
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

   @Override
   public List<String> speakers() {
      if (this.speakers == null) {
         this.speakers = Stream.concat(Stream.of("Standard"), this.game.speakers().stream()).toList();
      }

      return this.speakers;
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
      if (tell && (key.equals("onlyfriends") || key.equals("hideseen"))) {
         // The server keeps these two, so they cannot be changed without it.
         if (!this.extras()) {
            return;
         }

         this.order("privacy", key.equals("onlyfriends") ? "onlyFriends" : "hideSeen", value.equals("on"));
      }

      if (key.equals("filter")) {
         this.film.filter(value);
      }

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

   private float level() {
      try {
         return Math.clamp(Float.parseFloat(this.get("volume", "100")) / 100.0F, 0.0F, 1.0F);
      } catch (NumberFormatException e) {
         return 1.0F;
      }
   }

   private void voice() {
      float volume = this.level();
      String output = this.get("output", "Standard");

      String mic = this.get("microphone", "Standard");
      this.game.voice(this.get("speaker", "on").equals("on"), volume, mic.equals("Standard") ? "" : mic, output.equals("Standard") ? "" : output);
   }

   @Override
   public String version() {
      return this.game.version();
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

      void voice(boolean on, float loud, String microphone, String speaker);

      /** Plays a sound from the other end of a call. */
      void noise(Noise noise);

      List<String> speakers();

      List<String> microphones();

      boolean hasWebcam();

      default boolean inWorld() {
         return true;
      }

      void sound(String var1);

      void open();

      /** The folder for the screenshots of the game. */
      Path pictures();

      default String version() {
         return "";
      }

      /** Opens the microphone for a recording, or closes it. */
      void record(boolean on);

      /** Plays a piece of a recorded voice. */
      void hear(byte[] packet);

      /** Turns the phone and its cameras on their side, or back. */
      default void wide(boolean yes) {
      }

      default void camera(double zoom, boolean smooth) {
      }
   }
}
