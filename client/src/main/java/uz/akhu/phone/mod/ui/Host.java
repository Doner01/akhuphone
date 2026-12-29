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

   List<String> microphones();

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

   default double zoom() {
      return 1.0;
   }

   default void zoom(double to) {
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

   public record Group(String name, String owner, boolean mine, List<Host.Person> members) {
   }

   public record Recent(String id, String name, boolean online, long time, String text, boolean mine) {
   }

   public record Line(long time, String from, boolean mine, String kind, String text) {
   }

   public record Person(String id, String name, boolean online) {
   }
}
