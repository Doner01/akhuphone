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

   /** What is playing now, or an empty text. */
   String playing();

   double progress();

   /** The picture a video shows now, or its first one. */
   BufferedImage frame(String id);

   default String version() {
      return "";
   }

   default double zoom() {
      return 1.0;
   }

   default void zoom(double to) {
   }

   /** Negotiated server support; old hosts keep every 2.0 action working. */
   default boolean features21() { return false; }

   default void reply(String chat, long time, String text) { }

   default void react(String chat, long time, String emoji) { }

   default void forward(String chat, long time, String to) { }

   default MapView map() { return MapView.EMPTY; }

   default void loadMap() { }

   default void shareLocation(boolean on) { }

   /** A location message, using the server's existing world and x/y/z encoding. */
   default void mapPlace(String place) { }

   /** The exact sanitized payload that sendReport/copyReport will use. */
   default String reportPreview(String description) { return ""; }

   default void sendReport(String description, Consumer<String> done) { }

   default void copyReport(String description) { }

   default String chess(String chat) { return ""; }

   default void chess(String chat, String action, String from, String to, String promotion) { }

   default String news() { return ""; }

   default void loadNews() { }

   default void postNews(String title, String text) { }

   default void seenNews(long time) { }

   record MapFriend(String name, int x, int z) { }

   record MapPoint(String world, int x, int z) { }

   record MapView(BufferedImage terrain, String world, int x, int z, List<MapFriend> friends,
                  boolean sharing, String focus, MapPoint death) {
      public static final MapView EMPTY = new MapView(null, "", 0, 0, List.of(), false, "", null);
      public MapView(BufferedImage terrain, String world, int x, int z, List<MapFriend> friends,
                     boolean sharing, String focus) {
         this(terrain, world, x, z, friends, sharing, focus, null);
      }
      public MapView { friends = friends == null ? List.of() : List.copyOf(friends); }
   }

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

   public record Line(long time, String from, boolean mine, String kind, String text,
                      long replyTo, java.util.Map<String, Integer> reactions, boolean forwarded) {
      public Line(long time, String from, boolean mine, String kind, String text) {
         this(time, from, mine, kind, text, 0L, java.util.Map.of(), false);
      }

      public Line {
         reactions = reactions == null ? java.util.Map.of() : java.util.Map.copyOf(reactions);
      }
   }

   public record Person(String id, String name, boolean online) {
   }
}
