package uz.akhu.phone.mod.ui;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** A phone owner with a few friends, a group and photos, for tests. */
class FakeHost implements Host {
   static final String GROUP = "00000000-0000-0004-0000-000000000004";
   private static final String PHOTO = "0123456789abcdef0123456789abcdef";
   final Map<String, String> saved = new HashMap<>();
   final List<String> did = new ArrayList<>();
   long now;
   private final long born;
   Call call;
   Cam cam = Cam.OFF;
   String writes = "";
   String key = "K";
   private boolean muted;
   private final BufferedImage photo = new BufferedImage(72, 128, 1);

   FakeHost(long now) {
      this.now = now;
      this.born = now;
      for (int y = 0; y < 128; y++) {
         for (int x = 0; x < 72; x++) {
            this.photo.setRGB(x, y, y < 70 ? 0x79A6FF : ((x / 9 + y / 9) % 2 == 0 ? 0x5C9A3B : 0x6BAA45));
         }
      }
   }

   private static Person person(int i, String name, boolean online) {
      return new Person("p" + i, name, online);
   }

   public String key() {
      return this.key;
   }

   public String me() {
      return "Foxy";
   }

   public String noCalls() {
      return null;
   }

   public String noExtras() {
      return null;
   }

   public List<Chat> chats() {
      return List.of(
         new Chat("p1", "Bob", true, 2, this.now - 60000L, "Are you coming to the castle?", false, false),
         new Chat(GROUP, "Builders", false, 5, this.now - 120000L, "Dina: I have the glass", false, true),
         new Chat("00000000-0000-0000-0000-000000000000", "AKHU SMP", false, 0, this.now - 700000L, "See you tomorrow", true, false),
         new Chat("p3", "Cat", false, 1, this.now - 90000000L, "Missed call", false, false)
      );
   }

   public List<Person> people() {
      return List.of(person(1, "Bob", true), person(2, "Dina", true), person(3, "Cat", false), person(4, "Steve_2009", false));
   }

   public List<Line> lines(String chat) {
      boolean group = chat.equals(GROUP);
      List<Line> all = new ArrayList<>();
      if (chat.equals("p3")) {
         all.add(new Line(this.born - 400000L, "Cat", false, "p", PHOTO));
         all.add(new Line(this.born - 300000L, "Foxy", true, "t", "d\uD83D\uDE04\uD83D\uDE0A"));
         all.add(new Line(this.born - 200000L, "Foxy", true, "p", PHOTO.replace('0', '1')));
         all.add(new Line(this.born - 100000L, "Cat", false, "t", "Wow \uD83D\uDE0D so nice"));
         return all;
      }

      if (group) {
         all.add(new Line(this.born - 500000L, "Foxy", true, "s", "Foxy made the group"));
      }

      all.add(new Line(this.born - 400000L, "Bob", false, "t", "Hi! I found diamonds"));
      all.add(new Line(this.born - 350000L, "Foxy", true, "t", "Nice! Where are you?"));
      all.add(new Line(this.born - 300000L, "Bob", false, "l", "Overworld  -120 12 348"));
      all.add(new Line(this.born - 200000L, "Bob", false, "c", "Call 03:12"));
      all.add(new Line(this.born - 100000L, group ? "Dina" : "Bob", false, "t", group ? "I have the glass" : "Are you coming to the castle?"));
      all.add(new Line(this.born - 90000L, "Bob", false, "a", VOICE));
      all.add(new Line(this.born - 80000L, "Bob", false, "v", VIDEO));
      all.add(new Line(this.born - 60000L, "Foxy", true, "t", "On my way"));
      return all;
   }

   public void open(String chat) {
      this.did.add("open " + chat);
   }

   public void older(String chat) {
   }

   public void send(String chat, String text) {
      this.did.add("send " + text);
   }

   public void sendPhoto(String chat, String photo) {
      this.did.add("photo " + chat);
   }

   public BufferedImage head(String id) {
      return null;
   }

   public BufferedImage photo(String photo) {
      return this.photo;
   }

   public List<String> gallery() {
      return List.of(PHOTO, VIDEO, PHOTO.replace('0', '1'));
   }

   public void takePhoto() {
      this.did.add("shot");
   }

   public void deletePhoto(String photo) {
   }

   public Call call() {
      return this.call;
   }

   public void call(String id, boolean video) {
      this.call = new Call("calling", id, "Bob", video, 0L, false, false, "");
   }

   public void answer() {
      this.call = new Call("on", "p1", "Bob", this.call != null && this.call.video(), this.now, true, true, "");
   }

   public void hangup() {
      this.call = null;
   }

   public boolean muted() {
      return this.muted;
   }

   public void mute(boolean on) {
      this.muted = on;
   }

   public Cam cam() {
      return this.cam;
   }

   public void cam(Cam to) {
      this.cam = to;
   }

   public boolean hasWebcam() {
      return true;
   }

   public List<String> microphones() {
      return List.of("Standard", "Headset");
   }

   public List<String> speakers() {
      return List.of("Standard", "Headset");
   }

   public String get(String key, String standard) {
      return this.saved.getOrDefault(key, key.equals("language") ? "en" : standard);
   }

   public void set(String key, String value) {
      this.saved.put(key, value);
   }

   public void sound(String name) {
   }

   public long read(String chat) {
      return chat.equals("p1") ? this.now : 0L;
   }

   public boolean writes(String chat) {
      return chat.equals(this.writes);
   }

   public void typing(String chat) {
   }

   public void deleteLine(String chat, long time) {
      this.did.add("delete " + time);
   }

   public void sendPlace(String chat) {
      this.did.add("place " + chat);
   }

   public List<Recent> calls() {
      return List.of(
         new Recent("p1", "Bob", true, this.now - 200000L, "Call 03:12", false),
         new Recent("p2", "Dina", true, this.now - 4000000L, "Missed call", true),
         new Recent("p3", "Cat", false, this.now - 90000000L, "Missed call", false)
      );
   }

   public void loadCalls() {
   }

   public Group group(String chat) {
      return new Group("Builders", "p0", true, List.of(person(0, "Foxy", true), person(1, "Bob", true), person(2, "Dina", true)));
   }

   public void loadGroup(String chat) {
   }

   public void newGroup(String name, List<String> members, Consumer<String> made) {
      this.did.add("group " + name + " " + members);
      made.accept(GROUP);
   }

   public void groupAdd(String chat, String who) {
      this.did.add("add " + who);
   }

   public void groupRemove(String chat, String who) {
      this.did.add("remove " + who);
   }

   public void groupLeave(String chat) {
      this.did.add("leave " + chat);
   }

   Friends friends = new Friends(List.of(person(2, "Dina", true)), List.of(person(5, "Aziz_uz", true)), List.of(), List.of(person(4, "Steve_2009", false)), false, false);

   public Friends friends() {
      return this.friends;
   }

   public void friend(String who, String what) {
      this.did.add("friend " + who + " " + what);
   }

   public void block(String who, boolean on) {
      this.did.add("block " + who + " " + on);
   }

   public void savePhoto(String photo) {
      this.did.add("save " + photo);
   }

   private static final String VIDEO = "ffffffffffffffffffffffffffffff01";
   private static final String VOICE = "ffffffffffffffffffffffffffffff02";
   String recording = "";
   private long recordedFrom;
   private String playing = "";
   private long playedFrom;

   public void record(boolean video) {
      this.recording = video ? "video" : "voice";
      this.recordedFrom = this.now;
   }

   public String recording() {
      return this.recording;
   }

   public int recorded() {
      return this.recording.isEmpty() ? 0 : (int)(this.now - this.recordedFrom);
   }

   public boolean recordFull() {
      return this.recorded() > 15000;
   }

   public void recordDrop() {
      this.recording = "";
   }

   public void recordEnd(Consumer<String> done) {
      String id = this.recording.equals("video") ? VIDEO : VOICE;
      this.recording = "";
      done.accept(id);
   }

   public boolean isClip(String id) {
      return id.startsWith("ffff");
   }

   public int clipLength(String id) {
      return 7000;
   }

   public void play(String id) {
      this.playing = id;
      this.playedFrom = this.now;
   }

   public void stopPlaying() {
      this.playing = "";
   }

   public String playing() {
      return this.playing;
   }

   public double progress() {
      return Math.clamp((this.now - this.playedFrom) / 7000.0, 0.0, 1.0);
   }

   public BufferedImage frame(String id) {
      return this.photo;
   }
}
