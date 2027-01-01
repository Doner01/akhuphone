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
import java.nio.file.StandardCopyOption;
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
import uz.akhu.phone.mod.ui.Tones;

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
   private volatile boolean counts;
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
   /** Whether older messages of a chat are on their way (false) or there are none (true). */
   private final Map<String, Boolean> older = new HashMap<>();
   private final Deque<Link.Post> outbox = new ArrayDeque<>();
   private final Server21 server21 = new Server21(this);
   private String problem = "";
   private Host.Call call;
   private boolean muted;
   private boolean canSeen;
   private final LeadersClient leadersClient = new LeadersClient(this);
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
   private Sharp.Player sharp;
   private volatile boolean surfing;
   private volatile boolean surfs;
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
   private Tones.Tone trying;
   private List<String> gallery;

   /** A sound of the game: its name, how loud it is here, and its pitch. */
   record Noise(String name, float loud, float pitch) {
   }

   private volatile boolean unsaved;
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
      this.film.recorder(this.recorder::picture, this.recorder::video);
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
         this.server21.failed(var3);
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

   boolean surfing() {
      return this.shown && this.surfing;
   }

   boolean surfs() {
      return this.shown && this.surfs;
   }

   boolean counts() {
      return this.counts;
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
         this.leadersClient.reset();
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
         this.server21.visit();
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

   /** What is being written right now is finished first, so that no file is left half written. */
   void quit() {
      try {
         this.thread.execute(() -> {
            this.save();
            this.thread.shutdownNow();
         });
         this.thread.awaitTermination(2L, TimeUnit.SECONDS);
      } catch (RejectedExecutionException e) {
         return;
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }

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
         this.counts = this.phone.counts();
         this.surfing = this.phone.surfing();
         this.surfs = this.phone.surfs();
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
         this.leadersClient.reset();
         this.link.watch(this.shown && !this.home);
         if (this.shown && !this.home) {
            this.phone.again();
         }

         this.changed();
      }

      if (!this.home) {
         this.link.tick(true);
         if (!this.outbox.isEmpty() && !this.link.sending()) {
            this.link.send(this.outbox.poll());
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
         this.ask("hello", with("v", Link.VERSION, "chess", true), a -> {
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
               this.server21.hello(a);
               this.leadersClient.hello(a);
               if (a.has("holds")) {
                  a.getAsJsonObject("holds").entrySet().forEach(e -> this.holds.put(UUID.fromString(e.getKey()), e.getValue().getAsInt()));
               }

               this.hold();
               if (this.shown) {
                  this.phone.again();
               }

               Link.Post left = this.link.unsent();
               if (left != null) {
                  this.outbox.addFirst(left);
               }

               for (Link.Post post = this.outbox.poll(); post != null; post = this.outbox.poll()) {
                  if (post.act() == null) {
                     this.send(post.chat(), post.text());
                  } else {
                     this.act(post);
                  }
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

   static <T> List<T> list(JsonArray from, Class<T> type) {
      List<T> all = new ArrayList<>();
      from.forEach(e -> all.add((T)GSON.fromJson(e, type)));
      return all;
   }

   static JsonObject with(Object... pairs) {
      JsonObject o = new JsonObject();

      for (int i = 0; i < pairs.length; i += 2) {
         o.add((String)pairs[i], GSON.toJsonTree(pairs[i + 1]));
      }

      return o;
   }

   void ask(String what, JsonObject more, Consumer<JsonObject> answer) {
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
            // These change nothing on the screen, and in a call they come all the time.
            if (List.of("noise", "hold").contains(o.get("event").getAsString())) {
               return;
            }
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
                  this.game.noise(new Noise(s.get(0).getAsString(), Math.clamp(s.get(1).getAsFloat(), 0.0F, 1.0F) * Math.min(1.0F, loud), s.get(2).getAsFloat()));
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
            this.lines.computeIfPresent(o.get("chat").getAsString(), (id, all) -> all.stream().filter(l -> l.time() != time).map(l -> l.replyTo() == time ? l.unquoted() : l).toList());
            this.refresh();
            break;
         case "changed":
            Host.Line now = GSON.fromJson(o.get("line"), Host.Line.class);
            this.lines.computeIfPresent(o.get("chat").getAsString(), (id, all) -> all.stream().map(l -> l.time() == now.time() ? now : l).toList());
            break;
         case "news":
            this.loadNews();
            if (o.has("title") && !this.get("quiet", "off").equals("on")) {
               this.phone.told("@news", Phone.said("Server news"), o.get("title").getAsString());
               this.sound("message");
            }
            break;
         case "reports":
            this.server21.reported(o.get("count").getAsInt());
            this.phone.told("@reports", Phone.said("Reports"), Phone.said("A player reported a problem"));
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
      if (state.equals("ringing")) {
         this.ring(this.call, 0);
      } else if (state.equals("on") && !before) {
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

   /** Rings with the tone of this friend, note after note, until somebody answers or gives up. */
   private void ring(Host.Call of, int note) {
      if (this.call == of && !this.get("quiet", "off").equals("on")) {
         Tones.Tone tone = Tones.of(this, of.id());
         int wait = this.note(tone, note);
         this.thread.schedule(() -> this.safe(() -> this.ring(of, note + 1 < tone.notes().length ? note + 1 : 0)), wait, TimeUnit.MILLISECONDS);
      }
   }

   private int note(Tones.Tone tone, int note) {
      if (tone.notes()[note] >= 0) {
         this.sound("ring:" + tone.sound() + ":" + tone.notes()[note]);
      }

      return note + 1 < tone.notes().length ? tone.each() : Tones.PAUSE;
   }

   /** Plays a tone once, to choose one. A second one ends the first. */
   @Override
   public void tone(String id) {
      this.trying = Tones.byId(id);
      this.tryTone(this.trying, 0);
   }

   private void tryTone(Tones.Tone tone, int note) {
      if (this.trying == tone && this.shown && note < tone.notes().length) {
         int wait = this.note(tone, note);
         this.thread.schedule(() -> this.safe(() -> this.tryTone(tone, note + 1)), wait, TimeUnit.MILLISECONDS);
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
            this.loaded(id, whole.array());
            this.changed();
         }
      });
   }

   /** A photo or a recording is here. */
   private void loaded(String id, byte[] data) {
      if (this.waiting.contains(id) || data.length > 4 && data[0] == 'A' && data[1] == 'K' && data[2] == 'C') {
         this.arrived(id, Clip.read(data));
      } else {
         this.photos.put(id, Pictures.read(data));
      }
   }

   /** Asks for a photo or a recording: the server itself, or from elsewhere through the link. */
   private void fetch(String id) {
      if (this.home) {
         this.order("get", "photo", id);
      } else if (this.link.modern()) {
         this.link.file(id, data -> {
            if (data != null) {
               this.loaded(id, data);
            } else if (this.waiting.remove(id)) {
               this.phone.note("This recording cannot be played.");
            } else {
               // Perhaps only the connection was bad.
               this.thread.schedule(() -> this.safe(() -> this.photos.remove(id, null)), 20L, TimeUnit.SECONDS);
            }

            this.changed();
         });
      }
   }

   @Override
   public boolean loading(String id) {
      return this.waiting.contains(id);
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
               long from = fresh.isEmpty() ? Long.MIN_VALUE : fresh.getFirst().time();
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
   public String leaderProblem() { return this.leadersClient.problem(); }

   @Override
   public String leaders(String game) { return this.leadersClient.view(game); }

   @Override
   public void leaderScore(String game, long score) { this.leadersClient.score(game, score); }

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
      if (!this.home) {
         this.link.older(chat);
      } else if (known != null && !known.isEmpty() && this.older.putIfAbsent(chat, false) == null) {
         this.ask("open", with("chat", chat, "before", known.getFirst().time(), "count", 200), a -> {
            List<Host.Line> page = a.has("lines") ? list(a.getAsJsonArray("lines"), Host.Line.class) : null;
            if (page == null) {
               // The server was too busy. Without this the rest of the chat would never come.
               this.thread.schedule(() -> this.safe(() -> this.older.remove(chat)), 1L, TimeUnit.SECONDS);
            } else if (page.isEmpty()) {
               this.older.put(chat, true);
            } else {
               List<Host.Line> have = this.lines.getOrDefault(chat, List.of());
               long first = have.isEmpty() ? Long.MAX_VALUE : have.getFirst().time();
               this.lines.put(chat, Stream.concat(page.stream().filter(l -> l.time() < first), have.stream()).toList());
               this.older.remove(chat);
            }
         });
      }
   }

   @Override
   public boolean complete(String chat) {
      List<Host.Line> known = this.lines.get(chat);
      return this.home ? known != null && known.isEmpty() || this.older.getOrDefault(chat, false) : this.link.complete(chat);
   }

   @Override
   public boolean features21() {
      return this.home ? this.me != null && this.server >= Link.VERSION : this.link.modern();
   }

   @Override
   public String noServer() {
      return this.noExtras() != null ? this.noExtras() : (this.server < Link.VERSION ? "This needs a newer server." : null);
   }

   /** One of the actions of 2.1, straight to the server or through the link. */
   private void act(Link.Post post) {
      if (!this.home) {
         this.outbox.add(post);
      } else {
         this.ask(post.act().get("do").getAsString(), post.act().deepCopy(), a -> {
            if (!a.has("error")) {
               if (post.done() != null) {
                  post.done().run();
               }
            } else if (post.text() != null) {
               this.phone.restore(post.chat(), post.text());
            }
         });
      }
   }

   @Override
   public void reply(String chat, long time, String text) {
      this.act(new Link.Post(chat, text, with("do", "reply", "chat", chat, "time", time, "text", text), null));
   }

   @Override
   public void react(String chat, long time, String emoji) {
      this.act(new Link.Post(chat, null, with("do", "react", "chat", chat, "time", time, "emoji", emoji), null));
   }

   @Override
   public void forward(String chat, long time, String to) {
      this.act(new Link.Post(chat, null, with("do", "forward", "chat", chat, "time", time, "to", to), () -> this.phone.note("Forwarded")));
   }

   @Override
   public void sendSpot(String chat, Host.MapPoint spot) {
      this.spot(with("to", chat, "world", spot.world(), "x", spot.x(), "z", spot.z()));
   }

   @Override
   public void sendDeath(String chat) {
      this.spot(with("to", chat, "death", true));
   }

   private void spot(JsonObject what) {
      if (this.noServer() != null) {
         this.phone.note(this.noServer());
      } else {
         this.ask("spot", what, a -> {
            if (!a.has("error")) {
               this.phone.note("Sent");
            }
         });
      }
   }

   @Override
   public boolean atHome() {
      return this.home;
   }

   @Override
   public Host.Sky sky() {
      return this.game.sky();
   }

   @Override
   public Host.MapView map() {
      return this.server21.map(this.game.map());
   }

   @Override
   public BufferedImage terrain(int x, int z, int step, int w, int h) {
      return this.game.terrain(x, z, step, w, h);
   }

   @Override
   public void loadMap() {
      this.server21.loadMap();
   }

   @Override
   public void shareLocation(boolean on) {
      this.server21.share(on);
   }

   @Override
   public String reportPreview(String description) {
      return this.server21.preview(description);
   }

   @Override
   public void sendReport(String description, Runnable done) {
      this.server21.send(description, done);
   }

   @Override
   public void copyReport(String description) {
      this.game.copy(this.server21.preview(description));
      this.phone.note("Copied");
   }

   @Override
   public int reportCount() {
      return this.server21.reportCount();
   }

   @Override
   public List<Host.Report> reports() {
      return this.server21.reports();
   }

   @Override
   public void loadReports() {
      this.server21.reports("reports", 0L);
   }

   @Override
   public void openReport(long time) {
      this.server21.open(time);
   }

   @Override
   public void deleteReport(long time) {
      this.server21.reports("report-delete", time);
   }

   @Override
   public Host.News news() {
      return this.server21.news();
   }

   @Override
   public void loadNews() {
      this.server21.loadNews();
   }

   @Override
   public void postNews(String title, String text, Runnable done) {
      this.ask("news-post", with("title", title, "text", text), a -> {
         if (!a.has("error")) {
            done.run();
         }
      });
   }

   @Override
   public void deleteNews(long time) {
      this.ask("news-delete", with("time", time), a -> this.loadNews());
   }

   String diagnostics() {
      return this.game.diagnostics();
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
         this.outbox.add(new Link.Post(chat, text));
      }
   }

   /** The server and older phones take photos of up to 1600 pixels. */
   static byte[] sendable(byte[] jpeg) throws IOException {
      BufferedImage image = Pictures.read(jpeg);
      if (image == null) {
         return jpeg;
      }

      int w = image.getWidth();
      int h = image.getHeight();
      double k = Math.min(1.0, 1600.0 / Math.max(w, h));
      return k == 1.0 && jpeg.length <= 320000 ? jpeg : Pictures.jpeg(Pictures.scale(image, (int)(w * k), (int)(h * k)), 0.92F, 320000);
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

         byte[] data = clip ? Files.readAllBytes(this.clipFile(photo)) : sendable(Files.readAllBytes(this.photoFile(photo)));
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
            } else {
               this.fetch(photo);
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

            Files.write(this.photoFile(id), Pictures.jpeg(image, 0.93F));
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

   private Path sharpFile(String id) throws IOException {
      return this.photoFile(id).resolveSibling(id + ".sharp");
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
         Sharp.Writer sharp = null;
         if (video) {
            try {
               sharp = new Sharp.Writer(this.folder.resolve("photos").resolve("recording.sharp"));
            } catch (IOException e) {
               AkhuPhoneMod.LOG.warn("The sharp video cannot be saved", e);
            }
         }

         this.recorder.start(video, sharp);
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
         this.sharpEnd(null);
         this.game.record(false);
      }
   }

   private void sharpEnd(Path to) {
      Sharp.Writer sharp = this.recorder.sharp();
      if (sharp != null) {
         sharp.close(to);
      }
   }

   @Override
   public void recordEnd(Consumer<String> done) {
      byte[] data = this.recorder.stop();
      this.game.record(false);
      if (data == null) {
         this.sharpEnd(null);
         this.phone.note("Too short, or no sound from the microphone.");
      } else {
         byte[] name = new byte[16];
         ThreadLocalRandom.current().nextBytes(name);
         String id = HexFormat.of().formatHex(name);

         try {
            Files.write(this.clipFile(id), data);
            this.sharpEnd(this.sharpFile(id));
            this.gallery = null;
            done.accept(id);
         } catch (IOException e) {
            this.sharpEnd(null);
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
         if ((this.home || this.link.modern()) && this.waiting.add(id)) {
            this.fetch(id);
         }
      } else {
         this.stopPlaying();
         this.playing = id;
         this.playedFrom = System.currentTimeMillis();
         this.piece = 0;
         this.frame = clip.first();
         try {
            if (ours(id) && Files.exists(this.sharpFile(id))) {
               this.film.show(this.frame);
               this.sharp = new Sharp.Player(this.sharpFile(id), this.playedFrom, this.film::show);
            }
         } catch (IOException e) {
            AkhuPhoneMod.LOG.debug("Sharp video", e);
         }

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

         if (picture != null && this.sharp == null) {
            BufferedImage image = Pictures.read(picture);
            this.frame = image == null ? this.frame : image;
            this.changed();
         }

         if (now >= clip.length) {
            // The next one may be on its way already, and it still wants to be played.
            this.ended();
            this.changed();
         } else {
            this.thread.schedule(() -> this.safe(() -> this.playOn(id, clip)), 15L, TimeUnit.MILLISECONDS);
         }
      }
   }

   @Override
   public void stopPlaying() {
      this.wanted = "";
      this.ended();
   }

   private void ended() {
      this.playing = "";
      if (this.sharp != null) {
         this.sharp.stop();
         this.sharp = null;
      }
   }

   @Override
   public String webState() {
      return this.game.webState();
   }

   @Override
   public boolean webFull() {
      return this.game.webFull();
   }

   @Override
   public String webAddress() {
      return this.game.webAddress();
   }

   @Override
   public void web(String what, String url) {
      this.game.web(what, url);
   }

   @Override
   public boolean sharp() {
      return this.sharp != null;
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
      Files.deleteIfExists(this.sharpFile(photo));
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

   /** Saves the settings a little later, because a slider changes them many times a second. */
   private void keep() {
      if (!this.unsaved) {
         this.unsaved = true;
         try {
            this.thread.schedule(() -> this.safe(this::save), 300L, TimeUnit.MILLISECONDS);
         } catch (RejectedExecutionException e) {
            this.save();
         }
      }
   }

   /** A new file takes the place of the old one only when it is complete, so a crash cannot cost the settings. */
   private void save() {
      if (!this.unsaved) {
         return;
      }

      this.unsaved = false;
      Path fresh = this.folder.resolve("phone.properties.new");
      try {
         try (Writer out = Files.newBufferedWriter(fresh)) {
            this.saved.store(out, null);
         }

         Files.move(fresh, this.file(), StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         AkhuPhoneMod.LOG.warn("The phone settings cannot be saved", e);
      }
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
         this.keep();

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
      return this.part("volume", 100, 200);
   }

   /** A setting in percent. */
   private float part(String key, int standard, int most) {
      try {
         return Math.clamp(Float.parseFloat(this.get(key, String.valueOf(standard))), 0.0F, most) / 100.0F;
      } catch (NumberFormatException e) {
         return standard / 100.0F;
      }
   }

   private void voice() {
      float volume = this.level();
      String output = this.get("output", "Standard");
      this.game.tune(this.part("micvolume", 100, 200), this.part("gate", 50, 100), this.get("clean", "on").equals("on"));
      String mic = this.get("microphone", "Standard");
      this.game.voice(this.get("speaker", "on").equals("on"), volume, mic.equals("Standard") ? "" : mic, output.equals("Standard") ? "" : output);
   }

   @Override
   public void testMic(boolean on) {
      this.game.testMic(on);
   }

   @Override
   public double micLevel() {
      return this.game.micLevel();
   }

   @Override
   public String version() {
      return this.game.version();
   }

   @Override
   public String key() {
      return this.game.key();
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

      default void tune(double gain, double gate, boolean clean) {
      }

      /** Plays the own microphone back to the player. */
      default void testMic(boolean on) {
      }

      /** From 0 to 1, or -1 while the microphone is closed. */
      default double micLevel() {
         return -1.0;
      }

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

      default String key() {
         return "K";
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

      default Host.Sky sky() {
         return null;
      }

      /** Where the player is and died last, without what the server knows. */
      default Host.MapView map() {
         return Host.MapView.EMPTY;
      }

      default BufferedImage terrain(int x, int z, int step, int w, int h) {
         return null;
      }

      default String webState() {
         return "";
      }

      default boolean webFull() {
         return false;
      }

      default String webAddress() {
         return "";
      }

      default void web(String what, String url) {
      }

      /** Puts a text where Ctrl+V finds it. */
      default void copy(String text) {
      }

      /** The version of the mod and of the game, and the names of the other mods, as JSON. */
      default String diagnostics() {
         return "{}";
      }
   }
}
