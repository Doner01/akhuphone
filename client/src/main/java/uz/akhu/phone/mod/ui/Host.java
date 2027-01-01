package uz.akhu.phone.mod.ui;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Consumer;

public interface Host {
   String me();

   String noCalls();

   List<Host.Chat> chats();

   List<Host.Person> people();

   List<Host.Line> lines(String var1);

   void open(String var1);

   void older(String var1);

   void send(String var1, String var2);

   void sendPhoto(String var1, String var2);

   BufferedImage head(String var1);

   BufferedImage photo(String var1);

   List<String> gallery();

   void takePhoto();

   void deletePhoto(String var1);

   Host.Call call();

   void call(String var1, boolean var2);

   void answer();

   void hangup();

   boolean muted();

   void mute(boolean var1);

   Host.Cam cam();

   void cam(Host.Cam var1);

   boolean hasWebcam();

   /** Whether there is a world to film. In the main menu there is none. */
   default boolean inWorld() {
      return true;
   }

   List<String> microphones();

   List<String> speakers();

   /** Plays the own microphone back to the player. */
   default void testMic(boolean on) {
   }

   /** What the microphone hears, from 0 to 1, or -1 while it is closed. */
   default double micLevel() {
      return -1.0;
   }

   String get(String var1, String var2);

   void set(String var1, String var2);

   void sound(String var1);

   /** Why groups, recent calls and the location do not work right now, or null. */
   String noExtras();

   /** Until when the other one has read this private chat. */
   long read(String chat);

   /** Whether the other one is writing in this chat now. */
   boolean writes(String chat);

   void typing(String chat);

   void deleteLine(String chat, long time);

   void sendPlace(String chat);

   List<Host.Recent> calls();

   void loadCalls();

   /** The group as last heard from the server, or null. */
   Host.Group group(String chat);

   void loadGroup(String chat);

   void newGroup(String name, List<String> members, Consumer<String> made);

   void groupAdd(String chat, String who);

   void groupRemove(String chat, String who);

   void groupLeave(String chat);

   Host.Friends friends();

   /** Sends a friend request ("ask"), accepts one ("yes") or ends whatever there is ("no"). */
   void friend(String who, String what);

   void block(String who, boolean on);

   /** Copies a photo into the screenshots of the game. */
   void savePhoto(String photo);

   /** Starts a recording: a video with the camera, or only the voice. */
   void record(boolean video);

   /** "video", "voice", or an empty text while nothing is recorded. */
   String recording();

   /** Milliseconds recorded so far. */
   int recorded();

   boolean recordFull();

   void recordDrop();

   void recordEnd(Consumer<String> done);

   /** Whether this is a video or a voice message and not a photo. */
   boolean isClip(String id);

   /** Milliseconds, or -1 while it is not loaded. */
   int clipLength(String id);

   void play(String id);

   void stopPlaying();

   /** Empty without the mods for it, and while they are installed gets with the percent, restart, offline, old or loader. With them wait, loads, on, or failed. */
   default String webState() {
      return "";
   }

   /** Whether a video of the page wants the whole screen. */
   default boolean webFull() {
      return false;
   }

   default String webAddress() {
      return "";
   }

   /** open, load, back, reload, close or install. */
   default void web(String what, String url) {
   }

   /** Whether its pictures come from the camera layer, sharper than the phone draws. */
   default boolean sharp() {
      return false;
   }

   /** What is playing now, or an empty text. */
   String playing();

   double progress();

   /** The picture a video shows now, or its first one. */
   BufferedImage frame(String id);

   /** The name of the key that opens the phone and answers a call. */
   default String key() {
      return "K";
   }

   default String version() {
      return "";
   }

   default double zoom() {
      return 1.0;
   }

   default void zoom(double to) {
   }

   /** Whether answers, reactions and forwarding work: the server knows them, here or through the link from elsewhere. */
   default boolean features21() { return false; }

   /** Why news, reports and shared locations do not work right now, or null. */
   default String noServer() { return "This needs a newer server."; }

   default void reply(String chat, long time, String text) { }

   /** Reacts to a message. The same reaction again takes it back. */
   default void react(String chat, long time, String emoji) { }

   default void forward(String chat, long time, String to) { }

   /** Whether there is nothing older in this chat than what is loaded. */
   default boolean complete(String chat) { return true; }

   /** Whether this photo or recording is on its way. */
   default boolean loading(String id) { return false; }

   /** Plays a ringing tone once. */
   default void tone(String id) { }

   /** The time of the world in ticks, what the sky does (clear, cloud, rain, snow, storm, or none in the Nether and the End), and the name of the biome. */
   record Sky(long time, String sky, String place) {
   }

   /** Null while there is no world. */
   default Sky sky() { return null; }

   default MapView map() { return MapView.EMPTY; }

   /** The ground with x and z in the upper left corner and so many blocks in every pixel, or null. Unknown places are clear. */
   default BufferedImage terrain(int x, int z, int step, int w, int h) { return null; }

   default void loadMap() { }

   default void shareLocation(boolean on) { }

   /** Everything a report carries, in the words the server gets. */
   default String reportPreview(String description) { return ""; }

   default void sendReport(String description, Runnable done) { }

   default void copyReport(String description) { }

   /** How many reports wait, or -1 for players who may not read them. */
   default int reportCount() { return -1; }

   default List<Report> reports() { return List.of(); }

   default void loadReports() { }

   /** Gets the whole report, with the mods. */
   default void openReport(long time) { }

   default void deleteReport(long time) { }

   default News news() { return News.NONE; }

   default void loadNews() { }

   default void postNews(String title, String text, Runnable done) { }

   default void deleteNews(long time) { }

   record NewsItem(long time, String from, String title, String text) { }

   /** News, the newest first, and whether this player may write some. */
   record News(List<NewsItem> news, boolean post) {
      public static final News NONE = new News(List.of(), false);
   }

   /** Mods and errors are null until the report is opened. */
   record Report(long time, String from, String text, String mod, String minecraft, List<String> mods, List<String> errors) {
      /** The whole report as a text. It is in English, for the owner of the server. */
      public static String words(Report r) {
         return r.text + "\n\nAkhuPhone " + r.mod + ", Minecraft " + r.minecraft
            + (r.errors == null ? "" : "\nPhone errors: " + (r.errors.isEmpty() ? "none" : String.join(", ", r.errors)))
            + (r.mods == null ? "" : "\nMods: " + (r.mods.isEmpty() ? "none" : String.join(", ", r.mods)));
      }
   }

   record MapFriend(String id, String name, int x, int z) { }

   record MapPoint(String world, int x, int y, int z) {
      /** Somebody clicked on the map, and a map does not know how high that is. */
      public static final int NO_HEIGHT = Integer.MIN_VALUE;

      public String numbers() {
         return this.y == NO_HEIGHT ? "x " + this.x + "  z " + this.z : this.x + "  " + this.y + "  " + this.z;
      }
   }

   /** Where the player is, who shares where they are, and where the player died last. Without a world its name is empty. */
   record MapView(String world, int x, int y, int z, List<MapFriend> friends, boolean sharing, MapPoint death) {
      public static final MapView EMPTY = new MapView("", 0, 0, 0, List.of(), false, null);
      public MapView { friends = friends == null ? List.of() : List.copyOf(friends); }
   }

   /** Sends a place chosen on the map of the world the player is in. */
   default void sendSpot(String chat, MapPoint spot) { }

   /** Sends where the player died last. */
   default void sendDeath(String chat) { }

   /** Whether the phone is on its server, so that the map around the player is the map of the messages. */
   default boolean atHome() { return true; }

   default String leaderProblem() { return noServer(); }
   default String leaders(String game) { return "{}"; }
   default void leaderScore(String game, long score) { }

   default String chess(String chat) { return ""; }

   default void chess(String chat, String action, String from, String to, String promotion) { }

   public record Call(String state, String id, String name, boolean video, long since, boolean camera, boolean muted, String why) {
   }

   public static enum Cam {
      GAME,
      SELFIE,
      WEBCAM,
      OFF;
   }

   public record Chat(String id, String name, boolean online, int unread, long time, String last, boolean mine, boolean group) {
   }

   public record Friends(List<Host.Person> friends, List<Host.Person> requests, List<Host.Person> sent, List<Host.Person> blocked, boolean onlyFriends, boolean hideSeen) {
      public static final Host.Friends NONE = new Host.Friends(List.of(), List.of(), List.of(), List.of(), false, false);

      public static boolean has(List<Host.Person> all, String id) {
         return all.stream().anyMatch(p -> p.id().equals(id));
      }
   }

   public record Group(String name, String owner, boolean mine, List<Host.Person> members) {
   }

   public record Recent(String id, String name, boolean online, long time, String text, boolean mine) {
   }

   /** A message. What it answers and the reactions are empty on servers before 2.1. "reacted" is the own reaction. */
   public record Line(long time, String from, boolean mine, String kind, String text,
                      long replyTo, String replyFrom, String replyText, java.util.Map<String, Integer> reactions, String reacted, boolean forwarded) {
      public Line(long time, String from, boolean mine, String kind, String text) {
         this(time, from, mine, kind, text, 0L, null, null, null, null, false);
      }

      public Line {
         reactions = reactions == null ? java.util.Map.of() : java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(reactions));
      }

      /** The same after the message it answers was deleted. */
      public Line unquoted() {
         return new Line(this.time, this.from, this.mine, this.kind, this.text, this.replyTo, this.replyFrom, null, this.reactions, this.reacted, this.forwarded);
      }
   }

   public record Person(String id, String name, boolean online) {
   }
}
