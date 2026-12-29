package uz.akhu.phone.mod.ui;

import java.awt.image.BufferedImage;
import java.util.List;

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

   public record Chat(String id, String name, boolean online, int unread, long time, String last, boolean mine) {
   }

   public record Line(long time, String from, boolean mine, String kind, String text) {
   }

   public record Person(String id, String name, boolean online) {
   }
}
