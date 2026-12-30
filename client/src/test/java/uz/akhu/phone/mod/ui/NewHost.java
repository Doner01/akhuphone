package uz.akhu.phone.mod.ui;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A phone on a server with everything that is new in 2.1. All names and places are made up. */
class NewHost extends FakeHost {
   static final String HEART = "\u2764\uFE0F", LAUGH = "\uD83D\uDE02", THUMB = "\uD83D\uDC4D";
   boolean features = true;
   String noServer;
   int older = 900;
   boolean sharing;
   int reportCount = 2;
   News news;
   List<Report> reports;
   private final long start;
   final List<Line> bob = new ArrayList<>();

   NewHost(long now) {
      super(now);
      this.start = now;
      Line[] all = new Line[]{
         new Line(now - 900000L, "Bob", false, "t", "The castle wall is ready!", 0L, null, null, Map.of(HEART, 1), HEART, false),
         new Line(now - 840000L, "Foxy", true, "t", "Wow, it looks great", now - 900000L, "Bob", "The castle wall is ready!", Map.of(LAUGH, 1), null, false),
         new Line(now - 780000L, "Bob", false, "l", "Overworld  -120 64 348"),
         new Line(now - 700000L, "Bob", false, "t", "Meet me at the bridge, bring glass and torches please", 0L, null, null, null, null, true),
         new Line(now - 650000L, "Foxy", true, "a", "ffffffffffffffffffffffffffffff02", 0L, null, null, Map.of(THUMB, 1), null, false),
         new Line(now - 500000L, "Foxy", true, "t", "On my way", now - 700000L, "Bob", "Meet me at the bridge, bring glass and torches please", null, null, false)
      };
      this.bob.addAll(List.of(all));
      this.news = new News(List.of(
         new NewsItem(now - 3600000L, "Foxy", "Building contest on Friday", "Build a castle in the flat world.\nThe best three win diamonds. Start: 18:00."),
         new NewsItem(now - 90000000L, "Dina", "The server is on 26.3 now", "Old houses are safe. Tell us when something looks wrong.")), true);
      this.reports = new ArrayList<>(List.of(
         new Report(now - 700000L, "Bob", "The camera stays black after a call.", "2.1.0", "26.3", null, null),
         new Report(now - 90000000L, "Cat", "I cannot hear my friend when I use headphones", "2.1.0", "26.3", null, null)));
   }

   boolean atHome = true;

   @Override public List<Line> lines(String chat) {
      if (!chat.equals("p1")) return super.lines(chat);
      List<Line> all = new ArrayList<>();
      for (int i = this.older; i < 900; i++) all.add(new Line(this.start - 90000000L + i * 60000L, i % 3 == 0 ? "Foxy" : "Bob", i % 3 == 0, "t", i == 40 ? "The bridge is behind the old mill" : "Old message " + i));
      all.addAll(this.bob);
      return all;
   }

   @Override public void older(String chat) { this.did.add("older"); this.older = Math.max(0, this.older - 200); }
   @Override public boolean complete(String chat) { return !chat.equals("p1") || this.older == 0; }
   @Override public boolean features21() { return this.features; }
   @Override public String noServer() { return this.noServer; }
   @Override public void reply(String chat, long time, String text) { this.did.add("reply " + time + " " + text); }
   @Override public void react(String chat, long time, String emoji) { this.did.add("react " + time + " " + emoji); }
   @Override public void forward(String chat, long time, String to) { this.did.add("forward " + time + " " + to); }

   @Override public void sendSpot(String chat, MapPoint spot) { this.did.add("spot " + chat + " " + spot.world() + " " + spot.numbers()); }
   @Override public void sendDeath(String chat) { this.did.add("death " + chat); }
   @Override public boolean atHome() { return this.atHome; }

   @Override public MapView map() {
      return new MapView("Overworld", -60, 71, 300, List.of(new MapFriend("p2", "Dina", -5, 255), new MapFriend("p1", "Bob", -112, 352)), this.sharing, new MapPoint("Overworld", -20, 48, 340));
   }

   private static double hill(double x, double z) {
      return Math.sin(x / 37.0) * 6.0 + Math.cos(z / 29.0) * 7.0 + Math.sin((x + z) / 17.0) * 3.0 + Math.cos((x - 2.0 * z) / 53.0) * 5.0;
   }

   /** Made up ground: a river, a beach, meadows, woods and a castle, in the colours of a map of the game. */
   @Override public BufferedImage terrain(int x0, int z0, int step, int w, int h) {
      BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      for (int j = 0; j < h; j++) {
         for (int i = 0; i < w; i++) {
            int x = Math.floorDiv(x0 + i * step, 2) * 2, z = Math.floorDiv(z0 + j * step, 2) * 2;
            double far = Math.hypot(x + 60, z - 300) + hill(z, x) * 2.0;
            if (far > 150.0) continue;
            double y = Math.floor(hill(x, z)), north = Math.floor(hill(x, z - 2));
            int c = y < -8 ? 0x4040FF : y < -6 ? 0xF7E9A3 : 0x7FB238;
            boolean tree = y > 0 && Math.floorMod(x / 2 * 7919 + z / 2 * 104729, 11) < 5 && hill(z, -x) > 2;
            if (tree) c = 0x007C00;
            if (Math.abs(x + 120) < 14 && Math.abs(z - 348) < 14 && (Math.abs(x + 120) > 9 || Math.abs(z - 348) > 9)) c = 0x707070;
            if (Math.abs(z - 330 - (int)(x / 9.0)) < 2 && y >= -8 && x > -110) c = 0x976D4D;
            double light = y < -8 ? 0.86 : tree && Math.floorMod(x / 2 + z / 2, 3) == 0 ? 0.7 : y > north ? 1.0 : y < north ? 0.7 : 0.86;
            out.setRGB(i, j, 0xFF000000 | (int)((c >> 16 & 255) * light) << 16 | (int)((c >> 8 & 255) * light) << 8 | (int)((c & 255) * light));
         }
      }
      return out;
   }

   @Override public void shareLocation(boolean on) { this.sharing = on; this.did.add("share " + on); }
   @Override public String reportPreview(String text) { return Report.words(new Report(0L, "", text, "2.1.0", "26.3", List.of("fabricloader@0.20.1", "sodium@0.9.2", "iris@1.11", "lithium@0.17"), List.of("NullPointerException Film.picture:88"))); }
   @Override public void sendReport(String text, Runnable done) { this.did.add("report " + text); done.run(); }
   @Override public void copyReport(String text) { this.did.add("copy " + text); }
   @Override public int reportCount() { return this.reportCount; }
   @Override public List<Report> reports() { return this.reports; }
   @Override public void openReport(long time) {
      this.reports.replaceAll(r -> r.time() == time ? new Report(r.time(), r.from(), r.text(), r.mod(), r.minecraft(), List.of("fabricloader@0.20.1", "sodium@0.9.2"), List.of()) : r);
   }
   @Override public void deleteReport(long time) { this.reports.removeIf(r -> r.time() == time); }
   @Override public News news() { return this.news; }
   @Override public void postNews(String title, String text, Runnable done) { this.did.add("news " + title + "|" + text); done.run(); }
   @Override public void deleteNews(long time) { this.did.add("delete news " + time); }
   @Override public void tone(String id) { this.did.add("tone " + id); }
}
