package uz.akhu.phone.mod.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import java.util.function.LongSupplier;

public final class Phone {
   public static final int W = 540;
   public static final int H = 960;
   /** The chat of the whole server. */
   static final String EVERYBODY = "00000000-0000-0000-0000-000000000000";
   private static final Phone.Page LOCK = new Phone.Page("lock", "");
   private static final Phone.Page START = new Phone.Page("home", "");
   private static final int[] CASES = new int[]{13112861, 1842208, 15921908, 2976740, 5980072, 2071907, 15899570, 15901498};
   private static final Color GLASS = new Color(44, 44, 50, 150);
   private static final Color DARK_TOP = new Color(2304568);
   private static final Color DARK_LOW = new Color(460812);
   static LongSupplier clock = System::currentTimeMillis;
   final Host host;
   private final Deque<Phone.Page> back = new ArrayDeque<>();
   private final List<Phone.Hit> hits = new ArrayList<>();
   private final Map<String, BufferedImage> icons = new HashMap<>();
   private final List<Phone.Video> videos = new ArrayList<>();
   private final Map<String, Phone.Field> fields = new HashMap<>();
   private final Map<Phone.Page, Double> places = new HashMap<>();
   private final Map<String, List<int[]>> wraps = new HashMap<>();
   private final Map<String, BufferedImage> small = new LinkedHashMap<String, BufferedImage>(16, 0.75F, true) {
      {
         Objects.requireNonNull(Phone.this);
      }

      @Override
      protected boolean removeEldestEntry(Entry<String, BufferedImage> e) {
         return this.size() > 40;
      }
   };
   Phone.Page page = LOCK;
   private Host.Call call;
   private boolean aside;
   private boolean away = true;
   long now;
   private long closedAt;
   private long flash;
   private long scrolled = -10000L;
   private int wait;
   private BufferedImage from;
   private BufferedImage to;
   private String motion = "";
   private long moved = -10000L;
   private Point zoom = new Point(270, 480);
   private int mx = -1;
   private int my = -1;
   private int pressY;
   private int dragY;
   private String over = "";
   private String down = "";
   private boolean dragging;
   double scroll;
   private double target;
   private double most;
   private boolean focus;
   private String note = "";
   private long noteAt = -10000L;
   private boolean quick;
   String sure = "";
   private String asked = "";
   private long askedAt;
   private String wallKey = "";
   private BufferedImage wall;
   private BufferedImage soft;
   private static final int BW = 640;
   private static final int BH = 132;
   private String[] news;
   private long newsAt;
   private String bannerKey = "";
   private BufferedImage banner;
   private static final double FONT = 23.5;
   /** The server cuts longer messages. */
   static final int LONGEST = 200;
   private static final int WARN = 160;
   /** The size of a wide photo in a chat. */
   private static final double FLAT_W = 360.0;
   private static final double FLAT_H = 202.0;
   /** The pages with a light background, which dark mode turns dark. The others are dark anyway. */
   private static final java.util.Set<String> PAPERS = java.util.Set.of(
      "leaders", "chess", "profile", "messages", "thread", "people", "gallery", "settings", "calls", "notes", "note", "newgroup", "group", "addto",
      "search", "forward", "map", "news", "newspost", "report", "reportview", "reports", "reportopen", "ringtone", "web", "voice"
   );
   /** The pages with a field to search in below the title. */
   private static final java.util.Set<String> LISTS = java.util.Set.of("people", "search", "forward", "newgroup");
   private final Apps apps = new Apps(this);
   final Games games = new Games(this);
   /** Whether the mouse was pressed on a game and not on a button. */
   private boolean onGame;
   /** The buttons over a camera picture go away after this many milliseconds without the mouse. */
   private static final long REST = 2600L;
   private static final Color NONE = new Color(0, 0, 0, 0);
   private long touched;
   final GroupPages groups = new GroupPages(this);
   final FriendPages profiles = new FriendPages(this);
   private final LeaderPages leaderPages = new LeaderPages(this);
   private final ChessPages chessPages = new ChessPages(this);
   private final CameraTools tools = new CameraTools(this);
   private final Talk talk = new Talk(this);
   private final MapPage map = new MapPage(this);
   private final Board board = new Board(this);
   private final Tones tones = new Tones(this);
   private final VoicePage voices = new VoicePage(this);
   private final WebPage web = new WebPage(this);
   private final Weather weather = new Weather(this);
   /** Whether the mouse holds the map. */
   private boolean onMap;
   /** Whether the mouse has moved since then, so that it was no click. */
   private boolean pulled;
   private int fromX;
   private int fromY;
   private final java.util.Set<String> flat = new java.util.HashSet<>();
   private boolean lies;
   private int pressX;
   private static final double STEP = 25.0;
   private static final double PAD = 7.0;

   /** A picture for the whole phone. One and a half times the layout, so letters stay sharp on big monitors. */
   public static BufferedImage screen() {
      return new BufferedImage(810, 1440, BufferedImage.TYPE_INT_ARGB_PRE);
   }

   public Phone(Host host) {
      this.host = host;
   }

   public void open() {
      this.now = clock.getAsLong();
      this.moved = -10000L;
      if (this.now - this.closedAt > 60000L && this.host.call() == null) {
         this.leave();
         this.page = LOCK;
         this.back.clear();
      }

      this.aside = this.away = false;
      this.filming(this.page.name.equals("camera"));
      this.again();
   }

   public void close() {
      this.closedAt = clock.getAsLong();
      this.away = true;
      this.aside = false;
      this.hover(-1, -1);
      this.down = "";
      this.filming(false);
      this.tools.stop();
      this.host.recordDrop();
      this.voices.leave();
      this.host.stopPlaying();
      this.games.pause();
      if (this.page.name.equals("note")) {
         this.apps.saveNote(this.page.arg);
      }
   }

   /** Asks for the open chat once more: the connection may be a new one, or messages came while the phone was away. */
   public void again() {
      if (!this.away && this.page.name.equals("thread")) {
         this.host.open(this.page.arg);
      }
   }

   /** The chat on the screen right now, or null. */
   public void gone(String chat) {
      this.back.removeIf(p -> p.arg.equals(chat));
      if (this.page.arg.equals(chat)) {
         this.keep("pop");
         this.change(new Phone.Page("messages", ""));
         this.note("You are not in this group any more.");
      }
   }

   void made(String chat) {
      if (this.page.name.equals("newgroup")) {
         this.keep("push");
         this.change(new Phone.Page("thread", chat));
      }
   }

   boolean blink() {
      if (this.focus) {
         this.wake((int)(530L - this.now % 530L));
      }

      return this.focus && this.now / 530L % 2L == 0L;
   }

   void wake(int in) {
      this.wait = Math.min(this.wait, in);
   }

   /** Turns the phone on its side or back. */
   public void rotate() {
      if (this.turns()) {
         this.lies = !this.lies;
         this.host.sound("click");
      } else {
         this.note("The phone turns in the camera, the browser, photos and calls.");
      }
   }

   private boolean turns() {
      return List.of("camera", "photo", "clip", "on").contains(this.view()) || this.view().equals("web") && this.web.ready();
   }

   void lie(boolean yes) {
      this.lies = yes;
   }

   /** Whether the whole page is drawn on its side, and not only its icons. */
   private boolean flat() {
      return this.view().equals("web") && this.wide();
   }

   public boolean wide() {
      return this.lies && this.turns();
   }

   /** How a line reads in a banner. */
   public static String words(Host.Line line) {
      return switch (line.kind()) {
         case "p" -> "Photo";
         case "v" -> "Video";
         case "a" -> "Voice message";
         default -> line.text();
      };
   }

   /** A text of the phone in the language of the player. */
   public static String said(String english) {
      return Words.of(english);
   }

   static String span(int ms) {
      return "%d:%02d".formatted(ms / 60000, ms / 1000 % 60);
   }

   private void endVideo() {
      this.host.recordEnd(id -> this.go("clip", id, "zoom"));
   }

   private void endVoice(String chat) {
      this.host.recordEnd(id -> {
         this.host.sendPhoto(chat, id);
         this.target = 0.0;
      });
   }

   void shoot() {
      this.host.sound("shutter");
      this.host.takePhoto();
      this.flash = this.now;
   }

   /** A new version of the phone is ready. */
   public void updated(String version) {
      this.news = new String[]{"@update", "AkhuPhone " + version, Words.of("Restart Minecraft to get the new version")};
      this.newsAt = clock.getAsLong();
   }

   /** Somebody wants to be friends, or said yes. */
   public void asked(String id, String name, boolean yes) {
      this.news = new String[]{"@" + id, name, Words.of(yes ? "is your friend now" : "wants to be your friend")};
      this.newsAt = clock.getAsLong();
   }

   /** News of the server and the like: "@" and what opens it, a title, and a line of text. */
   public void told(String id, String title, String text) {
      this.news = new String[]{id, title, text};
      this.newsAt = clock.getAsLong();
   }

   private boolean isGroup(String chat) {
      return this.host.chats().stream().anyMatch(c -> c.group() && c.id().equals(chat));
   }

   public String reading() {
      return !this.away && this.view().equals("thread") ? this.page.arg : null;
   }

   /** Puts a text that could not be sent back into its field, before anything typed since. */
   public void restore(String chat, String text) {
      Phone.Field f = this.fields.computeIfAbsent("thread" + chat, k -> new Phone.Field());
      String back = f.s.isEmpty() ? text : text + " ";
      f.s.insert(0, back);
      f.caret += back.length();
   }

   /** Whether the text on this page can have more than one row. */
   private boolean rows() {
      return List.of("note", "newspost", "report").contains(this.page.name);
   }

   private int room() {
      return switch (this.page.name) {
         case "thread" -> LONGEST;
         case "newgroup" -> 24;
         case "search", "forward" -> 60;
         case "newspost" -> 561;
         default -> 500;
      };
   }

   static int letters(CharSequence s) {
      return Character.codePointCount(s, 0, s.length());
   }

   public List<Phone.Video> video() {
      return List.copyOf(this.videos);
   }

   public boolean typing() {
      return this.focus && List.of("thread", "people", "note", "newgroup", "search", "forward", "newspost", "report", "web").contains(this.view());
   }

   void focus(boolean yes) {
      this.focus = yes;
   }

   /** Whether the browser is on the screen. */
   public boolean surfing() {
      return !this.away && this.view().equals("web");
   }

   /** Whether the keyboard and the mouse belong to the page in the browser. */
   public boolean surfs() {
      return this.surfing() && !this.focus && this.web.ready();
   }

   /** Lets a picture of the graphics card show through the screen. */
   void hole(Graphics2D g, Phone.Video v) {
      this.videos.add(v);
      g.setComposite(AlphaComposite.Clear);
      g.fill(new Rectangle(v.x(), v.y(), v.w(), v.h()));
      g.setComposite(AlphaComposite.SrcOver);
   }

   /** The calculator takes digits from the keyboard, but unlike a text it leaves the other keys alone. */
   public boolean counts() {
      return this.view().equals("calc");
   }

   public void note(String text) {
      this.note = Words.said(text);
      this.noteAt = clock.getAsLong();
   }

   public void message(String chat, String name, String text) {
      if (!this.host.get("quiet", "off").equals("on") && (!this.view().equals("thread") || !this.page.arg.equals(chat) || this.closedAt >= this.moved)) {
         // Several chats at once have no single chat to open.
         this.news = new String[]{chat == null ? "" : chat, name, text};
         this.newsAt = clock.getAsLong();
      }
   }

   /** Returns whether something looks different now. */
   public boolean hover(int x, int y) {
      String before = this.over;
      boolean hidden = false;
      if ((x != this.mx || y != this.my) && x >= 0) {
         long time = clock.getAsLong();
         hidden = time - this.touched >= REST;
         this.touched = time;
      }

      this.mx = x;
      this.my = y;
      this.over = this.at(x, y);
      if (!this.over.equals(this.clicked)) {
         this.clicked = "";
      }

      return hidden || !before.equals(this.over);
   }

   public void press(int x, int y) {
      this.hover(x, y);
      this.down = this.over;
      if (this.view().equals("web") && !this.down.equals("field")) {
         this.focus = false;
      }

      this.pressX = x;
      this.pressY = this.dragY = y;
      this.dragging = false;
      this.onGame = this.down.isEmpty() && Games.is(this.view());
      this.onMap = this.down.isEmpty() && this.view().equals("map") && this.map.on(y);
      this.pulled = false;
      this.fromX = x;
      this.fromY = y;
      if (this.onGame) {
         this.games.press(this.view(), x, y);
      } else if (this.down.startsWith(VoicePage.SLIDE)) {
         this.voices.slide(this.down, x);
      }
   }

   public void drag(int x, int y) {
      this.mx = x;
      this.my = y;
      if (this.onGame) {
         if (Games.is(this.view())) {
            this.games.drag(this.view(), x, y);
         }
      } else if (this.onMap) {
         // A hand is never quite still, so the first few points are still a click.
         this.pulled |= Math.hypot(x - this.fromX, y - this.fromY) > 8.0;
         if (this.pulled) {
            if (this.view().equals("map")) {
               this.map.drag(x - this.pressX, y - this.dragY);
            }

            this.pressX = x;
            this.dragY = y;
         }
      } else if (this.down.startsWith(VoicePage.SLIDE)) {
         this.voices.slide(this.down, x);
      } else {
         if (!this.dragging && Math.abs(y - this.pressY) > 10) {
            this.dragging = true;
            this.down = "";
         }

         if (this.dragging) {
            this.move(this.view().equals("thread") ? y - this.dragY : this.dragY - y);
            this.scroll = this.target;
         }

         this.dragY = y;
         this.over = this.at(x, y);
      }
   }

   public void release(int x, int y) {
      this.hover(x, y);
      String was = this.down;
      this.down = "";
      if (this.onMap) {
         this.onMap = false;
         if (!this.pulled && Math.hypot(x - this.fromX, y - this.fromY) <= 8.0 && this.view().equals("map")) {
            this.map.click(x, y);
         }
      } else if (this.onGame) {
         this.onGame = false;
         if (Games.is(this.view())) {
            this.games.release(this.view(), x, y);
         }
      } else if (this.dragging) {
         this.dragging = false;
         if (this.view().equals("lock") && this.pressY - y > 90) {
            this.unlock();
         }
      } else if (!was.isEmpty() && was.equals(this.over)) {
         this.clicked = was;
         for (int i = this.hits.size() - 1; i >= 0; i--) {
            if (this.hits.get(i).id.equals(was)) {
               Runnable act = this.hits.get(i).act;
               if (act != null) {
                  act.run();
               }

               return;
            }
         }
      }
   }

   public void scroll(double notches) {
      if (this.view().equals("lock")) {
         this.unlock();
      } else if (this.view().equals("camera") || this.view().equals("on") && this.host.cam() != Host.Cam.OFF) {
         this.host.zoom(this.host.zoom() * Math.pow(1.15, notches));
      } else if (this.view().equals("map")) {
         this.map.zoom(notches > 0.0 ? 1 : -1);
      } else {
         this.move(this.view().equals("thread") ? notches * 90.0 : -notches * 90.0);
      }
   }

   public void type(String text) {
      if (this.view().equals("calc")) {
         this.apps.type(text);
      } else if (this.typing()) {
         Phone.Field f = this.field();
         // Text from the clipboard keeps its rows where Enter makes one too.
         boolean rows = this.rows();

         for (int c : text.replace("\r\n", "\n").replace('\r', '\n').codePoints().toArray()) {
            if (c == 9 || c == 10 && !rows) {
               c = 32;
            }

            if ((c == 10 || !Character.isISOControl(c)) && letters(f.s) < this.room()) {
               f.s.insert(f.caret, Character.toString(c));
               f.caret = f.caret + Character.charCount(c);
            }
         }

         if (List.of("people", "search", "forward").contains(this.page.name)) {
            this.scroll = this.target = 0.0;
         } else if (this.page.name.equals("thread")) {
            this.host.typing(this.page.arg);
         }
      }
   }

   public void key(Phone.Key k) {
      if (this.view().equals("calc")) {
         this.apps.calcKey(k);
      } else if (Games.is(this.view())) {
         this.games.key(this.view(), k, true);
      } else if (this.typing()) {
         Phone.Field f = this.field();
         int n = f.s.length();
         int prev = Ui.before(f.s.toString(), f.caret);
         int next = Ui.after(f.s.toString(), f.caret);
         switch (k) {
            case ENTER:
               if (this.page.name.equals("thread")) {
                  this.send();
               } else if (this.page.name.equals("web")) {
                  this.web.go();
               } else if (this.rows() && letters(f.s) < this.room()) {
                  f.s.insert(f.caret, '\n');
                  f.caret++;
               }
               break;
            case BACKSPACE:
               f.s.delete(prev, f.caret);
               f.caret = prev;
               break;
            case DELETE:
               f.s.delete(f.caret, next);
               break;
            case LEFT:
               f.caret = prev;
               break;
            case RIGHT:
               f.caret = next;
               break;
            case HOME:
               f.caret = 0;
               break;
            case END:
               f.caret = n;
         }
      }
   }

   /** A key is up again. Only games want to know. */
   public void lift(Phone.Key k) {
      this.games.key(this.view(), k, false);
   }

   /** Whether a game is on, so that the keys for walking steer it. */
   public boolean plays() {
      return !this.away && Games.is(this.view()) && this.games.plays();
   }

   /** Where the mouse is from left to right, or -1 when it is not on the phone. */
   int mouse() {
      return this.mx < 0 || this.my < 0 ? -1 : this.mx;
   }

   int[] pointer() {
      return new int[]{this.mx, this.my};
   }

   void signs(Graphics2D g) {
      this.signs(g, Color.WHITE);
   }

   public BufferedImage banner() {
      Host.Call c = this.host.call();
      boolean ring = c != null && c.state().equals("ringing");
      if (this.apps.rings(clock.getAsLong())) {
         this.news = new String[]{"@clock", Words.of("Timer"), Words.of("Time is up")};
         this.newsAt = clock.getAsLong();
         this.host.sound("message");
      }

      if (this.weather.warns()) {
         this.news = new String[]{"@weather", Words.of("Night soon"), Words.of("One minute of daylight left")};
         this.newsAt = clock.getAsLong();
         this.host.sound("message");
      }

      if (this.news != null && clock.getAsLong() - this.newsAt > 5000L) {
         this.news = null;
      }

      if (!ring && this.news == null) {
         this.bannerKey = "";
         return this.banner = null;
      } else {
         String id = ring ? c.id() : this.news[0];
         String name = ring ? c.name() : this.news[1];
         BufferedImage face = id.isEmpty() || opens(id) != null ? null : this.host.head(id.replace("@", ""));
         this.letters();
         boolean dark = this.dark();
         String answer = Words.of("%s to answer", this.host.key());
         String key = "" + dark + Ui.block + ring + id + name + (ring ? c.video() + answer : this.news[2]) + System.identityHashCode(face);
         if (key.equals(this.bannerKey)) {
            return this.banner;
         } else {
            this.bannerKey = key;
            this.banner = new BufferedImage(640, 132, 3);
            Ui.night = dark;
            Graphics2D g = Ui.graphics(this.banner);
            Shape s = Ui.round(12.0, 8.0, 616.0, 108.0, 54.0);
            Ui.shadow(g, s, 7.0, 0.1);
            Ui.raise(g, s, new Color(16579837), 3.0);
            Ui.face(g, face, name, 28.0, 24.0, 74.0);
            double room = ring ? 332.0 : 480.0;
            Ui.text(g, Ui.fit(name, 2, 29.0, room), 116.0, 54.0, 2, 29.0, Ui.INK, 0);
            Ui.text(
               g, Ui.fit(ring ? Words.of(c.video() ? "Video call" : "Voice call") + " · " + answer : Words.last(this.news[2]), 0, 22.5, room), 116.0, 84.0, 0, 22.5, Ui.GREY, 0
            );
            if (ring) {
               Ui.fill(g, Ui.circle(491.0, 60.0, 33.0), Ui.RED);
               Icons.draw(g, "end", 491.0, 59.0, 38.0, Color.WHITE);
               Ui.fill(g, Ui.circle(579.0, 60.0, 33.0), Ui.GREEN);
               Icons.draw(g, "phone", 579.0, 60.0, 34.0, Color.WHITE);
            }

            g.dispose();
            Ui.night = false;
            return this.banner;
         }
      }
   }

   public boolean bannerPress(int x, int y) {
      Host.Call c = this.host.call();
      if (c != null && c.state().equals("ringing")) {
         if (x < 450) {
            return true;
         } else if (x < 535) {
            this.host.hangup();
            return false;
         } else {
            this.host.answer();
            return true;
         }
      } else if (this.news == null) {
         return false;
      } else {
         String chat = this.news[0];
         this.news = null;
         if (chat.startsWith("@")) {
            this.leave();
            this.back.clear();
            this.back.push(START);
            this.page = opens(chat) != null ? new Phone.Page(opens(chat), "") : new Phone.Page("profile", chat.substring(1));
            this.enter();
            this.closedAt = clock.getAsLong();
            this.aside = true;
            return true;
         }

         Phone.Page to = chat.isEmpty() ? new Phone.Page("messages", "") : new Phone.Page("thread", chat);
         if (!this.page.equals(to)) {
            this.leave();
            this.back.clear();
            this.back.push(START);
            this.page = to;
            this.enter();
         }

         this.closedAt = clock.getAsLong();
         this.aside = true;
         return true;
      }
   }

   /** The page a banner opens that is not about a player, or null. */
   private static String opens(String banner) {
      return switch (banner) {
         case "@clock" -> "clock";
         case "@weather" -> "weather";
         case "@update" -> "settings";
         case "@news", "@reports" -> banner.substring(1);
         default -> null;
      };
   }

   private String view() {
      return this.call != null && !this.aside ? this.call.state() : this.page.name;
   }

   void go(String name, String arg, String how) {
      this.keep(how);
      this.back.push(this.page);
      this.change(new Phone.Page(name, arg));
   }

   void back() {
      this.keep(!this.page.name.equals("camera") && this.back.size() != 1 ? "pop" : "close");
      this.change(this.back.isEmpty() ? START : this.back.pop());
   }

   void home() {
      if (!this.page.equals(START)) {
         this.keep("close");
         this.back.clear();
         this.change(START);
      }
   }

   private void unlock() {
      this.keep("lift");
      this.back.clear();
      this.change(START);
      this.host.sound("lock");
   }

   void change(Phone.Page p) {
      this.leave();
      this.page = p;
      this.enter();
   }

   private void leave() {
      this.places.put(this.page, this.target);
      if (this.page.name.equals("note")) {
         this.apps.saveNote(this.page.arg);
      }

      this.talk.leave();
      this.games.pause();
      this.tools.stop();
      this.host.recordDrop();
      this.voices.leave();
      this.host.stopPlaying();
      if (this.page.name.equals("web")) {
         this.host.web("close", "");
      } else if (this.page.name.equals("camera")) {
         this.filming(false);
      }
   }

   private void enter() {
      this.scroll = this.target = this.page.name.equals("thread")
         ? 0.0
         : this.places.getOrDefault(this.page, this.page.arg.equals("case") ? 611.0 : (this.page.arg.equals("sound") ? 771.0 : 0.0));
      this.most = 1.0E9;
      this.sure = "";
      this.quick = false;
      this.focus = List.of("thread", "note", "newgroup", "search", "newspost", "report").contains(this.page.name);
      switch (this.page.name) {
         case "note" -> this.apps.openNote(this.page.arg);
         case "calls" -> this.host.loadCalls();
         case "newgroup" -> this.groups.reset();
         case "group" -> this.host.loadGroup(this.page.arg);
         case "map" -> this.map.enter();
         case "web" -> this.web.enter();
         case "news", "reports", "reportopen" -> this.board.enter(this.page.name);
         default -> {
         }
      }

      if (Games.is(this.page.name)) {
         this.games.enter();
      }

      this.wraps.clear();
      if (this.page.name.equals("thread")) {
         this.host.open(this.page.arg);
      }

      this.touched = clock.getAsLong();
      if (this.page.name.equals("camera")) {
         this.filming(true);
      }
   }

   private void filming(boolean on) {
      if (this.host.call() == null) {
         if (!on && this.page.name.equals("camera")) {
            this.host.cam(Host.Cam.OFF);
         }

         if (on && this.host.cam() == Host.Cam.OFF) {
            this.host.cam(Host.Cam.GAME);
         }
      }
   }

   private void keep(String how) {
      if (this.from == null) {
         this.from = screen();
         this.to = screen();
      }

      if (this.mx >= 0 && how.equals("zoom")) {
         this.zoom = new Point(this.mx, this.my);
      }

      this.now = clock.getAsLong();
      this.screen(this.from);
      this.motion = how;
      this.moved = this.now;
   }

   private void move(double by) {
      this.scrolled = clock.getAsLong();
      this.target = Math.clamp(this.target + by, 0.0, Math.max(0.0, this.most));
      if (this.page.name.equals("thread") && !this.aside && this.most < 1.0E8 && this.target > this.most - 300.0) {
         this.host.older(this.page.arg);
      }
   }

   Phone.Field field() {
      return this.field(this.page.name + this.page.arg);
   }

   Phone.Field field(String page) {
      return this.fields.computeIfAbsent(page, k -> new Phone.Field());
   }

   void forget(String page) {
      this.fields.remove(page);
   }

   /** Goes back to where this page was opened from, also from a page behind it. */
   void leaveTo(String page) {
      if (this.page.name.equals(page) || this.page.name.equals("reportview") && page.equals("report")) {
         this.keep("pop");
         while (!this.page.name.equals(page) && !this.back.isEmpty()) {
            this.change(this.back.pop());
         }

         this.change(this.back.isEmpty() ? START : this.back.pop());
      }
   }

   /** The next key goes into the text field. */
   void write() {
      this.focus = true;
   }

   private void send() {
      Phone.Field f = this.field();
      String s = f.s.toString().strip();
      if (letters(s) > LONGEST) {
         this.note(Words.of("Too long. %s letters at most.", LONGEST));
      } else if (!s.isEmpty()) {
         this.talk.send(this.page.arg, s);
         this.host.sound("send");
         f.s.setLength(0);
         f.caret = 0;
         this.target = 0.0;
      }
   }

   void dial(String id, boolean video) {
      if (this.host.noCalls() != null) {
         this.note(this.host.noCalls());
      } else if (this.call != null && !this.call.state().equals("ended")) {
         if (this.call.id().equals(id)) {
            this.keep("fade");
            this.aside = false;
         } else {
            this.note(Words.of("Hang up your call with %s first.", this.call.name()));
         }
      } else {
         this.aside = false;
         this.host.call(id, video);
      }
   }

   private static final int EMOJI_PANEL = 282;
   private int tab;

   private void letters() {
      boolean block = this.host.get("font", "inter").equals("block");
      if (Words.use(this.host.get("language", Words.standard())) | Ui.block != block) {
         Ui.block = block;
         this.bannerKey = "";
         this.wraps.clear();
      }
   }

   public int paint(BufferedImage img) {
      this.now = clock.getAsLong();
      if (!this.sure.equals(this.asked)) {
         this.asked = this.sure;
         this.askedAt = this.now;
      } else if (!this.sure.isEmpty() && this.now - this.askedAt > 5000L) {
         // A first click long ago must not turn the next one into a yes.
         this.sure = this.asked = "";
      }

      this.letters();
      Host.Call next = this.host.call();
      String was = this.view();
      boolean fresh = next != null && next.state().equals("ringing") && (this.call == null || !this.call.state().equals("ringing"));
      String will = next == null ? this.page.name : (this.aside && !fresh ? this.page.name : next.state());
      if (!was.equals(will)) {
         this.keep("fade");
      }

      this.call = next;
      if (next == null || fresh) {
         this.aside = false;
      }

      this.wait = (int)(60000L - this.now % 60000L);
      double t = (this.now - this.moved) / (this.motion.equals("fade") ? 220.0 : 260.0);
      if (!(t >= 1.0) && !(t < 0.0)) {
         this.wait = 16;
         this.screen(this.to);
         this.compose(img, 1.0 - Math.pow(1.0 - t, 3.0));
      } else {
         this.screen(img);
      }

      this.notice(img);
      String o = this.at(this.mx, this.my);
      if (!o.equals(this.over)) {
         this.over = o;
         this.wait = Math.min(this.wait, 16);
      }

      return Math.max(1, this.wait);
   }

   private void compose(BufferedImage img, double t) {
      Graphics2D g = Ui.page(img);
      g.setComposite(AlphaComposite.Clear);
      g.fillRect(0, 0, 540, 960);
      g.setComposite(AlphaComposite.SrcOver);
      String var5 = this.motion;
      switch (var5) {
         case "push":
         case "pop": {
            boolean push = this.motion.equals("push");
            double k = push ? t : 1.0 - t;
            BufferedImage low = push ? this.from : this.to;
            BufferedImage top = push ? this.to : this.from;
            g.drawImage(low, (int)(-162.0 * k), 0, 540, 960, null);
            g.setColor(new Color(0, 0, 0, (int)(50.0 * k)));
            g.fillRect(0, 0, 540, 960);
            g.drawImage(top, (int)(540.0 * (1.0 - k)), 0, 540, 960, null);
            break;
         }
         case "zoom":
         case "close": {
            boolean in = this.motion.equals("zoom");
            double k = in ? t : 1.0 - t;
            double s = 0.35 + 0.65 * k;
            g.drawImage(in ? this.from : this.to, 0, 0, 540, 960, null);
            g.translate(this.zoom.x * (1.0 - k), this.zoom.y * (1.0 - k));
            g.scale(s, s);
            g.translate(-this.zoom.x * (1.0 - k), -this.zoom.y * (1.0 - k));
            g.setComposite(AlphaComposite.SrcOver.derive((float)Math.clamp(k * 1.6, 0.0, 1.0)));
            g.setPaint(new TexturePaint(in ? this.to : this.from, new Rectangle(540, 960)));
            g.fill(Ui.round(0.0, 0.0, 540.0, 960.0, 70.0));
            break;
         }
         case "lift":
            g.drawImage(this.to, 0, 0, 540, 960, null);
            g.setComposite(AlphaComposite.SrcOver.derive((float)(1.0 - t * t)));
            g.drawImage(this.from, 0, (int)(-960.0 * t * 0.7), 540, 960, null);
            break;
         default:
            g.drawImage(this.to, 0, 0, 540, 960, null);
            g.setComposite(AlphaComposite.SrcOver.derive((float)(1.0 - t)));
            g.drawImage(this.from, 0, 0, 540, 960, null);
      }

      g.dispose();
   }

   private void screen(BufferedImage img) {
      this.hits.clear();
      this.videos.clear();
      if (Math.abs(this.target - this.scroll) > 0.5) {
         this.scroll = this.scroll + (this.target - this.scroll) * 0.38;
         this.wait = Math.min(this.wait, 16);
      } else {
         this.scroll = this.target;
      }

      Ui.night = this.dark() && PAPERS.contains(this.view());
      Ui.tilt = this.wide() && !this.flat();

      try {
         this.page(img);
      } finally {
         Ui.night = Ui.tilt = false;
      }
   }

   private boolean dark() {
      return this.host.get("dark", "off").equals("on");
   }

   private void page(BufferedImage img) {
      Graphics2D g = Ui.page(img);
      g.setComposite(AlphaComposite.Clear);
      g.fillRect(0, 0, 540, 960);
      g.setComposite(AlphaComposite.SrcOver);
      String var3 = this.view();
      switch (var3) {
         case "lock":
            this.lock(g);
            break;
         case "home":
            this.start(g);
            break;
         case "messages":
            this.messages(g);
            break;
         case "thread":
            this.thread(g);
            break;
         case "people":
            this.people(g);
            break;
         case "camera":
            this.camera(g);
            break;
         case "gallery":
            this.gallery(g);
            break;
         case "photo":
            this.photo(g);
            break;
         case "settings":
            this.settings(g);
            break;
         case "calls", "notes", "note", "calc", "clock":
            this.apps.draw(g, var3);
            break;
         case "games", "snake", "2048", "blocks", "bee", "slime", "mines", "breaker":
            this.games.draw(g, var3);
            break;
         case "clip":
            this.clip(g);
            break;
         case "leaders":
            this.leaderPages.draw(g);
            break;
         case "chess":
            this.chessPages.draw(g);
            break;
         case "profile":
            this.profiles.profile(g);
            break;
         case "newgroup", "group", "addto":
            this.groups.draw(g, var3);
            break;
         case "search":
            this.talk.search(g);
            break;
         case "forward":
            this.talk.forward(g);
            break;
         case "map":
            this.map.draw(g);
            break;
         case "web":
            this.web.draw(g);
            break;
         case "weather":
            this.weather.draw(g);
            break;
         case "news", "newspost", "report", "reportview", "reports", "reportopen":
            this.board.draw(g, var3);
            break;
         case "ringtone":
            this.tones.draw(g);
            break;
         case "voice":
            this.voices.draw(g);
            break;
         case "ringing":
            this.ringing(g);
            break;
         case "on":
            this.talking(g);
            break;
         default:
            this.calling(g);
      }

      this.tip(g);
      g.dispose();
   }

   /** What can be clicked right now, for tests. */
   List<String> ids() {
      return this.hits.stream().map(Phone.Hit::id).distinct().toList();
   }

   /** A point where a click reaches this, or null. */
   int[] where(String id) {
      for (Phone.Hit hit : this.hits) {
         if (hit.id.equals(id)) {
            Rectangle2D r = hit.area;
            for (double[] k : new double[][]{{0.5, 0.5}, {0.1, 0.5}, {0.9, 0.5}, {0.3, 0.2}, {0.02, 0.1}}) {
               int x = (int)(r.getX() + r.getWidth() * k[0]);
               int y = (int)(r.getY() + r.getHeight() * k[1]);
               if (this.at(x, y).equals(id)) {
                  return new int[]{x, y};
               }
            }
         }
      }

      return this.hits.stream().anyMatch(hit -> hit.id.equals(id)) ? new int[]{0, 0} : null;
   }

   Rectangle2D area(String id) {
      return this.hits.stream().filter(hit -> hit.id.equals(id)).findFirst().orElseThrow().area;
   }

   private String at(int x, int y) {
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         if (this.hits.get(i).area.contains(x, y)) {
            return this.hits.get(i).id;
         }
      }

      return "";
   }

   int hot(String id, double x, double y, double w, double h, Runnable act) {
      this.hits.add(new Phone.Hit(id, this.flat() ? new java.awt.geom.Rectangle2D.Double(540.0 - y - h, x, h, w) : new java.awt.geom.Rectangle2D.Double(x, y, w, h), act));
      return id.equals(this.over) && (this.down.isEmpty() || this.down.equals(id)) ? (this.down.equals(id) ? 2 : 1) : 0;
   }

   void click(Runnable act) {
      this.host.sound("click");
      act.run();
   }

   void button(Graphics2D g, String id, String icon, double cx, double cy, double r, Color c, Color ink, Runnable act) {
      int s = this.hot(id, cx - r, cy - r, r * 2.0, r * 2.0, () -> this.click(act));
      double k = s == 1 ? 1.07 : (s == 2 ? 0.93 : 1.0);
      boolean light = c.getRed() + c.getGreen() + c.getBlue() > 600;
      Color b = s == 0 ? c : (s == 1 && !light ? shade(c, Color.WHITE, 0.16) : shade(c, Color.BLACK, s == 1 ? 0.08 : 0.2));
      Shape round = Ui.circle(cx, cy, r * k);
      if (b.getAlpha() < 60) {
         Ui.fill(g, round, b);
      } else if (s == 2) {
         Ui.sink(g, round, b);
      } else {
         Ui.raise(g, round, b, r > 30.0 ? 3.4 : 2.0);
      }

      Icons.draw(g, icon, cx, cy, r * 1.04 * k, ink);
      this.tip(id, tips(id), cx, cy - r);
   }

   private String tip = "";
   private double tipX;
   private double tipY;
   private String tipFor = "";
   /** Who has just clicked it knows what it does. */
   private String clicked = "";
   private long tipAt;

   /** Says what an icon does while the mouse rests on it. */
   void tip(String id, String text, double cx, double top) {
      if (text != null && id.equals(this.over) && this.down.isEmpty() && !this.wide() && !id.equals(this.clicked)) {
         if (!id.equals(this.tipFor)) {
            this.tipFor = id;
            this.tipAt = this.now;
         }

         this.tip = text;
         this.tipX = cx;
         this.tipY = top;
      }
   }

   private void tip(Graphics2D g) {
      if (this.tip.isEmpty()) {
         this.tipFor = "";
      } else if (this.now - this.tipAt < 450L) {
         this.wake((int)(450L - this.now + this.tipAt) + 1);
      } else {
         String text = Ui.fit(Words.of(this.tip), 1, 17.0, 380.0);
         double w = Ui.width(text, 1, 17.0) + 24.0;
         double x = Math.clamp(this.tipX - w / 2.0, 14.0, 526.0 - w);
         double y = this.tipY > 176.0 ? this.tipY - 38.0 : this.tipY + 62.0;
         Ui.asIs(() -> {
            Ui.raise(g, Ui.round(x, y, w, 30.0, 15.0), new Color(0x2B2D35), 2.5);
            Ui.text(g, text, x + w / 2.0, y + 21.0, 1, 17.0, Color.WHITE, 1);
         });
      }

      this.tip = "";
   }

   /** The names of buttons that are only an icon. Those with a word next to them are not here. */
   private static String tips(String id) {
      return switch (id.replaceAll("[0-9].*", "")) {
         case "leaders" -> LeaderWords.t("Leaderboard");
         case "search" -> "Search";
         case "vcall", "pv" -> "Video call";
         case "call", "pc", "again" -> "Voice call";
         case "new" -> "New message";
         case "newgroup" -> "New group";
         case "newnote" -> "Write something";
         case "newspost" -> "Write news";
         case "dialpeople" -> "People";
         case "tocam" -> "Camera";
         case "reports" -> "Reports";
         case "more" -> "More";
         case "webback" -> "Back";
         case "reload" -> "Load again";
         case "noreply" -> "Cancel";
         case "smile" -> "Smiles";
         case "pic" -> "Send a photo";
         case "where" -> "Send where I am";
         case "mapsend" -> "Send to a chat";
         case "voice" -> "Voice message";
         case "delnote", "delreport", "delnews", "del", "dropvoice" -> "Delete";
         case "send", "sendvoice" -> "Send";
         case "rotate" -> "Turn the phone";
         case "timerset" -> "Timer";
         case "grid" -> "Grid";
         case "filters" -> "Filters";
         case "film" -> "Video";
         case "turn" -> "Other camera";
         case "quieter" -> "Volume";
         case "mapin" -> "Closer";
         case "mapout" -> "Farther";
         case "mapme" -> "Where I am";
         case "mapdeath" -> "Death point";
         case "mapfriend" -> "Friends";
         case "yes" -> "Accept";
         case "no" -> "Decline";
         case "out" -> "Remove from the group";
         default -> null;
      };
   }

   private static Color shade(Color c, Color with, double t) {
      Color m = Ui.mix(c, with, t);
      return new Color(
         m.getRed(),
         m.getGreen(),
         m.getBlue(),
         c.getAlpha() == 0 ? (with == Color.BLACK ? (int)(255.0 * t) : 40) : Math.min(255, c.getAlpha() + (c.getAlpha() < 255 ? 40 : 0))
      );
   }

   void status(Graphics2D g, Color ink) {
      if (Ui.tilt) {
         return;
      }

      Color c = Ui.ink(ink);
      Ui.asIs(() -> this.signs(g, c));
   }

   private void signs(Graphics2D g, Color c) {
      Ui.text(g, time(this.now), 102.0, 45.0, 2, 24.0, c, 1);

      for (int i = 0; i < 4; i++) {
         Ui.fill(g, Ui.round(380.0 + i * 5.6, 41 - i * 4, 4.0, 6 + i * 4, 1.0), this.host.me() == null && i > 0 ? Ui.alpha(c, 0.3) : c);
      }

      g.setColor(c);
      g.setStroke(new BasicStroke(3.2F, 0, 1));

      for (int i = 1; i < 3; i++) {
         double r = 3.0 + i * 6.6;
         g.draw(new java.awt.geom.Arc2D.Double(423.0 - r, 46.0 - r, r * 2.0, r * 2.0, 45.0, 90.0, 0));
      }

      g.fill(new java.awt.geom.Arc2D.Double(417.0, 40.0, 12.0, 12.0, 45.0, 90.0, 2));
      Ui.fill(g, Ui.round(447.0, 27.0, 43.0, 20.0, 5.5), c);
      Ui.fill(g, Ui.round(492.0, 33.5, 3.0, 7.0, 1.5), Ui.alpha(c, 0.55));
   }

   void foot(Graphics2D g, Color paper) {
      Color c = Ui.paper(paper);
      g.setPaint(new GradientPaint(0.0F, 900.0F, Ui.alpha(c, 0.0), 0.0F, 930.0F, c));
      g.fillRect(0, 900, 540, 60);
      this.bar(g, Ui.INK);
   }

   void bar(Graphics2D g, Color ink) {
      Color c = Ui.ink(ink);
      int s = this.hot("bar", 150.0, 926.0, 240.0, 34.0, () -> {
         if (this.call != null && !this.aside) {
            this.aside = !this.call.state().equals("ringing");
         } else {
            this.home();
         }
      });
      Ui.asIs(() -> Ui.fill(g, Ui.round(s > 0 ? 174.0 : 180.0, s > 0 ? 941.0 : 942.0, s > 0 ? 192.0 : 180.0, s > 0 ? 9.0 : 7.0, 4.0), c));
   }

   private void wallpaper(Graphics2D g) {
      String key = this.host.get("wallpaper", "0");
      if (!key.equals(this.wallKey) || this.wall == null) {
         BufferedImage p = null;
         boolean own = key.length() > 1;
         if (own) {
            p = this.host.photo(key);
         }

         if (!own || p != null || this.wall == null) {
            BufferedImage plain = p != null ? Ui.cover(p, 540, 960) : Walls.paint(own ? 0 : key.charAt(0) - '0');
            this.soft = Walls.blur(plain);
            // As big as the screen, so drawing it is only copying.
            this.wall = screen();
            Graphics2D big = Ui.page(this.wall);
            big.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            if (p != null) {
               big.drawImage(Ui.cover(p, this.wall.getWidth(), this.wall.getHeight()), 0, 0, 540, 960, null);
            } else {
               big.drawImage(plain, 0, 0, 540, 960, null);
            }

            big.dispose();
            this.wallKey = own && p == null ? "" : key;
         }
      }

      g.drawImage(this.wall, 0, 0, 540, 960, null);
   }

   void glass(Graphics2D g, Shape s, Color tint) {
      Ui.under(g, s, 3.5);
      g.setPaint(new TexturePaint(this.soft, new Rectangle(540, 960)));
      g.fill(s);
      Ui.fill(g, s, tint);
      double top = s.getBounds2D().getY();
      g.setPaint(Ui.down(top, new Color(255, 255, 255, 38), top + s.getBounds2D().getHeight() * 0.6, new Color(255, 255, 255, 0)));
      g.fill(s);
      g.setStroke(new BasicStroke(1.2F));
      g.setColor(new Color(255, 255, 255, 34));
      g.draw(s);
      Ui.edge(g, s, 130);
   }

   private void notice(BufferedImage img) {
      long age = this.now - this.noteAt;
      if (!this.note.isEmpty() && age >= 0L && age <= 3500L) {
         double in = Math.min(1.0, Math.min(age / 180.0, (3500L - age) / 180.0));
         this.wait = Math.min(this.wait, in < 1.0 ? 16 : (int)(3320L - age) + 1);
         Graphics2D g = Ui.page(img);
         List<int[]> lines = Ui.wrap(this.note, 1, 22.0, 400.0);
         double h = lines.size() * 29 + 28;
         double w = 0.0;
         double y = 72.0 - 30.0 * (1.0 - in);

         for (int[] l : lines) {
            w = Math.max(w, Ui.width(this.note.substring(l[0], l[1]).strip(), 1, 22.0));
         }

         g.setComposite(AlphaComposite.SrcOver.derive((float)in));
         Shape s = Ui.round((540.0 - w) / 2.0 - 28.0, y, w + 56.0, h, Math.min(h / 2.0, 30.0));
         Ui.raise(g, s, new Color(2500139), 5.0);

         for (int i = 0; i < lines.size(); i++) {
            Ui.text(g, this.note.substring(lines.get(i)[0], lines.get(i)[1]).strip(), 270.0, y + 36.0 + i * 29, 1, 22.0, Color.WHITE, 1);
         }

         g.dispose();
      }
   }

   private void lock(Graphics2D g) {
      this.wallpaper(g);
      Ui.fill(g, new Rectangle(0, 0, 540, 460), Ui.down(0.0, new Color(0, 0, 0, 90), 460.0, new Color(0, 0, 0, 0)));
      Ui.fill(g, new Rectangle(0, 700, 540, 260), Ui.down(700.0, new Color(0, 0, 0, 0), 960.0, new Color(0, 0, 0, 100)));
      this.hot("lock", 0.0, 0.0, 540.0, 960.0, this::unlock);
      this.status(g, Color.WHITE);
      Icons.draw(g, "lock", 270.0, 92.0, 28.0, Color.WHITE);
      Ui.text(g, day(this.now), 270.0, 152.0, 1, 25.0, new Color(255, 255, 255, 235), 1);
      Ui.text(g, time(this.now), 270.0, Ui.block ? 270.0 : 280.0, 2, Ui.block ? 141.0 : 140.0, Color.WHITE, 1);
      List<Host.Chat> news = this.host.chats().stream().filter(cx -> cx.unread() > 0).limit(3L).toList();
      double y = 798 - news.size() * 112;

      for (Host.Chat c : news) {
         int s = this.hot("news" + c.id(), 28.0, y, 484.0, 104.0, () -> {
            this.unlock();
            this.back.push(START);
            this.change(new Phone.Page("thread", c.id()));
         });
         this.glass(g, Ui.round(28.0, y, 484.0, 104.0, 30.0), new Color(255, 255, 255, s == 2 ? 190 : (s == 1 ? 165 : 138)));
         Ui.face(g, this.host.head(c.id()), c.name(), 46.0, y + 20.0, 64.0);
         Ui.text(g, Ui.fit(c.name(), 2, 23.0, 260.0), 128.0, y + 45.0, 2, 23.0, Ui.INK, 0);
         Ui.text(g, this.ago(c.time()), 490.0, y + 44.0, 0, 19.0, new Color(3881794), 2);
         Ui.text(g, Ui.fit(Words.last(c.last()), 0, 21.5, 320.0), 128.0, y + 76.0, 0, 21.5, new Color(2302760), 0);
         if (c.unread() > 1) {
            this.badge(g, 474.0, y + 70.0, c.unread());
         }

         y += 112.0;
      }

      boolean quiet = this.host.get("quiet", "off").equals("on");
      this.glassButton(g, "quiet", quiet ? "belloff" : "bell", 92.0, quiet, () -> {
         this.host.set("quiet", quiet ? "off" : "on");
         this.note(quiet ? "Banners are on" : "Banners are off");
      });
      this.glassButton(g, "cam", "camera", 448.0, false, () -> {
         this.unlock();
         this.back.push(START);
         this.change(new Phone.Page("camera", ""));
      });
      // The longest translation keeps the same distance from both round buttons.
      double size = Math.min(21.0, 21.0 * 226.0 / Ui.width(Words.of("Click to open"), 1, 21.0));
      Ui.text(g, Words.of("Click to open"), 270.0, 872.0, 1, size, new Color(255, 255, 255, 215), 1);
      Ui.fill(g, Ui.round(180.0, 942.0, 180.0, 7.0, 3.5), Color.WHITE);
   }

   private void glassButton(Graphics2D g, String id, String icon, double cx, boolean on, Runnable act) {
      int s = this.hot(id, cx - 42.0, 822.0, 84.0, 84.0, () -> this.click(act));
      double r = s == 1 ? 44.0 : (s == 2 ? 38.0 : 41.0);
      this.glass(g, Ui.circle(cx, 864.0, r), on ? new Color(255, 255, 255, 235) : new Color(20, 20, 26, s == 0 ? 90 : 130));
      Icons.draw(g, icon, cx, 864.0, 36.0, on ? Ui.INK : Color.WHITE);
   }

   private void start(Graphics2D g) {
      this.wallpaper(g);
      Ui.fill(g, new Rectangle(0, 0, 540, 120), Ui.down(0.0, new Color(0, 0, 0, 60), 120.0, new Color(0, 0, 0, 0)));
      this.status(g, Color.WHITE);
      int green = 5233768;
      int low = 2275397;
      int unread = this.host.chats().stream().mapToInt(Host.Chat::unread).sum();
      int s = this.hot("widget", 28.0, 74.0, 484.0, 132.0, () -> this.click(() -> this.go("clock", "", "zoom")));
      this.glass(g, Ui.round(28.0, 74.0, 484.0, 132.0, 34.0), new Color(255, 255, 255, s > 0 ? 70 : 46));
      Ui.text(g, time(this.now), 54.0, 165.0, 2, 76.0, Color.WHITE, 0);
      Ui.text(g, Ui.fit(format("EEEE", this.now), 1, 23.0, 200.0), 488.0, 122.0, 1, 23.0, Color.WHITE, 2);
      Ui.text(g, format("d MMMM", this.now), 488.0, 150.0, 0, 21.0, new Color(255, 255, 255, 225), 2);
      String mail = unread == 0 ? Words.of("No new messages") : Words.of("New messages: %s", unread);
      Ui.text(g, Ui.fit(mail, 0, 18.5, 220.0), 488.0, 181.0, 0, 18.5, new Color(255, 255, 255, 225), 2);
      this.app(g, "people", "People", 0, 276.0, 14263660, 11959363, this.host.friends().requests().size(), () -> this.go("people", "", "zoom"));
      this.app(g, "camera", "Camera", 1, 276.0, 15592945, 13224658, 0, () -> this.go("camera", "", "zoom"));
      this.app(g, "picture", "Photos", 2, 276.0, 16751173, 15755050, 0, () -> this.go("gallery", "", "zoom"));
      this.app(g, "person", "Selfie", 3, 276.0, 4934742, 1908002, 0, () -> {
         this.go("camera", "", "zoom");
         this.host.cam(Host.Cam.SELFIE);
      });
      this.app(g, "write", "Notes", 0, 403.0, 16766020, 15903767, 0, () -> this.go("notes", "", "zoom"));
      this.app(g, "calc", "Calculator", 1, 403.0, 5921376, 2829099, 0, () -> this.go("calc", "", "zoom"));
      this.app(g, "clock", "Clock", 2, 403.0, 7567615, 4337874, 0, () -> this.go("clock", "", "zoom"));
      this.app(g, "brush", "Wallpaper", 3, 403.0, 11893759, 6962664, 0, () -> this.go("settings", "", "zoom"));
      this.app(g, "case", "Case", 0, 530.0, 15881307, 12391968, 0, () -> this.go("settings", "case", "zoom"));
      this.app(g, "bell", "Sound", 1, 530.0, 16765773, 15901463, 0, () -> this.go("settings", "sound", "zoom"));
      this.app(g, "games", "Games", 2, 530.0, 0x8E7BFF, 0x4B35C9, 0, () -> this.go("games", "", "zoom"));
      this.app(g, "map", "Map", 3, 530.0, 0x5CCB7A, 0x23895A, 0, () -> this.go("map", "", "zoom"));
      this.app(g, "news", "News", 0, 657.0, 0xFF8A65, 0xDE4A32, this.board.unread(), () -> this.go("news", "", "zoom"));
      this.app(g, "flag", "Report", 1, 657.0, 0x62B5F7, 0x2766C8, 0, () -> this.go("report", "", "zoom"));
      this.app(g, "globe", "Browser", 2, 657.0, 0x55C4E8, 0x1E6FB0, 0, () -> this.go("web", WebPage.START, "zoom"));
      this.app(g, "insta", "Instagram", 3, 657.0, 0xA13BC9, 0xF58529, 0, () -> this.go("web", WebPage.INSTAGRAM, "zoom"));
      this.weather.strip(g);
      this.glass(g, Ui.round(17.0, 809.0, 506.0, 125.0, 36.0), new Color(255, 255, 255, 84));
      this.app(g, "phone", "", 0, 871.0, green, low, 0, () -> this.go("calls", "", "zoom"));
      this.app(g, "gear", "", 1, 871.0, 8290700, 5658979, 0, () -> this.go("settings", "", "zoom"));
      this.app(g, "dots", "", 2, 871.0, green, low, unread, () -> this.go("messages", "", "zoom"));
      this.app(g, "video", "", 3, 871.0, green, low, 0, () -> this.go("people", "", "zoom"));
      this.pill(g);
      this.bar(g, Color.WHITE);
   }

   private void icon(Graphics2D g, String icon, double cx, double cy, int s, int top, int low) {
      double size = 90.0 * (s == 1 ? 1.06 : (s == 2 ? 0.94 : 1.0));
      Shape q = Ui.squircle(cx, cy, size);
      Ui.shadow(g, q, 5.0, 0.13);
      Ui.fill(g, q, Ui.down(cy - 46.0, Ui.mix(new Color(top), Color.WHITE, 0.16), cy + 46.0, Ui.mix(new Color(low), Color.BLACK, 0.07)));
      // A big soft light on the upper half and a dark lower edge make it a button of glass.
      Area gloss = new Area(q);
      gloss.intersect(new Area(new java.awt.geom.Ellipse2D.Double(cx - size * 0.9, cy - size * 1.05, size * 1.8, size)));
      g.setPaint(Ui.down(cy - size / 2.0, new Color(255, 255, 255, 88), cy, new Color(255, 255, 255, 14)));
      g.fill(gloss);
      g.setStroke(new BasicStroke(1.6F));
      g.setPaint(Ui.down(cy, new Color(0, 0, 0, 0), cy + size / 2.0, new Color(0, 0, 0, 70)));
      g.draw(q);
      Ui.edge(g, q, 190);
      if (s == 2) {
         Ui.fill(g, q, new Color(0, 0, 0, 60));
      }

      AffineTransform old = g.getTransform();
      g.translate(cx, cy);
      g.scale(size / 90.0, size / 90.0);
      switch (icon) {
         case "picture":
            photos(g);
            break;
         case "camera":
            Icons.draw(g, "camera", 0.0, -2.0, 64.0, new Color(2368811));
            Ui.fill(g, Ui.circle(0.0, 1.2, 14.5), new Color(855570));
            Ui.fill(g, Ui.circle(0.0, 1.2, 10.0), Ui.down(-9.0, new Color(6067145), 11.0, new Color(1781066)));
            Ui.fill(g, Ui.circle(-3.4, -2.6, 2.8), new Color(255, 255, 255, 210));
            break;
         case "people":
            Ui.fill(g, Ui.round(-23.0, -31.0, 46.0, 62.0, 4.0), new Color(16513783));
            int[] tab = new int[]{14964556, 4171744, 4634722, 15776058};

            for (int i = 0; i < 4; i++) {
               Ui.fill(g, Ui.round(24.0, -28 + i * 14, 8.0, 12.0, 2.0), new Color(tab[i]));
            }

            int[][] face = new int[][]{
               {-14, -23, 28, 28, 14130292},
               {-14, -23, 28, 8, 4861212},
               {-10, -11, 7, 4, 16777215},
               {3, -11, 7, 4, 16777215},
               {-6, -11, 3, 4, 3625103},
               {3, -11, 3, 4, 3625103},
               {-6, -3, 12, 4, 8012849},
               {-14, 12, 28, 3, 11119022},
               {-14, 19, 19, 3, 13027018}
            };

            for (int[] r : face) {
               Ui.fill(g, new Rectangle(r[0], r[1], r[2], r[3]), new Color(r[4]));
            }
            break;
         default:
            if (!icon.equals("dots")) {
               Icons.draw(g, icon, 0.0, 2.6, 56.0, new Color(0, 0, 0, 62));
            }

            Icons.draw(g, icon, 0.0, 0.0, 56.0, Color.WHITE);
      }

      g.setTransform(old);
   }

   private void app(Graphics2D g, String icon, String label, int col, double cy, int top, int low, int count, Runnable act) {
      String said = Words.of(label);
      double cx = 87.5 + col * 121.7;
      int s = this.hot("app" + icon, cx - 50.0, cy - 50.0, 100.0, label.isEmpty() ? 100.0 : 124.0, () -> this.click(act));
      if (s == 0) {
         // An icon at rest looks the same every time, so it is made once.
         BufferedImage ready = this.icons.get(icon);
         if (ready == null) {
            ready = new BufferedImage(210, 210, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D once = Ui.graphics(ready);
            once.scale(1.5, 1.5);
            this.icon(once, icon, 70.0, 70.0, 0, top, low);
            once.dispose();
            this.icons.put(icon, ready);
         }

         AffineTransform at = AffineTransform.getTranslateInstance(cx - 70.0, cy - 70.0);
         at.scale(1.0 / 1.5, 1.0 / 1.5);
         g.drawImage(ready, at, null);
      } else {
         this.icon(g, icon, cx, cy, s, top, low);
      }

      if (!label.isEmpty()) {
         Ui.text(g, said, cx, cy + 65.5, 0, 18.5, new Color(0, 0, 0, 110), 1);
         Ui.text(g, said, cx, cy + 64.0, 0, 18.5, Color.WHITE, 1);
      }

      if (count > 0) {
         this.badge(g, cx + 38.0, cy - 38.0, count);
      }
   }

   private static void photos(Graphics2D g) {
      AffineTransform old = g.getTransform();
      g.rotate(-0.17);
      Ui.fill(g, Ui.round(-31.0, -27.0, 50.0, 40.0, 4.0), Color.WHITE);
      Ui.fill(g, Ui.round(-27.0, -23.0, 42.0, 32.0, 2.0), new Color(4095952));
      g.setTransform(old);
      g.rotate(0.09);
      Ui.shadow(g, Ui.round(-22.0, -14.0, 54.0, 43.0, 4.0), 1.4, 0.12);
      Ui.fill(g, Ui.round(-22.0, -14.0, 54.0, 43.0, 4.0), Color.WHITE);
      g.clip(new Rectangle(-18, -10, 46, 35));
      Ui.fill(g, new Rectangle(-18, -10, 46, 35), Ui.down(-10.0, new Color(5223669), 25.0, new Color(13495291)));
      Ui.fill(g, Ui.circle(17.0, -1.0, 5.0), new Color(16765503));
      Ui.fill(g, Ui.circle(-6.0, 34.0, 22.0), new Color(4042851));
      Ui.fill(g, Ui.circle(24.0, 38.0, 23.0), new Color(2788432));
      g.setClip(null);
      g.setTransform(old);
   }

   void badge(Graphics2D g, double cx, double cy, int n) {
      String s = n > 99 ? "99+" : String.valueOf(n);
      double w = Math.max(32.0, Ui.width(s, 2, 19.0) + 18.0);
      Ui.raise(g, Ui.round(cx - w / 2.0, cy - 16.0, w, 32.0, 16.0), Ui.RED, 2.4);
      Ui.text(g, s, cx, cy + 7.0, 2, 19.0, Color.WHITE, 1);
   }

   private void pill(Graphics2D g) {
      if (this.call != null && this.aside) {
         String s = Ui.fit(this.call.state().equals("on") ? Words.of("Back to the call") : Words.of("Calling %s", this.call.name()), 2, 19.0, 210.0);
         double w = Ui.width(s, 2, 19.0) + 36.0;
         int hot = this.hot("backtocall", 252.0 - w / 2.0, 20.0, w, 34.0, () -> {
            this.keep("fade");
            this.aside = false;
         });
         Ui.fill(g, Ui.round(252.0 - w / 2.0, 20.0, w, 34.0, 17.0), hot > 0 ? new Color(1806142) : new Color(2073928));
         Ui.text(g, s, 252.0, 43.0, 2, 19.0, Color.WHITE, 1);
      }
   }

   /** What moves goes under the top of the page. */
   void hangs(Graphics2D g, int y) {
      double much = Math.min(1.0, this.scroll / 30.0);
      g.setPaint(Ui.down(y, new Color(0, 0, 0, (int)((Ui.night ? 120.0 : 34.0) * much)), y + 11.0, new Color(0, 0, 0, 0)));
      g.fillRect(0, y, 540, 11);
   }

   void title(Graphics2D g, String s, Color paper) {
      this.title(g, Words.of(s), paper, Ui.INK);
   }

   void title(Graphics2D g, String s, Color paper, Color ink) {
      Ui.fill(g, new Rectangle(0, 0, 540, 134), paper);
      if (this.scroll > 1.0 && !LISTS.contains(this.page.name)) {
         this.hangs(g, 134);
      }

      this.status(g, ink);
      this.pill(g);
      int hot = this.hot("back", 6.0, 70.0, 56.0, 60.0, () -> this.click(this::back));
      if (hot > 0) {
         Ui.fill(g, Ui.circle(32.0, 100.0, 26.0), new Color(0, 0, 0, hot == 2 ? 36 : 18));
      }

      Icons.draw(g, "back", 30.0, 100.0, 32.0, Ui.BLUE);
      Ui.text(g, s, 70.0, 112.0, 2, 34.0, ink, 0);
   }

   void lines(Graphics2D g, double height, double top, double bottom) {
      this.most = height - (bottom - top);
      this.target = Math.clamp(this.target, 0.0, Math.max(0.0, this.most));
      if (!(this.most <= 0.0) && this.now - this.scrolled <= 900L) {
         this.wait = Math.min(this.wait, (int)(901L - this.now + this.scrolled));
         double h = Math.max(50.0, (bottom - top) * (bottom - top) / height);
         double y = top + 4.0 + (bottom - top - h - 8.0) * Math.clamp(this.scroll / this.most, 0.0, 1.0);
         if (this.view().equals("thread")) {
            y = top + bottom - h - y;
         }

         Ui.fill(g, Ui.round(531.0, y, 5.0, h, 2.5), new Color(0, 0, 0, 60));
      }
   }

   private void messages(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      List<String> pinned = List.of(this.host.get("pinned", "").split(","));
      List<Host.Chat> chats = this.host.chats().stream().sorted(Comparator.comparing(c -> !pinned.contains(c.id()))).toList();
      double y = 138.0 - this.scroll;

      for (Host.Chat c : chats) {
         if (y > 40.0 && y < 960.0) {
            int s = this.hot("chat" + c.id(), 0.0, y, 540.0, 98.0, () -> this.go("thread", c.id(), "push"));
            if (s > 0) {
               Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, y, 540.0, 98.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
            }

            Ui.face(g, this.host.head(c.id()), c.name(), 28.0, y + 15.0, 68.0);
            if (c.online()) {
               online(g, 92.0, y + 80.0, Color.WHITE);
            }

            String title = Ui.fit(c.name(), 2, 24.0, 250.0);
            Ui.text(g, title, 116.0, y + 43.0, 2, 24.0, Ui.INK, 0);
            boolean pin = pinned.contains(c.id());
            if (pin || s > 0 || this.over.equals("star" + c.id())) {
               double sx = 116.0 + Ui.width(title, 2, 24.0) + 20.0;
               int star = this.hot("star" + c.id(), sx - 16.0, y + 18.0, 32.0, 32.0, () -> this.click(() -> this.pin(c.id())));
               Icons.draw(g, "star", sx, y + 35.0, star > 0 ? 25.0 : 21.0, pin ? new Color(16757504) : new Color(12171712));
            }

            Ui.text(g, this.ago(c.time()), 512.0, y + 42.0, 0, 19.0, c.unread() > 0 ? Ui.BLUE : Ui.GREY, 2);
            String last = c.last().matches("[0-9a-f]{32,40}") ? "Photo" : c.last();
            last = Words.last(last);
            Ui.text(
               g,
               Ui.fit((c.mine() ? Words.of("You: ") : "") + last, c.unread() > 0 ? 1 : 0, 21.5, c.unread() > 0 ? 330.0 : 390.0),
               116.0,
               y + 75.0,
               c.unread() > 0 ? 1 : 0,
               21.5,
               c.unread() > 0 ? Ui.INK : Ui.GREY,
               0
            );
            if (c.unread() > 0) {
               String n = c.unread() > 99 ? "99+" : String.valueOf(c.unread());
               double w = Math.max(30.0, Ui.width(n, 2, 18.0) + 16.0);
               Ui.raise(g, Ui.round(512.0 - w, y + 54.0, w, 30.0, 15.0), Ui.BLUE, 1.8);
               Ui.text(g, n, 512.0 - w / 2.0, y + 75.5, 2, 18.0, Color.WHITE, 1);
            }

            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(116.0, y + 97.0, 424.0, 1.0), Ui.LINE);
         }

         y += 98.0;
      }

      if (chats.isEmpty()) {
         this.empty(g, "message", "No messages yet", "Click the pen to write to someone.");
      }

      this.lines(g, chats.size() * 98 + 60, 134.0, 960.0);
      this.title(g, "Messages", Color.WHITE);
      this.button(g, "new", "write", 490.0, 100.0, 27.0, new Color(15660287), Ui.BLUE, () -> this.go("people", "", "push"));
      this.button(g, "newgroup", "people", 426.0, 100.0, 27.0, new Color(15660287), Ui.BLUE, () -> {
         if (this.host.noExtras() == null) {
            this.go("newgroup", "", "push");
         } else {
            this.note(this.host.noExtras());
         }
      });
      this.foot(g, Color.WHITE);
   }

   void pin(String chat) {
      List<String> all = new ArrayList<>(List.of(this.host.get("pinned", "").split(",")));
      all.remove("");
      if (!all.remove(chat)) {
         all.add(chat);
      }

      this.host.set("pinned", String.join(",", all));
   }

   void empty(Graphics2D g, String icon, String a, String b) {
      Icons.draw(g, icon, 270.0, 410.0, 90.0, new Color(13027022));
      String title = Words.of(a);
      String under = Words.of(b);
      // Some languages need more room.
      Ui.text(g, title, 270.0, 500.0, 2, Math.min(27.0, 27.0 * 470.0 / Ui.width(title, 2, 27.0)), Ui.INK, 1);
      Ui.text(g, under, 270.0, 536.0, 0, Math.min(21.0, 21.0 * 480.0 / Ui.width(under, 0, 21.0)), Ui.GREY, 1);
   }

   static void online(Graphics2D g, double x, double y, Color paper) {
      Ui.fill(g, Ui.circle(x, y, 11.0), paper);
      Ui.fill(g, Ui.circle(x, y, 7.5), Ui.GREEN);
   }

   String[] who(String id) {
      for (Host.Chat c : this.host.chats()) {
         if (c.id().equals(id)) {
            return new String[]{c.name(), c.online() ? "online" : ""};
         }
      }

      for (Host.Person p : this.host.people()) {
         if (p.id().equals(id)) {
            return new String[]{p.name(), p.online() ? "online" : ""};
         }
      }

      return new String[]{id, ""};
   }

   private void thread(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      String id = this.page.arg;
      String[] who = this.who(id);
      Phone.Field f = this.field();
      String s = f.s.toString();
      double fx = 70.0;
      double fw = 452.0;
      List<int[]> rows = Ui.wrap(s, 0, 23.5, fw - 156.0);
      int row = 0;

      for (int i = 0; i < rows.size(); i++) {
         if (f.caret >= rows.get(i)[0]) {
            row = i;
         }
      }

      int show = Math.min(5, rows.size());
      int first = Math.clamp(row - show + 1L, 0, rows.size() - show);
      double fh = show * 25.0 + 20.0;
      double bottom = 914.0 - fh - 14.0 - (this.quick ? EMOJI_PANEL : 0) - this.talk.bar(id);
      List<Host.Line> lines = this.host.lines(id);
      double top = 168.0;
      double total = 18.0;
      if (lines != null) {
         Host.Line newest = lines.isEmpty() ? null : lines.getLast();
         boolean seen = newest != null && newest.mine() && !newest.kind().equals("c") && !newest.kind().equals("s") && this.host.read(id) >= newest.time();
         double under = seen ? 20.0 : 0.0;
         total += under;
         double[] size = new double[lines.size()];

         for (int ix = size.length - 1; ix >= 0; ix--) {
            total += size[ix] = this.height(lines, ix, who[0]);
         }

         double found = this.talk.seek(id, lines, size, bottom - top);
         if (found >= 0.0) {
            this.most = total - (bottom - top);
            this.scroll = this.target = Math.clamp(found, 0.0, Math.max(0.0, this.most));
         }

         g.clip(new java.awt.geom.Rectangle2D.Double(0.0, 0.0, 540.0, bottom));
         double y = (total < bottom - top ? top + total - 9.0 : bottom - 9.0 + this.scroll) - under;
         // The name of a button below would cover the half of this word.
         boolean covered = this.over.matches("send|voice|where|pic") && this.over.equals(this.tipFor) && this.now - this.tipAt >= 450L;
         if (seen && y + 10.0 < bottom && !covered) {
            Ui.text(g, Words.of("Seen"), 517.0, y + 10.0, 0, 17.0, Ui.GREY, 2);
         }


         for (int ix = size.length - 1; ix >= 0; ix--) {
            y -= size[ix];
            if (y < bottom && y + size[ix] > 120.0) {
               this.talk.light(g, lines.get(ix), y, size[ix]);
               this.bubble(g, lines, ix, y, who[0]);
            }
         }

         if (lines.isEmpty()) {
            Ui.text(g, Words.of("Say hello to %s", Ui.fit(who[0], 0, 22.0, 240.0)), 270.0, 500.0, 0, 22.0, Ui.GREY, 1);
         }

         this.lines(g, total, top, bottom);
         g.setClip(null);
      } else {
         Ui.text(g, Words.of("Loading…"), 270.0, 500.0, 0, 22.0, Ui.GREY, 1);
      }

      Color paper = new Color(16382459);
      Color link = new Color(681696);
      Ui.fill(g, new Rectangle(0, 0, 540, 165), paper);
      g.setPaint(Ui.down(165.0, new Color(0, 0, 0, Ui.night ? 130 : 30), 176.0, new Color(0, 0, 0, 0)));
      g.fillRect(0, 165, 540, 11);
      this.status(g, Ui.INK);
      this.pill(g);
      int hot = this.hot("back", 4.0, 72.0, 56.0, 58.0, () -> this.click(this::back));
      if (hot > 0) {
         Ui.fill(g, Ui.circle(30.0, 101.0, 25.0), new Color(0, 0, 0, hot == 2 ? 36 : 18));
      }

      Icons.draw(g, "back", 28.0, 101.0, 33.0, link);
      Ui.face(g, this.host.head(id), who[0], 239.0, 68.0, 61.0);
      if (!who[1].isEmpty()) {
         online(g, 291.0, 119.0, paper);
      }

      boolean group = this.isGroup(id);
      boolean writes = this.host.writes(id);
      if (writes) {
         this.wake(500);
      }

      String name = writes ? Words.of("%s is typing...", Ui.fit(who[0], 0, 18.5, 180.0)) : Ui.fit(who[0], 0, 18.5, 240.0) + (group ? " ›" : "");
      Ui.text(g, name, 270.0, 149.0, 0, 18.5, writes ? Ui.BLUE : Ui.INK, 1);
      if (group) {
         this.hot("groupinfo", 140.0, 64.0, 260.0, 96.0, () -> this.click(() -> this.go("group", id, "push")));
      } else if (!id.equals(EVERYBODY)) {
         this.hot("profile", 140.0, 64.0, 260.0, 96.0, () -> this.click(() -> this.go("profile", id, "push")));
      }

      Color way = this.host.noCalls() == null ? link : new Color(11053232);
      if (this.call != null && this.call.id().equals(id) && !this.call.state().equals("ended")) {
         way = Ui.GREEN;
      }
      Color none = new Color(0, 0, 0, 0);
      this.button(g, "search", "search", 88.0, 101.0, 25.0, none, link, () -> this.go("search", id, "push"));
      if (!group && !id.equals(EVERYBODY)) {
         this.button(g, "vcall", "camera", 435.0, 101.0, 27.0, none, way, () -> this.dial(id, true));
         this.button(g, "call", "phone", 497.0, 101.0, 27.0, none, way, () -> this.dial(id, false));
      }

      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, bottom, 540.0, 960.0 - bottom), Color.WHITE);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, bottom, 540.0, 2.0), Ui.LINE);
      double fy = 914.0 - fh;
      double mid = 891.5;
      this.talk.answering(g, id, bottom);
      if (this.quick) {
         this.picker(g, bottom + this.talk.bar(id));
      }

      this.button(g, "smile", "smile", 38.0, mid, 20.0, new Color(15856116), new Color(5000276), () -> this.quick = !this.quick);
      Shape box = Ui.round(fx, fy, fw, fh, 22.5);
      this.hot("field", fx, fy, fw, fh, () -> this.caret(f, rows, first, fx + 18.0, fy));
      Ui.sink(g, box, Ui.night ? new Color(0xECECF0) : new Color(0xF6F6F9));
      g.setStroke(new BasicStroke(1.5F));
      g.setColor(Ui.paper(this.over.equals("field") ? new Color(12040124) : new Color(13816536)));
      g.draw(box);

      for (int ixx = 0; ixx < show; ixx++) {
         int[] r = rows.get(first + ixx);
         double ty = fy + 30.0 + ixx * 25.0;
         Ui.text(g, s.substring(r[0], r[1]), fx + 18.0, ty, 0, 23.5, Ui.INK, 0);
         if (first + ixx == row && this.focus && this.now / 530L % 2L == 0L) {
            double cx = fx + 18.0 + Ui.width(s.substring(r[0], Math.min(f.caret, r[1])), 0, 23.5);
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(Math.round(cx), ty - 19.0, 2.0, 24.0), Ui.BLUE);
         }
      }

      if (s.isEmpty()) {
         Ui.text(g, Words.of("Text Message"), fx + 22.0, fy + 30.0, 0, 23.5, new Color(8750477), 0);
      }

      if (this.focus) {
         this.wait = Math.min(this.wait, (int)(530L - this.now % 530L));
      }

      int count = letters(s);
      if (count >= WARN) {
         Ui.text(g, count + "/" + LONGEST, 474.0, fy + 26.0, 1, 16.0, count >= LONGEST ? Ui.RED : Ui.GREY, 1);
      }

      this.button(g, "pic", "picture", 451.0, mid, 19.0, none, new Color(3947588), () -> this.go("gallery", id, "push"));
      boolean where = this.sure.equals("where");
      this.button(g, "where", "pin", 410.0, mid, 19.0, where ? Ui.RED : none, where ? Color.WHITE : new Color(3947588), () -> {
         if (this.host.noExtras() != null) {
            this.note(this.host.noExtras());
         } else if (where) {
            this.sure = "";
            this.host.sendPlace(id);
         } else {
            this.sure = "where";
            this.note(Words.of("Click again to send where you are to %s.", who[0]));
         }
      });
      boolean ready = !s.isBlank();
      if (this.host.recording().equals("voice")) {
         if (this.host.recordFull()) {
            this.endVoice(id);
         }

         Ui.fill(g, box, new Color(16773099));
         Ui.fill(g, Ui.circle(96.0, mid, this.now % 1000L < 500L ? 7.0 : 5.0), Ui.RED);
         Ui.text(g, span(this.host.recorded()), 114.0, mid + 8.0, 1, 22.0, Ui.RED, 0);
         Ui.text(g, Ui.fit(Words.of("Recording..."), 0, 20.0, 190.0), 180.0, mid + 7.0, 0, 20.0, Ui.GREY, 0);
         this.button(g, "dropvoice", "trash", 440.0, mid, 19.0, Ui.SOFT, Ui.RED, this.host::recordDrop);
         this.button(g, "sendvoice", "up", 497.0, mid, 19.0, Ui.BLUE, Color.WHITE, () -> this.endVoice(id));
         this.wake(100);
      } else if (ready) {
         this.button(g, "send", "up", 497.0, mid, 17.0, Ui.BLUE, Color.WHITE, this::send);
      } else {
         this.button(g, "voice", "mic", 497.0, mid, 17.0, new Color(15000809), new Color(4539725), () -> this.host.record(false));
      }
      this.bar(g, Ui.INK);
      if (this.talk.seeking()) {
         Ui.fill(g, Ui.round(130.0, 180.0, 280.0, 38.0, 19.0), new Color(2500139));
         Ui.text(g, Words.of("Loading…"), 270.0, 206.0, 1, 19.0, Color.WHITE, 1);
      }

      this.talk.menu(g, lines);
   }

   private void picker(Graphics2D g, double top) {
      for (int p = 0; p < Emoji.PAGES.length; p++) {
         int page = p;
         double x = 12.0 + p * 86.0;
         int h = this.hot("tab" + p, x, top + 6.0, 86.0, 38.0, () -> this.click(() -> this.tab = page));
         if (p == this.tab || h > 0) {
            Ui.fill(g, Ui.round(x + 8.0, top + 7.0, 70.0, 36.0, 18.0), p == this.tab ? Ui.SOFT : new Color(0, 0, 0, 12));
         }

         Ui.emoji(g, Emoji.PAGES[p][0], x + 30.0, top + 34.0, 23.0);
      }

      int[] cells = Emoji.PAGES[this.tab];

      for (int i = 0; i < cells.length; i++) {
         String glyph = Ui.emojiGlyph(cells[i]);
         double x = 10.0 + i % 10 * 52.0;
         double y = top + 48.0 + i / 10 * 46.0;
         int h = this.hot("emoji" + i, x, y, 52.0, 46.0, () -> this.click(() -> this.type(glyph)));
         if (h > 0) {
            Ui.fill(g, Ui.round(x + 3.0, y + 1.0, 46.0, 44.0, 14.0), h == 2 ? new Color(14342880) : Ui.SOFT);
         }

         Ui.emoji(g, cells[i], x + 9.0, y + 37.0, 30.0);
      }
   }

   private void zoomChips(Graphics2D g, double cx, double y, double each) {
      double zoom = this.host.zoom();
      double[] steps = this.host.cam() == Host.Cam.WEBCAM ? new double[]{1.0, 2.0, 4.0} : new double[]{0.5, 1.0, 2.0, 4.0};
      int near = 0;
      for (int i = 1; i < steps.length; i++) {
         near = Math.abs(Math.log(zoom / steps[i])) < Math.abs(Math.log(zoom / steps[near])) ? i : near;
      }

      double x = cx - each * steps.length / 2.0;
      Ui.fill(g, Ui.round(x - 3.0, y - 3.0, each * steps.length + 6.0, 36.0, 18.0), new Color(20, 20, 24, 95));

      for (int i = 0; i < steps.length; i++) {
         double to = steps[i];
         int h = this.hot("zoom" + i, x, y - 3.0, each, 36.0, () -> this.click(() -> this.host.zoom(to)));
         if (i == near || h > 0) {
            Ui.fill(g, Ui.round(x, y, each, 30.0, 15.0), i == near ? Color.WHITE : new Color(255, 255, 255, 50));
         }

         double shown = i == near ? zoom : to;
         String label = Math.abs(shown - Math.rint(shown)) < 0.05 ? String.valueOf((int)Math.rint(shown)) : String.format(java.util.Locale.ROOT, "%.1f", shown);
         Ui.text(g, each < 40.0 ? label : label + "×", x + each / 2.0, y + 20.5, 2, 15.0, i == near ? Ui.INK : Color.WHITE, 1);
         x += each;
      }
   }

   private void caret(Phone.Field f, List<int[]> rows, int first, double x0, double y0) {
      this.caret(f, rows, first, x0, y0, 25.0);
   }

   void caret(Phone.Field f, List<int[]> rows, int first, double x0, double y0, double each) {
      this.focus = true;
      int mx = this.flat() ? this.my : this.mx;
      int my = this.flat() ? 540 - this.mx : this.my;
      int[] r = rows.get(Math.clamp(first + (long)((my - y0 - 10.0) / each), 0, rows.size() - 1));
      int best = r[0];

      for (int i = r[0]; i <= Math.min(r[1], f.s.length()); i++) {
         if (Math.abs(x0 + Ui.width(f.s.substring(r[0], i), 0, 23.5) - mx) < Math.abs(x0 + Ui.width(f.s.substring(r[0], best), 0, 23.5) - mx)) {
            best = i;
         }
      }

      f.caret = best;
   }

   private List<int[]> rows(String s) {
      return this.wraps.computeIfAbsent(s, k -> Ui.wrap(k, 0, 23.5, 344.0));
   }

   private static boolean day(List<Host.Line> l, int i) {
      return i == 0 || l.get(i).time() - l.get(i - 1).time() > 3600000L;
   }

   private static boolean ends(List<Host.Line> l, int i) {
      return i == l.size() - 1
         || day(l, i + 1)
         || l.get(i + 1).mine() != l.get(i).mine()
         || !l.get(i + 1).from().equals(l.get(i).from())
         || !l.get(i + 1).kind().equals(l.get(i).kind());
   }

   private double height(List<Host.Line> l, int i, String chat) {
      Host.Line x = l.get(i);
      double h = this.tall(x) + (x.kind().equals("s") ? 0.0 : this.talk.above(x) + this.talk.below(x));
      return h + (day(l, i) ? 41 : 0) + (named(l, i, chat) ? 24 : 0) + (!ends(l, i) || i + 1 < l.size() && day(l, i + 1) ? 6 : 15);
   }

   /** How tall a message is without anything around it. */
   private double tall(Host.Line x) {
      return switch (x.kind()) {
         case "p" -> old(x.text()) ? 39.0 : (this.flat.contains(x.text()) ? FLAT_H : 384.0);
         case "c", "l" -> 39.0;
         case "a" -> 54.0;
         case "v" -> 160.0;
         case "s" -> 30.0;
         default -> this.rows(x.text()).size() * 25.0 + 14.0;
      };
   }

   private double broad(Host.Line x) {
      if (!x.kind().equals("p")) {
         return this.across(x);
      } else {
         return old(x.text()) ? Ui.width(Words.of("Old photo"), 0, 23.5) + 64.0 : (this.flat.contains(x.text()) ? FLAT_W : 216.0);
      }
   }

   private static boolean named(List<Host.Line> l, int i, String chat) {
      Host.Line x = l.get(i);
      return !x.mine()
         && !x.kind().equals("s")
         && !x.from().equals(chat)
         && (i == 0 || day(l, i) || l.get(i - 1).kind().equals("s") || !l.get(i - 1).from().equals(x.from()));
   }

   private static boolean old(String photo) {
      return photo.length() == 40;
   }

   private void bubble(Graphics2D g, List<Host.Line> l, int i, double y, String chat) {
      Host.Line x = l.get(i);
      if (day(l, i)) {
         String d = this.date(x.time()) + " ";
         String t = time(x.time());
         double w = Ui.width(d, 2, 18.0) + Ui.width(t, 0, 18.0);
         Ui.text(g, d, (540.0 - w) / 2.0, y + 26.0, 2, 18.0, new Color(6184550), 0);
         Ui.text(g, t, (540.0 + w) / 2.0, y + 26.0, 0, 18.0, new Color(7829375), 2);
         y += 41.0;
      }

      if (named(l, i, chat)) {
         Ui.text(g, Ui.fit(x.from(), 0, 17.5, 300.0), 37.0, y + 17.0, 0, 17.5, Ui.GREY, 0);
         y += 24.0;
      }

      if (x.kind().equals("s")) {
         Ui.text(g, Ui.fit(Words.said(x.text()), 0, 18.0, 480.0), 270.0, y + 21.0, 0, 18.0, Ui.GREY, 1);
         return;
      }

      y = this.talk.head(g, x, i, y);
      double high = this.tall(x);
      double w = this.broad(x);
      if (this.host.features21() && !x.kind().equals("c")) {
         boolean points = this.over.matches("(row|line|photo|clip|place|more|quote|react)" + i + "(-\\d+)?");
         this.hot("row" + i, 0.0, y, 540.0, high, null);
         this.hot("line" + i, x.mine() ? 519.0 - w : 22.0, y, w, high, () -> this.click(() -> this.talk.open(x)));
         this.body(g, l, i, y);
         if (points) {
            this.talk.more(g, x, i, x.mine() ? 519.0 - w - 27.0 : 22.0 + w + 27.0, y + high / 2.0);
         }
      } else {
         if (x.mine() && !x.kind().equals("c") && !old(x.text()) && this.host.noExtras() == null) {
            w += 48.0;
            this.hot("line" + i, 519.0 - w, y, w, high, null);
            boolean sure = this.sure.equals("line" + x.time());
            if (this.over.equals("line" + i) || this.over.equals("photo" + i) || this.over.equals("clip" + i) || this.over.equals("del" + i) || sure) {
               this.button(g, "del" + i, "trash", 519.0 - w + 20.0, y + high / 2.0, 17.0, sure ? Ui.RED : Ui.SOFT, sure ? Color.WHITE : Ui.GREY, () -> {
                  if (sure) {
                     this.sure = "";
                     this.host.deleteLine(this.page.arg, x.time());
                  } else {
                     this.sure = "line" + x.time();
                     this.note("Click again to delete this message.");
                  }
               });
            }
         }

         this.body(g, l, i, y);
      }

      this.talk.foot(g, x, i, y + high);
   }

   /** The message itself. */
   private void body(Graphics2D g, List<Host.Line> l, int i, double y) {
      Host.Line x = l.get(i);
      boolean clip = x.kind().equals("a") || x.kind().equals("v");
      if (clip) {
         this.recorded(g, x, i, y);
         return;
      }

      if (x.kind().equals("p") && !old(x.text())) {
         BufferedImage whole = this.small.containsKey(x.text() + 216) || this.flat.contains(x.text()) ? null : this.host.photo(x.text());
         if (whole != null && whole.getWidth() > whole.getHeight()) {
            this.flat.add(x.text());
            this.wake(16);
         }

         boolean flat = this.flat.contains(x.text());
         double w = flat ? FLAT_W : 216.0;
         double h = flat ? FLAT_H : 384.0;
         double px = x.mine() ? 519.0 - w : 22.0;
         BufferedImage p = (flat ? this.small(x.text(), (int)FLAT_W, (int)FLAT_H) : this.small(x.text(), 216, 384));
         int s = this.hot("photo" + i, px, y, w, h, p == null ? null : () -> this.go("photo", x.text(), "zoom"));
         if (p == null) {
            Ui.fill(g, Ui.round(px, y, w, h, 14.0), Ui.SOFT);
            Icons.draw(g, "picture", px + w / 2.0, y + h / 2.0, 52.0, new Color(11842749));
         } else {
            Ui.picture(g, p, px, y, w, h, 14.0);
         }

         if (s > 0) {
            Ui.fill(g, Ui.round(px, y, w, h, 14.0), new Color(255, 255, 255, 34));
         }
      } else {
         boolean mine = x.mine();
         boolean call = x.kind().equals("c");
         boolean text = x.kind().equals("t");
         boolean place = x.kind().equals("l");
         boolean missed = call && x.text().startsWith("Missed");
         String sx = text ? x.text() : (call ? Words.said(x.text()) : (place ? Ui.fit(x.text(), 0, 23.5, 380.0) : Words.of("Old photo")));
         List<int[]> rows = text ? this.rows(sx) : List.of(new int[]{0, sx.length()});
         double wx = 0.0;
         double hx = rows.size() * 25.0 + 14.0;
         double pad = text ? 0.0 : 32.0;

         for (int[] r : rows) {
            wx = Math.max(wx, Ui.width(sx.substring(r[0], r[1]).stripTrailing(), 0, 23.5));
         }

         wx = Math.max(48.0, wx + 32.0 + pad);
         double bx = mine ? 519.0 - wx : 22.0;
         Color c = !text ? new Color(15790324) : new Color(15000808);
         Color ink = !text ? (missed ? Ui.RED : new Color(4539725)) : (mine ? Color.WHITE : Ui.INK);
         Area a = new Area(Ui.round(bx, y, wx, hx, Math.min(hx / 2.0, 19.5)));
         if (ends(l, i) && text) {
            a.add(new Area(tail(mine ? bx + wx : bx, y + hx, mine ? 1 : -1)));
         }

         Ui.under(g, a, 1.5);
         Ui.fill(g, a, (Paint)(text && mine ? new GradientPaint(0.0F, 170.0F, new Color(2854391), 0.0F, 850.0F, new Color(26606)) : c));
         g.setPaint(Ui.down(y, new Color(255, 255, 255, Ui.night && !mine ? 16 : (mine ? 48 : 120)), y + Math.min(hx, 34.0), new Color(255, 255, 255, 0)));
         g.fill(a);
         if (mine && text || Ui.night) {
            Ui.edge(g, a, mine && text ? 90 : 34);
         }

         if (place) {
            int over = this.hot("place" + i, bx, y, wx, hx, () -> this.click(() -> this.go("map", x.text(), "push")));
            if (over > 0) {
               Ui.fill(g, a, new Color(0, 0, 0, over == 2 ? 30 : 14));
            }
         }

         if (!text) {
            Icons.draw(g, call ? "phone" : (place ? "pin" : "picture"), bx + 28.0, y + hx / 2.0, 23.0, ink);
         }

         for (int k = 0; k < rows.size(); k++) {
            Ui.text(g, sx.substring(rows.get(k)[0], rows.get(k)[1]).stripTrailing(), bx + 16.0 + pad, y + 7.0 + 19.5 + k * 25.0, 0, 23.5, ink, 0);
         }
      }
   }

   /** A voice message or a video in a chat. */
   private void recorded(Graphics2D g, Host.Line x, int i, double y) {
      String id = x.text();
      boolean voice = x.kind().equals("a");
      boolean plays = this.host.playing().equals(id);
      int length = this.host.clipLength(id);
      double w = this.across(x);
      double h = voice ? 54.0 : 160.0;
      double left = x.mine() ? 519.0 - w : 22.0;
      Color c = x.mine() ? Ui.BLUE : new Color(15000808);
      Color ink = x.mine() ? Color.WHITE : Ui.INK;
      BufferedImage first = voice || length < 0 ? null : this.small(id, 240, 160);
      this.hot("clip" + i, left, y, w, h, () -> this.click(() -> {
         if (!voice) {
            this.go("clip", id, "zoom");
            this.host.play(id);
         } else if (plays) {
            this.host.stopPlaying();
         } else {
            this.host.play(id);
         }
      }));
      if (first != null) {
         Ui.picture(g, first, left, y, w, h, 18.0);
      } else {
         Ui.raise(g, Ui.round(left, y, w, h, voice ? 27.0 : 18.0), voice ? c : new Color(40, 40, 46), 1.5);
      }

      if (voice) {
         Icons.draw(g, plays ? "stop" : "play", left + 30.0, y + 27.0, 26.0, ink);
         double done = plays ? this.host.progress() : 0.0;
         for (int k = 0; k < 24; k++) {
            // The bars belong to the message, so they are always the same for it.
            double high = 8.0 + Math.floorMod(id.hashCode() * (k + 3) >> 4, 20);
            Color bar = Ui.alpha(ink, k / 24.0 < done ? 1.0 : 0.45);
            g.setColor(Ui.night && !x.mine() ? Ui.alpha(Color.WHITE, k / 24.0 < done ? 1.0 : 0.45) : bar);
            g.fill(Ui.round(left + 54.0 + k * 6.6, y + 27.0 - high / 2.0, 3.6, high, 1.8));
         }

         if (length < 0 && this.host.loading(id)) {
            Ui.text(g, "·".repeat((int)(this.now / 300L % 3L) + 1), left + w - 16.0, y + 34.0, 2, 24.0, ink, 2);
            this.wake(150);
         }

         Ui.text(g, length < 0 ? "" : span(plays ? (int)(length * done) : length), left + w - 16.0, y + 34.0, 1, 18.0, ink, 2);
         if (plays) {
            this.wake(50);
         }
      } else {
         Ui.asIs(() -> Ui.fill(g, Ui.circle(left + w / 2.0, y + h / 2.0, 27.0), new Color(0, 0, 0, 130)));
         Icons.draw(g, "play", left + w / 2.0 + 2.0, y + h / 2.0, 30.0, Color.WHITE);
         if (length >= 0) {
            Ui.text(g, span(length), left + w - 14.0, y + h - 14.0, 2, 18.0, Color.WHITE, 2);
         }
      }
   }

   /** How wide the bubble of a text or a place is. */
   private double across(Host.Line x) {
      double w = 0.0;
      if (x.kind().equals("a")) {
         return 270.0;
      } else if (x.kind().equals("v")) {
         return 240.0;
      }

      if (x.kind().equals("t")) {
         for (int[] r : this.rows(x.text())) {
            w = Math.max(w, Ui.width(x.text().substring(r[0], r[1]).stripTrailing(), 0, 23.5));
         }
      } else {
         w = Ui.width(Ui.fit(x.text(), 0, 23.5, 380.0), 0, 23.5) + 32.0;
      }

      return Math.max(48.0, w + 32.0);
   }

   private static Shape tail(double x, double y, int dir) {
      Path2D p = new java.awt.geom.Path2D.Double();
      p.moveTo(x, y - 20.0);
      p.curveTo(x, y - 10.0, x + dir * 2, y - 5.0, x + dir * 7, y);
      p.lineTo(x - dir * 20, y);
      p.lineTo(x - dir * 20, y - 20.0);
      p.closePath();
      return p;
   }

   BufferedImage small(String photo, int w, int h) {
      String key = photo + w;
      BufferedImage s = this.small.get(key);
      if (s == null) {
         BufferedImage p = this.host.photo(photo);
         if (p != null) {
            this.small.put(key, s = Ui.cover(p, w, h));
         }
      }

      return s;
   }

   private void people(Graphics2D g) {
      boolean pick = !this.page.arg.isEmpty();
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      String find = this.field().s.toString().strip();
      Host.Friends friends = this.host.friends();
      List<Host.Person> all = this.host
         .people()
         .stream()
         .filter(p -> Talk.has(p.name(), find))
         .sorted(
            Comparator.<Host.Person, Boolean>comparing(p -> !Host.Friends.has(friends.friends(), p.id()))
               .thenComparing(p -> !p.online())
               .thenComparing(p -> p.name().toLowerCase())
         )
         .toList();
      List<Host.Person> requests = pick || !find.isEmpty() ? List.of() : friends.requests();
      double y = 206.0 - this.scroll;
      for (Host.Person p : requests) {
         if (y > 120.0 && y < 960.0) {
            this.profiles.request(g, p, y);
         }

         y += FriendPages.ROW;
      }


      for (Host.Person p : all) {
         if (y > 120.0 && y < 960.0) {
            int s = this.hot("man" + p.id(), 0.0, y, 540.0, 90.0, () -> {
               if (pick) {
                  this.host.sendPhoto(p.id(), this.page.arg);
                  this.note(Words.of(this.host.isClip(this.page.arg) ? "Video sent to %s" : "Photo sent to %s", p.name()));
                  this.back();
               } else {
                  this.go("thread", p.id(), "push");
               }
            });
            if (s > 0) {
               Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, y, 540.0, 90.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
            }

            Ui.face(g, this.host.head(p.id()), p.name(), 28.0, y + 13.0, 64.0);
            if (p.online()) {
               online(g, 88.0, y + 74.0, Color.WHITE);
            }

            Ui.text(g, Ui.fit(p.name(), 2, 24.0, 230.0), 112.0, y + 41.0, 2, 24.0, Ui.INK, 0);
            Ui.text(g, Words.of(p.online() ? "online" : "offline") + (Host.Friends.has(friends.friends(), p.id()) ? " · " + Words.of("friend") : ""), 112.0, y + 69.0, 0, 19.5, p.online() ? new Color(2068290) : Ui.GREY, 0);
            if (!pick && this.host.noCalls() == null && p.online()) {
               this.button(g, "pc" + p.id(), "phone", 416.0, y + 45.0, 28.0, new Color(15333613), new Color(2073928), () -> this.dial(p.id(), false));
               this.button(g, "pv" + p.id(), "video", 486.0, y + 45.0, 28.0, new Color(15397631), Ui.BLUE, () -> this.dial(p.id(), true));
            }

            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(112.0, y + 89.0, 428.0, 1.0), Ui.LINE);
         }

         y += 90.0;
      }

      if (all.isEmpty()) {
         this.empty(g, "people", find.isEmpty() ? "Nobody here yet" : "Nobody found", find.isEmpty() ? "Other players appear here." : "Try another name.");
      }

      this.lines(g, (all.size() + requests.size()) * 90 + 60, 202.0, 960.0);
      this.title(g, pick ? "Send to" : "People", Color.WHITE);
      this.finder(g);
      this.bar(g, Ui.INK);
   }

   /** The field to search in at the top of a list. */
   void finder(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 134, 540, 68), Color.WHITE);
      if (this.scroll > 1.0) {
         this.hangs(g, 202);
      }

      int sx = this.hot("field", 28.0, 138.0, 484.0, 52.0, () -> this.focus = true);
      Ui.sink(g, Ui.round(28.0, 138.0, 484.0, 52.0, 26.0), sx > 0 ? new Color(15132395) : new Color(15658738));
      Icons.draw(g, "search", 58.0, 164.0, 24.0, Ui.GREY);
      String t = this.field().s.toString();
      double tw = Math.min(Ui.width(t, 0, 23.0), 390.0);
      g.setClip(new Rectangle(82, 138, 404, 52));
      Ui.text(g, t, 84.0 + tw, 173.0, 0, 23.0, Ui.INK, 2);
      g.setClip(null);
      if (t.isEmpty()) {
         Ui.text(g, Words.of("Search"), 88.0, 173.0, 0, 23.0, new Color(7829375), 0);
      }

      if (this.focus) {
         this.wait = Math.min(this.wait, (int)(530L - this.now % 530L));
         if (this.now / 530L % 2L == 0L) {
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(84.0 + tw - Ui.width(t.substring(this.field().caret), 0, 23.0), 153.0, 2.0, 24.0), Ui.BLUE);
         }
      }
   }

   /** A field for a longer text, with so many rows. */
   void editor(Graphics2D g, String hint, double top, int show, double x, double w, boolean title) {
      Phone.Field f = this.field();
      String s = f.s.toString();
      List<int[]> rows = Ui.wrap(s, 0, 23.5, w);
      int row = 0;
      for (int i = 0; i < rows.size(); i++) {
         if (f.caret >= rows.get(i)[0]) {
            row = i;
         }
      }

      int first = Math.clamp(row - show + 1L, 0, Math.max(0, rows.size() - show));
      this.hot("field", x - 28.0, top, w + 56.0, show * 31.0 + 10.0, () -> this.caret(f, rows, first, x, top + 4.0, 31.0));

      for (int i = 0; i < Math.min(show, rows.size() - first); i++) {
         int[] r = rows.get(first + i);
         double y = top + 30.0 + i * 31.0;
         boolean head = title && s.lastIndexOf('\n', Math.max(0, r[0] - 1)) < 0 && first + i == 0;
         Ui.text(g, s.substring(r[0], r[1]), x, y, head ? 2 : 0, 23.5, Ui.INK, 0);
         if (first + i == row && this.blink()) {
            double at = x + Ui.width(s.substring(r[0], Math.min(f.caret, r[1])), head ? 2 : 0, 23.5);
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(Math.round(at), y - 19.0, 2.0, 24.0), Ui.BLUE);
         }
      }

      if (s.isEmpty()) {
         Ui.text(g, Ui.fit(Words.of(hint), 0, 23.5, w), x + 6.0, top + 30.0, 0, 23.5, new Color(8750477), 0);
      }
   }

   private void dark(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.down(0.0, DARK_TOP, 768.0, DARK_LOW));
   }

   private void shades(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 240), Ui.down(0.0, new Color(0, 0, 0, 135), 240.0, new Color(0, 0, 0, 0)));
      Ui.fill(g, new Rectangle(0, 560, 540, 400), Ui.down(560.0, new Color(0, 0, 0, 0), 960.0, new Color(0, 0, 0, 175)));
   }

   private void named(Graphics2D g, String under, double room) {
      if (Ui.tilt) {
         return;
      }

      double size = Ui.width(this.call.name(), 2, 36.0) > room ? 24.0 : 36.0;
      Ui.text(g, Ui.fit(this.call.name(), 2, size, room), 270.0, 133.0, 2, size, Color.WHITE, 1);
      Ui.text(g, Words.of(under), 270.0, 168.0, 0, 23.0, new Color(255, 255, 255, 235), 1);
   }

   private void label(Graphics2D g, String s, double x, double y) {
      if (Ui.tilt) {
         return;
      }

      Ui.text(g, Words.of(s), x, y, 0, 18.5, Color.WHITE, 1);
   }

   private void ringing(Graphics2D g) {
      this.dark(g);
      this.status(g, Color.WHITE);
      this.named(g, this.call.video() ? "Video call" : "Voice call", 480.0);
      double beat = this.now % 1600L / 1600.0;

      for (int i = 0; i < 2; i++) {
         double k = (beat + i * 0.5) % 1.0;
         double r = 84.0 + 62.0 * k;
         g.setStroke(new BasicStroke(3.0F));
         g.setColor(new Color(255, 255, 255, (int)(70.0 * (1.0 - k))));
         g.draw(Ui.circle(270.0, 400.0, r));
      }

      this.wait = Math.min(this.wait, 33);
      this.caller(g);
      this.button(g, "no", "end", 130.0, 780.0, 45.0, Ui.RED, Color.WHITE, this.host::hangup);
      this.label(g, "Decline", 130.0, 850.0);
      this.button(g, "yes", this.call.video() ? "video" : "phone", 410.0, 780.0, 45.0, Ui.GREEN, Color.WHITE, this.host::answer);
      this.label(g, "Accept", 410.0, 850.0);
      this.bar(g, Color.WHITE);
   }

   private void caller(Graphics2D g) {
      Ui.fill(g, Ui.circle(270.0, 400.0, 89.0), new Color(255, 255, 255, 60));
      Ui.face(g, this.host.head(this.call.id()), this.call.name(), 186.0, 316.0, 168.0);
   }

   private void calling(Graphics2D g) {
      boolean over = this.call.state().equals("ended");
      boolean film = !over && this.call.video() && this.host.cam() != Host.Cam.OFF;
      if (film) {
         this.videos.add(new Phone.Video(true, 0, 0, 540, 960, 0));
         this.shades(g);
      } else {
         this.dark(g);
      }

      this.status(g, Color.WHITE);
      if (over) {
         this.named(g, this.call.why() != null && !this.call.why().isEmpty() ? this.call.why() : "Call ended", 480.0);
      } else {
         this.named(g, Words.of("Calling") + ".".repeat((int)(this.now / 450L % 4L)), 480.0);
         this.wait = Math.min(this.wait, (int)(450L - this.now % 450L));
      }

      if (!film) {
         this.caller(g);
      }

      if (!over) {
         this.tools(g);
      }

      this.bar(g, Color.WHITE);
   }

   private void talking(Graphics2D g) {
      boolean own = this.host.cam() != Host.Cam.OFF;
      double seen = this.call.camera() ? this.buttons() : 1.0;
      if (this.call.camera()) {
         this.videos.add(new Phone.Video(false, 0, 0, 540, 960, 0));
         g.setComposite(AlphaComposite.SrcOver.derive((float)seen));
         this.shades(g);
      } else {
         this.dark(g);
         this.caller(g);
         if (this.call.video()) {
            Ui.text(g, Words.of("Camera is off"), 270.0, 530.0, 0, 23.0, new Color(255, 255, 255, 200), 1);
         }
      }

      this.status(g, Color.WHITE);
      long sec = Math.max(0L, this.now - this.call.since()) / 1000L;
      this.named(
         g, sec >= 3600L ? "%d:%02d:%02d".formatted(sec / 3600L, sec / 60L % 60L, sec % 60L) : "%02d:%02d".formatted(sec / 60L, sec % 60L), own ? 236.0 : 480.0
      );
      this.wait = Math.min(this.wait, 1000 - Math.floorMod(this.now - this.call.since(), 1000));
      if (this.call.muted()) {
         String off = Words.of("%s is muted", Ui.fit(this.call.name(), 0, 19.0, 220.0));
         double w = Ui.width(off, 0, 19.0) + 52.0;
         Ui.fill(g, Ui.round((540.0 - w) / 2.0, 184.0, w, 34.0, 17.0), GLASS);
         Icons.draw(g, "micoff", (540.0 - w) / 2.0 + 22.0, 201.0, 19.0, Color.WHITE);
         Ui.text(g, off, (540.0 + w) / 2.0 - 15.0, 207.0, 0, 19.0, Color.WHITE, 2);
      }

      if (own) {
         int x = 395;
         int y = 63;
         int w = 128;
         int h = 226;
         this.videos.add(new Phone.Video(true, x, y, w, h, 7));
         Composite old = g.getComposite();
         g.setComposite(AlphaComposite.Clear);
         g.fill(Ui.round(x, y, w, h, 7.0));
         g.setComposite(AlphaComposite.SrcOver);
         g.setStroke(new BasicStroke(1.6F));
         g.setColor(new Color(255, 255, 255, 110));
         g.draw(Ui.round(x, y, w, h, 7.0));
         g.setComposite(old);
         if (!this.away) {
            this.zoomChips(g, x + w / 2.0, y + h + 14.0, 32.0);
         }
      }

      this.tools(g);
      this.bar(g, Color.WHITE);
      g.setComposite(AlphaComposite.SrcOver);
   }

   private void tools(Graphics2D g) {
      if (!this.away) {
         boolean mute = this.host.muted();
         boolean loud = this.host.get("speaker", "on").equals("on");
         Host.Cam cam = this.host.cam();
         this.tool(g, 0, "micoff", "mute", mute, () -> this.host.mute(!mute));
         this.tool(g, 1, loud ? "speaker" : "speakeroff", "speaker", loud, () -> this.host.set("speaker", loud ? "off" : "on"));
         this.tool(g, 2, "camera", "camera", false, () -> {
            Host.Cam to = switch (cam) {
               case GAME -> Host.Cam.SELFIE;
               case SELFIE -> this.host.hasWebcam() ? Host.Cam.WEBCAM : Host.Cam.OFF;
               case WEBCAM -> Host.Cam.OFF;
               case OFF -> Host.Cam.GAME;
            };
            this.host.cam(to);

            this.note(switch (to) {
               case GAME -> "Camera: game view";
               case SELFIE -> "Camera: selfie";
               case WEBCAM -> "Camera: webcam";
               case OFF -> "Camera is off";
            });
         });
         this.tool(g, 3, "flip", "flip", false, () -> this.host.cam(cam == Host.Cam.GAME ? Host.Cam.SELFIE : Host.Cam.GAME));
         this.tool(g, 4, "message", "message", false, () -> {
            this.keep("fade");
            this.aside = true;
            if (!this.page.equals(new Phone.Page("thread", this.call.id()))) {
               if (this.page.equals(LOCK)) {
                  this.page = START;
               }

               this.back.push(this.page);
               this.change(new Phone.Page("thread", this.call.id()));
            }
         });
         this.button(g, "end", "end", 270.0, 830.0, 45.0, Ui.RED, Color.WHITE, this.host::hangup);
         this.label(g, "end", 270.0, 898.0);
         this.button(g, "rotate", "rotate", 185.0, 830.0, 22.0, new Color(112, 112, 118, 165), Color.WHITE, this::rotate);
         this.button(g, "quieter", "speaker", 355.0, 830.0, 22.0, new Color(112, 112, 118, 165), Color.WHITE, () -> {
            int now = VoicePage.value(this.host, "volume");
            int v = now < 100 ? 100 : (now < 150 ? 150 : (now < 200 ? 200 : 50));
            this.host.set("volume", String.valueOf(v));
            this.note(Words.of("Volume %s", v + "%"));
         });
      }
   }

   private void tool(Graphics2D g, int i, String icon, String label, boolean on, Runnable act) {
      double x = 70 + i * 100;
      this.button(g, "tool" + i, icon, x, 690.0, 34.0, on ? Color.WHITE : new Color(112, 112, 118, 165), on ? Ui.INK : Color.WHITE, act);
      this.label(g, label, x, 748.0);
   }

   /** How well the buttons over a camera picture can be seen: they go away while the mouse rests. */
   private double buttons() {
      long quiet = this.now - this.touched;
      if (quiet < REST) {
         this.wake((int)(REST - quiet) + 1);
         return 1.0;
      } else if (quiet < REST + 300L) {
         this.wake(16);
         return 1.0 - (quiet - REST) / 300.0;
      } else {
         return 0.0;
      }
   }

   private void camera(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.BLACK);
      Host.Cam cam = this.host.cam();
      boolean sees = cam == Host.Cam.WEBCAM || this.host.inWorld();
      boolean films = this.host.recording().equals("video");
      double seen = sees && cam != Host.Cam.OFF ? this.buttons() : 1.0;
      if (!sees) {
         Ui.text(g, Ui.fit(Words.of("Join a world to use the camera."), 0, 22.0, 500.0), 270.0, 470.0, 0, 22.0, new Color(255, 255, 255, 200), 1);
      } else if (cam != Host.Cam.OFF) {
         this.videos.add(new Phone.Video(true, 0, 0, 540, 960, 0));
         g.setComposite(AlphaComposite.Clear);
         g.fill(new Rectangle(0, 0, 540, 960));
         g.setComposite(AlphaComposite.SrcOver);
      }

      this.tools.view(g);
      Composite whole = g.getComposite();
      g.setComposite(AlphaComposite.SrcOver.derive((float)seen));
      Ui.fill(g, new Rectangle(0, 0, 540, 130), Ui.down(0.0, new Color(0, 0, 0, 110), 130.0, new Color(0, 0, 0, 0)));
      Ui.fill(g, new Rectangle(0, 790, 540, 170), Ui.down(790.0, new Color(0, 0, 0, 0), 960.0, new Color(0, 0, 0, 130)));
      this.status(g, Color.WHITE);
      this.button(g, "back", "close", 40.0, 90.0, 20.0, NONE, Color.WHITE, this::back);
      boolean filters = this.tools.draw(g);
      if (cam != Host.Cam.OFF && !filters) {
         this.zoomChips(g, 270.0, 782.0, 46.0);
      }

      List<String> all = this.host.gallery();
      BufferedImage last = all.isEmpty() ? null : this.small(all.getFirst(), 178, 178);
      int s = this.hot("last", 42.0, 846.0, 52.0, 52.0, () -> this.click(() -> this.go("gallery", "", "push")));
      if (last != null) {
         AffineTransform old = g.getTransform();
         if (Ui.tilt) {
            g.rotate(Math.PI / 2.0, 68.0, 872.0);
         }

         Ui.picture(g, last, 42.0, 846.0, 52.0, 52.0, 14.0);
         g.setTransform(old);
      } else {
         Icons.draw(g, "picture", 68.0, 872.0, 32.0, Color.WHITE);
      }

      if (s > 0) {
         Ui.fill(g, Ui.round(42.0, 846.0, 52.0, 52.0, 14.0), new Color(255, 255, 255, 50));
      }

      if (!films) {
         this.button(g, "film", "dot", 368.0, 872.0, 20.0, NONE, Ui.RED, () -> {
            if (sees && cam != Host.Cam.OFF) {
               this.tools.stop();
               this.host.record(true);
            }
         });
      }

      this.button(g, "turn", "flip", 472.0, 872.0, 26.0, NONE, Color.WHITE, () -> {
         Host.Cam to = cam == Host.Cam.GAME ? Host.Cam.SELFIE : (cam == Host.Cam.SELFIE && this.host.hasWebcam() ? Host.Cam.WEBCAM : Host.Cam.GAME);
         this.host.cam(to);
         if (to == Host.Cam.WEBCAM) {
            this.note("Camera: webcam");
         }
      });
      this.bar(g, Color.WHITE);
      if (films) {
         // While filming the time and the way to stop always stay.
         g.setComposite(whole);
         if (this.host.recordFull()) {
            this.endVideo();
         }

         Ui.fill(g, Ui.tilt ? Ui.round(253.0, 68.0, 34.0, 104.0, 17.0) : Ui.round(218.0, 74.0, 104.0, 32.0, 16.0), Ui.RED);
         Ui.text(g, "● " + span(this.host.recorded()), 270.0, Ui.tilt ? 126.0 : 96.0, 2, 17.0, Color.WHITE, 1);
         this.wake(250);
      }

      s = this.hot("shoot", 230.0, 832.0, 80.0, 80.0, films ? this::endVideo : this.tools::shutter);
      g.setStroke(new BasicStroke(4.0F));
      g.setColor(Color.WHITE);
      g.draw(Ui.circle(270.0, 872.0, 35.0));
      if (films) {
         Ui.fill(g, Ui.round(256.0, 858.0, 28.0, 28.0, 7.0), Ui.RED);
      } else {
         Ui.fill(g, Ui.circle(270.0, 872.0, s == 2 ? 25.0 : (s == 1 ? 30.0 : 28.5)), s == 2 ? new Color(13684950) : Color.WHITE);
      }

      g.setComposite(whole);
      if (this.now - this.flash < 180L) {
         Ui.fill(g, new Rectangle(0, 0, 540, 960), new Color(255, 255, 255, (int)(235.0 * (1.0 - (this.now - this.flash) / 180.0))));
         this.wait = Math.min(this.wait, 16);
      }
   }

   private void gallery(Graphics2D g) {
      boolean pick = !this.page.arg.isEmpty();
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      List<String> all = this.host.gallery();
      double side = 176.0;
      double gap = 6.0;
      long until = System.nanoTime() + 12_000_000L;

      for (int i = 0; i < all.size(); i++) {
         String p = all.get(i);
         double x = i % 3 * (side + gap);
         double y = 138.0 + i / 3 * (side + gap) - this.scroll;
         if (!(y < -40.0) && !(y > 960.0)) {
            // Reading many big photos at once would stop the phone, so they come one after the other.
            boolean late = System.nanoTime() > until && !this.small.containsKey(p + 178);
            BufferedImage img = late ? null : this.small(p, 178, 178);
            if (late) {
               this.wake(16);
            }

            int s = this.hot("shot" + p, x, y, side, side, () -> {
               if (pick) {
                  this.host.sendPhoto(this.page.arg, p);
                  this.host.sound("send");
                  this.back();
               } else {
                  this.go(this.host.isClip(p) ? "clip" : "photo", p, "zoom");
               }
            });
            if (img != null) {
               Ui.picture(g, img, x, y, side, side, 4.0);
               if (this.host.isClip(p)) {
                  Ui.fill(g, Ui.circle(x + side / 2.0, y + side / 2.0, 22.0), new Color(0, 0, 0, 130));
                  Icons.draw(g, "play", x + side / 2.0 + 1.5, y + side / 2.0, 24.0, Color.WHITE);
               }

            } else {
               Ui.fill(g, Ui.round(x, y, side, side, 4.0), Ui.SOFT);
            }

            if (s > 0) {
               Ui.fill(g, Ui.round(x, y, side, side, 4.0), new Color(255, 255, 255, s == 2 ? 110 : 60));
               if (pick) {
                  this.button(g, "shot" + p, "send", x + side / 2.0, y + side / 2.0, 27.0, Ui.BLUE, Color.WHITE, this.hits.getLast().act);
               }
            }
         }
      }

      if (all.isEmpty()) {
         this.empty(g, "picture", "No photos yet", "Take one with the camera.");
      }

      this.lines(g, Math.ceil(all.size() / 3.0) * (side + gap) + 60.0, 134.0, 960.0);
      this.title(g, pick ? "Send a photo" : "Photos", Color.WHITE);
      this.button(g, "tocam", "camera", 490.0, 100.0, 27.0, new Color(15660287), Ui.BLUE, () -> this.go("camera", "", "zoom"));
      this.foot(g, Color.WHITE);
   }

   /** A video or a voice, with play, send and delete. */
   private void clip(Graphics2D g) {
      String id = this.page.arg;
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.BLACK);
      boolean plays = this.host.playing().equals(id);
      BufferedImage p = this.host.isClip(id) ? this.host.frame(id) : null;
      if (p != null) {
         double k = Ui.tilt ? Math.min(960.0 / p.getWidth(), 540.0 / p.getHeight()) : Math.min(540.0 / p.getWidth(), 960.0 / p.getHeight());
         double w = p.getWidth() * k;
         double h = p.getHeight() * k;
         AffineTransform old = g.getTransform();
         if (Ui.tilt) {
            g.rotate(Math.PI / 2.0, 270.0, 480.0);
         }

         if (plays && this.host.sharp()) {
            int x = (int)(270.0 - w / 2.0);
            int y = (int)(480.0 - h / 2.0);
            g.setComposite(AlphaComposite.Clear);
            g.fill(new Rectangle(x, y, (int)w, (int)h));
            g.setComposite(AlphaComposite.SrcOver);
            g.setTransform(old);
            this.videos.add(Ui.tilt ? new Phone.Video(true, (int)(270.0 - h / 2.0), (int)(480.0 - w / 2.0), (int)h, (int)w, 0) : new Phone.Video(true, x, y, (int)w, (int)h, 0));
         } else {
            g.drawImage(p, (int)(270.0 - w / 2.0), (int)(480.0 - h / 2.0), (int)w, (int)h, null);
            g.setTransform(old);
         }
      } else {
         Ui.text(g, Words.of("Loading…"), 270.0, 500.0, 0, 22.0, Color.WHITE, 1);
      }

      this.shades(g);
      this.status(g, Color.WHITE);
      this.button(g, "back", "back", 46.0, 96.0, 24.0, GLASS, Color.WHITE, this::back);
      this.button(g, "rotate", "rotate", 494.0, 96.0, 24.0, GLASS, Color.WHITE, this::rotate);
      if (!plays) {
         this.button(g, "play", "play", 270.0, 480.0, 44.0, GLASS, Color.WHITE, () -> this.host.play(id));
      } else {
         this.hot("pause", 0.0, 140.0, 540.0, 620.0, this.host::stopPlaying);
         this.wake(33);
      }

      Ui.fill(g, Ui.round(40.0, 780.0, 460.0, 6.0, 3.0), new Color(255, 255, 255, 80));
      Ui.fill(g, Ui.round(40.0, 780.0, Math.max(6.0, 460.0 * (plays ? this.host.progress() : 0.0)), 6.0, 3.0), Color.WHITE);
      if (this.host.gallery().contains(id)) {
         boolean sure = this.sure.equals(id);
         this.button(g, "sendclip", "send", 200.0, 850.0, 32.0, GLASS, Color.WHITE, () -> this.go("people", id, "push"));
         this.label(g, "Send", 200.0, 906.0);
         this.button(g, "delclip", "trash", 340.0, 850.0, 32.0, sure ? Ui.RED : GLASS, Color.WHITE, () -> {
            if (sure) {
               this.host.deletePhoto(id);
               this.back();
            } else {
               this.sure = id;
            }
         });
         this.label(g, sure ? "Really?" : "Delete", 340.0, 906.0);
      }

      this.bar(g, Color.WHITE);
   }

   private void photo(Graphics2D g) {
      String id = this.page.arg;
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.BLACK);
      BufferedImage p = this.host.photo(id);
      if (p != null) {
         double k = Ui.tilt ? Math.min(960.0 / p.getWidth(), 540.0 / p.getHeight()) : Math.min(540.0 / p.getWidth(), 960.0 / p.getHeight());
         double w = p.getWidth() * k;
         double h = p.getHeight() * k;
         AffineTransform old = g.getTransform();
         if (Ui.tilt) {
            g.rotate(Math.PI / 2.0, 270.0, 480.0);
         }

         Ui.picture(g, p, 270.0 - w / 2.0, 480.0 - h / 2.0, w, h, 0.0);
         g.setTransform(old);
      } else {
         Ui.text(g, Words.of("Loading…"), 270.0, 500.0, 0, 22.0, Color.WHITE, 1);
      }

      this.shades(g);
      this.status(g, Color.WHITE);
      this.button(g, "back", "back", 46.0, 96.0, 24.0, GLASS, Color.WHITE, this::back);
      this.button(g, "rotate", "rotate", 494.0, 96.0, 24.0, GLASS, Color.WHITE, this::rotate);
      boolean own = this.host.gallery().contains(id);
      String[] names = own ? new String[]{"Send", "Save", "Wallpaper", this.sure.equals(id) ? "Really?" : "Delete"} : new String[]{"Save", "Wallpaper"};

      for (int i = 0; i < names.length; i++) {
         String n = names[i];
         double x = 270.0 + (i - (names.length - 1) / 2.0) * 126.0;
         this.button(
            g,
            "do" + i,
            n.equals("Send") ? "send" : (n.equals("Save") ? "save" : (n.equals("Wallpaper") ? "brush" : "trash")),
            x,
            850.0,
            32.0,
            this.sure.equals(id) && i == 3 ? Ui.RED : GLASS,
            Color.WHITE,
            () -> {
               switch (n) {
                  case "Send":
                     this.go("people", id, "push");
                     break;
                  case "Save":
                     this.host.savePhoto(id);
                     break;
                  case "Wallpaper":
                     this.host.set("wallpaper", id);
                     this.note("New wallpaper");
                     break;
                  case "Delete":
                     this.sure = id;
                     break;
                  default:
                     this.host.deletePhoto(id);
                     this.back();
               }
            }
         );
         this.label(g, n, x, 906.0);
      }

      this.bar(g, Color.WHITE);
   }

   private void settings(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      double top = 138.0 - this.scroll;
      double y = top;
      y = this.card(g, "Wallpaper", y, 546.0);
      String wp = this.host.get("wallpaper", "0");

      for (int i = 0; i < 6; i++) {
         String k = String.valueOf(i);
         double x = 48 + i % 3 * 152;
         double ty = y + 22.0 + i / 3 * 224;
         BufferedImage t = this.small.get("wall" + i);
         if (t == null && this.wait > 16) {
            this.small.put("wall" + i, t = Ui.cover(Walls.paint(i), 140, 210));
            this.wait = 16;
         }

         int s = this.hot("wall" + i, x, ty, 140.0, 210.0, () -> this.click(() -> this.host.set("wallpaper", k)));
         if (t != null) {
            Ui.picture(g, t, x, ty, 140.0, 210.0, 20.0);
         } else {
            Ui.fill(g, Ui.round(x, ty, 140.0, 210.0, 20.0), Ui.SOFT);
         }

         if (k.equals(wp) || s > 0) {
            g.setStroke(new BasicStroke(4.5F));
            g.setColor(k.equals(wp) ? Ui.BLUE : new Color(0, 122, 255, 110));
            g.draw(Ui.round(x - 1.0, ty - 1.0, 142.0, 212.0, 21.0));
         }

         if (k.equals(wp)) {
            Ui.fill(g, Ui.circle(x + 116.0, ty + 186.0, 15.0), Ui.BLUE);
            Icons.draw(g, "check", x + 116.0, ty + 186.0, 18.0, Color.WHITE);
         }
      }

      boolean mine = wp.length() > 1;
      int o = this.hot("wallown", 24.0, y + 480.0, 492.0, 66.0, () -> this.click(() -> this.go("gallery", "", "push")));
      if (o > 0) {
         Ui.fill(g, Ui.round(28.0, y + 484.0, 484.0, 58.0, 18.0), new Color(0, 0, 0, o == 2 ? 26 : 12));
      }

      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y + 467.0, 464.0, 1.0), Ui.LINE);
      Icons.draw(g, "picture", 62.0, y + 507.0, 28.0, Ui.BLUE);
      Ui.text(g, Words.of(mine ? "Your own photo" : "Use your own photo"), 90.0, y + 515.0, 0, 22.5, Ui.INK, 0);
      if (mine) {
         Icons.draw(g, "check", 480.0, y + 507.0, 25.0, Ui.BLUE);
      }

      y += 576.0;
      y = this.card(g, "Case", y, 92.0);
      String cc = this.host.get("case", "C8161D");

      for (int i = 0; i < CASES.length; i++) {
         String kx = "%06X".formatted(CASES[i]);
         double xx = 72.0 + i * 56.5;
         int sx = this.hot("case" + i, xx - 27.0, y + 19.0, 54.0, 54.0, () -> this.click(() -> this.host.set("case", kx)));
         Color cover = new Color(CASES[i]);
         Shape round = Ui.circle(xx, y + 46.0, sx == 1 ? 21.5 : 20.0);
         Ui.asIs(() -> Ui.raise(g, round, cover, 2.6));
         g.setStroke(new BasicStroke(1.2F));
         g.setColor(Ui.night ? new Color(255, 255, 255, 50) : new Color(0, 0, 0, 30));
         g.draw(round);
         if (kx.equalsIgnoreCase(cc)) {
            g.setStroke(new BasicStroke(3.0F));
            g.setColor(Ui.BLUE);
            g.draw(Ui.circle(xx, y + 46.0, 25.5));
         }
      }

      y += 122.0;
      y = this.card(g, "Sound", y, 324.0);
      this.toggle(g, "Phone sounds", "Ringing, keys and new messages", "sound", "on", y);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y + 83.0, 464.0, 1.0), Ui.LINE);
      this.toggle(g, "Quiet", "No banners for new messages", "quiet", "off", y + 84.0);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y + 167.0, 464.0, 1.0), Ui.LINE);
      this.link(g, "voice", "Voice and microphone", "", y + 177.0);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y + 255.0, 464.0, 1.0), Ui.LINE);
      this.link(g, "ringtone", "Ringing tone", Tones.chosen(this.host, ""), y + 256.0);
      y += 354.0;
      y = this.card(g, "Calls", y, 168.0);
      this.toggle(g, "Game sounds in calls", "Hear what happens around your friend", "callsounds", "on", y);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y + 83.0, 464.0, 1.0), Ui.LINE);
      this.toggle(g, "Small phone on the right", "So it does not cover the chat", "side", "off", y + 84.0);
      y += 198.0;
      y = this.card(g, "Look", y, 84.0);
      this.toggle(g, "Dark mode", "Easier on the eyes at night", "dark", "off", y);
      y += 114.0;
      y = this.card(g, "Updates", y, 84.0);
      this.toggle(g, "Update by itself", "New versions come when you restart", "update", "on", y);
      y += 114.0;
      y = this.card(g, "Privacy", y, 168.0);
      this.toggle(g, "Only friends", "Others cannot write or call", "onlyfriends", "off", y);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y + 83.0, 464.0, 1.0), Ui.LINE);
      this.toggle(g, "Hide \"Seen\"", "Nobody sees when you read", "hideseen", "off", y + 84.0);
      y += 198.0;
      y = this.card(g, "Language", y, Words.LANGUAGES.length * 62);
      String speaks = this.host.get("language", Words.standard());
      for (String[] language : Words.LANGUAGES) {
         int over = this.hot("language" + language[0], 24.0, y, 492.0, 62.0, () -> this.click(() -> this.host.set("language", language[0])));
         if (over > 0) {
            Ui.fill(g, Ui.round(28.0, y + 3.0, 484.0, 56.0, 18.0), new Color(0, 0, 0, over == 2 ? 26 : 12));
         }

         Ui.text(g, language[1], 48.0, y + 39.0, 0, 22.5, Ui.INK, 0);
         if (language[0].equals(speaks)) {
            Icons.draw(g, "check", 480.0, y + 31.0, 25.0, Ui.BLUE);
         }

         y += 62.0;
      }

      y += 30.0;
      y = this.card(g, "Letters", y, 84.0);
      this.toggle(g, "Block letters", "Letters like in the game", "font", "inter", y);
      y += 114.0;
      y = this.card(g, "Camera", y, 84.0);
      this.toggle(g, "Smooth camera", "Up to 60 fps. Turn off if chunks lag", "smooth", "on", y);
      y += 114.0;
      if (this.host.me() != null) {
         Ui.text(g, Words.of("Signed in as %s", this.host.me()), 270.0, y + 44.0, 0, 20.0, Ui.GREY, 1);
      }

      Ui.text(g, "AkhuPhone " + this.host.version(), 270.0, y + 72.0, 0, 18.0, Ui.GREY, 1);
      this.lines(g, y - top + 140.0, 134.0, 960.0);
      this.title(g, "Settings", Ui.PAPER);
      this.foot(g, Ui.PAPER);
   }

   /** A row that opens another page. */
   private void link(Graphics2D g, String page, String name, String now, double y) {
      int s = this.hot(page, 24.0, y, 492.0, 68.0, () -> this.click(() -> this.go(page, "", "push")));
      if (s > 0) {
         Ui.fill(g, Ui.round(28.0, y + 4.0, 484.0, 60.0, 20.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Ui.text(g, Words.of(name), 48.0, y + 42.0, 1, 23.0, Ui.INK, 0);
      Ui.text(g, now, 474.0, y + 42.0, 0, 20.0, Ui.GREY, 2);
      Icons.draw(g, "next", 492.0, y + 34.0, 20.0, new Color(11053232));
   }

   /** A card to choose a microphone or a speaker. */
   double devices(Graphics2D g, String title, String key, String none, List<String> all, double from) {
      double y = this.card(g, title, from, Math.max(1, all.size()) * 66);
      if (all.isEmpty()) {
         Ui.text(g, Words.of(none), 48.0, y + 41.0, 0, 22.5, Ui.GREY, 0);
         return y + 66.0;
      }

      String chosen = this.host.get(key, all.getFirst());
      for (int i = 0; i < all.size(); i++) {
         String name = all.get(i);
         int s = this.hot(key + i, 24.0, y, 492.0, 66.0, () -> this.click(() -> this.host.set(key, name)));
         if (s > 0) {
            Ui.fill(g, Ui.round(28.0, y + 4.0, 484.0, 58.0, 18.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
         }

         Ui.text(g, Ui.fit(Words.of(name).replace("OpenAL Soft on ", ""), 0, 22.5, 390.0), 48.0, y + 41.0, 0, 22.5, Ui.INK, 0);
         if (name.equals(chosen)) {
            Icons.draw(g, "check", 480.0, y + 33.0, 25.0, Ui.BLUE);
         }

         if (i > 0) {
            Ui.fill(g, new java.awt.geom.Rectangle2D.Double(48.0, y, 464.0, 1.0), Ui.LINE);
         }

         y += 66.0;
      }

      return y;
   }

   double card(Graphics2D g, String name, double y, double h) {
      Ui.text(g, Words.of(name), 44.0, y + 26.0, 2, 20.0, Ui.GREY, 0);
      Ui.raise(g, Ui.round(24.0, y + 40.0, 492.0, h, 26.0), Ui.CARD, 3.0);
      return y + 40.0;
   }

   void toggle(Graphics2D g, String name, String under, String key, String standard, double y) {
      String yes = key.equals("font") ? "block" : "on";
      String no = key.equals("font") ? "inter" : "off";
      boolean on = this.host.get(key, standard).equals(yes);
      int s = this.hot("set" + key, 24.0, y, 492.0, 84.0, () -> this.click(() -> this.host.set(key, on ? no : yes)));
      if (s > 0) {
         Ui.fill(g, Ui.round(28.0, y + 4.0, 484.0, 76.0, 20.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Ui.text(g, Words.of(name), 48.0, y + 37.0, 1, 23.0, Ui.INK, 0);
      Ui.text(g, Words.of(under), 48.0, y + 64.0, 0, 18.5, Ui.GREY, 0);
      knob(g, on, y + 23.0);
   }

   /** A switch at the right side of a page. */
   static void knob(Graphics2D g, boolean on, double y) {
      Ui.sink(g, Ui.round(428.0, y, 66.0, 38.0, 19.0), on ? Ui.GREEN : new Color(13882330));
      Shape k = Ui.circle(on ? 475.0 : 447.0, y + 19.0, 16.5);
      Ui.asIs(() -> Ui.raise(g, k, new Color(0xF4F4F6), 2.6));
   }

   static String format(String p, long t) {
      return DateTimeFormatter.ofPattern(p, Words.locale()).format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()));
   }

   /** Only English puts the month first. */
   static String day(long t) {
      return format(Words.locale().getLanguage().equals("en") ? "EEEE, MMMM d" : "EEEE, d MMMM", t);
   }

   private static String time(long t) {
      return format("HH:mm", t);
   }

   private long days(long t) {
      return Instant.ofEpochMilli(this.now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
         - Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay();
   }

   private String date(long t) {
      long d = this.days(t);
      return d <= 0L ? Words.of("Today") : (d == 1L ? Words.of("Yesterday") : format(d < 7L ? "EEEE" : "MMM d", t));
   }

   String ago(long t) {
      return this.days(t) <= 0L ? time(t) : this.date(t);
   }

   static final class Field {
      final StringBuilder s = new StringBuilder();
      int caret;
   }

   private record Hit(String id, Rectangle2D area, Runnable act) {
   }

   public static enum Key {
      ENTER,
      UP,
      DOWN,
      BACKSPACE,
      DELETE,
      LEFT,
      RIGHT,
      HOME,
      END,
      SPACE;
   }

   record Page(String name, String arg) {
   }

   /** A picture that the graphics card draws: a camera, or with web the browser, which may lie on its side. */
   public record Video(boolean own, boolean web, boolean lies, int x, int y, int w, int h, int r) {
      public Video(boolean own, int x, int y, int w, int h, int r) {
         this(own, false, false, x, y, w, h, r);
      }
   }
}
