package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.*;
import org.junit.jupiter.api.*;

/** The screens that came with 2.1, used by looking and clicking. */
class NewThingsTest {
   private static final String[][] PAGES = new String[][]{
      {"appdots", "chatp1", "line903"}, {"appdots", "chatp1", "line901", "reply"}, {"appdots", "chatp1", "line901", "forward"}, {"appdots", "chatp1", "line901", "delete"},
      {"appdots", "chatp1", "search"}, {"appdots", "chatp1", "place902"}, {"appdots", "chatp1", "profile"}, {"appdots", "chatp1", "profile", "ringtone"},
      {"appmap"}, {"appmap", "mapdeath"}, {"appmap", "mapfriend"}, {"appmap", "mapshare"}, {"appnews"}, {"appnews", "newspost"}, {"appflag"}, {"appflag", "reports"}, {"appflag", "reports", "report*"}, {"appbell", "ringtone"}
   };
   private long now = 1_800_000_000_000L;
   private final BufferedImage screen = new BufferedImage(540, 960, 3);
   private NewHost host;
   private Phone phone;

   @BeforeEach void start() {
      Phone.clock = () -> this.now;
      this.host = new NewHost(this.now);
      this.open();
   }

   @AfterEach void stop() { Phone.clock = System::currentTimeMillis; Words.use("en"); Ui.block = false; }

   private void open() {
      this.host.older = 0;
      this.phone = new Phone(this.host);
      this.phone.open(); this.look();
      this.phone.scroll(1.0); this.look();
   }

   private void look() {
      this.now += 700L; this.host.now = this.now;
      this.phone.paint(this.screen); this.phone.paint(this.screen);
   }

   private void click(String id) {
      String want = id.endsWith("*") ? this.phone.ids().stream().filter(i -> i.matches(id.replace("*", "\\d+"))).findFirst().orElse(id) : id;
      int[] at = this.phone.where(want);
      assertNotNull(at, "Nothing to click: " + want + " in " + this.phone.ids());
      this.phone.press(at[0], at[1]); this.phone.release(at[0], at[1]);
      this.look();
   }

   private boolean did(String start) { return this.host.did.stream().anyMatch(d -> d.startsWith(start)); }

   @Test void answersAMessage() {
      this.click("appdots"); this.click("chatp1");
      this.click("line903"); this.click("reply");
      assertTrue(this.phone.typing(), "the keyboard writes at once");
      this.phone.type("Coming"); this.look();
      this.click("send");
      assertTrue(this.did("reply " + this.host.bob.get(3).time() + " Coming"), this.host.did.toString());
      this.phone.type("Again"); this.look(); this.click("send");
      assertTrue(this.did("send Again"), "only one answer");
      this.click("line903"); this.click("reply"); this.click("noreply");
      this.phone.type("Plain"); this.look(); this.click("send");
      assertTrue(this.did("send Plain"));
   }

   @Test void reactsFromTheMenuAndOnTheReaction() {
      this.click("appdots"); this.click("chatp1");
      this.click("line903"); this.click("addreact1");
      assertTrue(this.did("react " + this.host.bob.get(3).time() + " " + NewHost.LAUGH));
      assertNull(this.phone.where("menu"), "the menu closes");
      this.click("react901-0");
      assertTrue(this.did("react " + this.host.bob.get(1).time() + " " + NewHost.LAUGH));
      this.click("line903");
      this.phone.press(270, 200); this.phone.release(270, 200); this.look();
      assertNull(this.phone.where("menu"), "a click beside it closes the menu");
   }

   @Test void photosHaveTheMenuToo() {
      this.click("appdots"); this.click("chatp3");
      int[] at = this.phone.where("photo2");
      this.phone.hover(at[0], at[1]); this.look();
      this.click("more2"); this.click("forward");
      this.phone.type("dina"); this.look();
      this.click("top2");
      assertTrue(this.host.did.stream().anyMatch(d -> d.matches("forward \\d+ p2")), this.host.did.toString());
      assertEquals("p3", this.phone.reading(), "back in the chat");
   }

   @Test void deletingNeedsTwoClicks() {
      this.click("appdots"); this.click("chatp1"); this.click("line901");
      this.click("delete");
      assertFalse(this.did("delete"));
      this.click("delete");
      assertTrue(this.did("delete " + this.host.bob.get(1).time()));
      this.click("line903");
      assertNull(this.phone.where("delete"), "messages of others stay");
   }

   @Test void searchFindsAnOldMessageAndGoesThere() {
      this.click("appdots"); this.click("chatp1");
      this.host.older = 900;
      this.click("search");
      this.phone.type("old MILL"); this.look();
      for (int i = 0; i < 8; i++) this.look();
      List<String> found = this.phone.ids().stream().filter(i -> i.startsWith("found")).toList();
      assertEquals(1, found.size());
      this.click(found.getFirst());
      assertEquals("p1", this.phone.reading());
      this.look();
      assertNotNull(this.phone.where("line40"), "the message is on the screen: " + this.phone.ids());
      this.host.did.clear();
      this.click("back"); this.click("chatp1"); this.click("quote901");
      assertNotNull(this.phone.where("line900"));
   }

   @Test void anOldServerHasNoneOfThis() {
      this.host.features = false; this.host.noServer = "This needs a newer server.";
      this.click("appdots"); this.click("chatp1");
      int[] at = this.phone.where("line905");
      this.phone.hover(at[0], at[1]); this.look();
      assertNotNull(this.phone.where("del905"), "deleting works as before");
      assertNull(this.phone.where("more905"));
      this.click("back"); this.click("back"); this.click("appmap"); this.click("mapshare");
      assertFalse(this.did("share"));
   }

   @Test void theMapMovesAndShares() {
      this.click("appmap");
      int before = this.screen.getRGB(270, 467);
      this.phone.press(200, 400);
      for (int i = 0; i < 40; i++) this.phone.drag(200 - i * 3, 400 - i * 3);
      this.phone.release(80, 280); this.look();
      assertNotEquals(before, this.screen.getRGB(270, 467), "the blue point has moved away");
      this.click("mapme");
      assertEquals(before, this.screen.getRGB(270, 467));
      this.click("mapshare");
      assertTrue(this.did("share true"));
      for (int i = 0; i < 12; i++) this.phone.scroll(i < 6 ? 1.0 : -1.0);
      this.look();
   }

   @Test void reportsAreShownBeforeTheyAreSent() {
      this.click("appflag");
      this.click("reportnext");
      assertNull(this.phone.where("sendreport"), "there is nothing to send yet");
      this.phone.type("Black camera"); this.phone.key(Phone.Key.ENTER); this.phone.type("in calls"); this.look();
      this.click("reportnext"); this.click("copyreport"); this.click("sendreport");
      assertTrue(this.did("copy Black camera\nin calls") && this.did("report Black camera\nin calls"));
      assertNotNull(this.phone.where("appflag"), "home again");
      this.click("appflag"); this.click("reports"); this.click("report*");
      this.click("delreport"); this.click("delreport");
      assertEquals(1, this.host.reports.size());
      this.click("back");
      this.host.reportCount = -1; this.look();
      assertNull(this.phone.where("reports"), "only operators see the list");
   }

   @Test void writesNewsAndMarksThemAsSeen() {
      this.click("appnews");
      assertEquals(String.valueOf(this.host.news.news().getFirst().time()), this.host.saved.get("newsseen"));
      this.click("newspost");
      this.phone.type("Party"); this.phone.key(Phone.Key.ENTER); this.phone.type("Tonight"); this.look();
      this.click("donews");
      assertTrue(this.did("news Party|Tonight"));
      assertNotNull(this.phone.where("newspost"), "back at the news");
      this.phone.told("@news", "Server news", "Party");
      this.phone.home(); this.look();
      assertTrue(this.phone.bannerPress(200, 60)); this.look();
      assertNotNull(this.phone.where("newspost"));
   }

   @Test void choosesATone() {
      this.click("appbell"); this.click("ringtone"); this.click("tonebanjo");
      assertEquals("banjo", this.host.saved.get("ring"));
      assertTrue(this.did("tone banjo"));
      this.click("back"); this.click("back");
      this.click("appdots"); this.click("chatp1"); this.click("profile"); this.click("ringtone"); this.click("toneharp");
      assertEquals("harp", Tones.of(this.host, "p1").id());
      assertEquals("banjo", Tones.of(this.host, "p2").id());
      this.click("tonenone");
      assertEquals("banjo", Tones.of(this.host, "p1").id());
   }

   @Test void everyNewTextIsTranslated() {
      for (String language : List.of("ru", "uz")) {
         this.host.saved.put("language", language);
         Ui.drawn = new TreeSet<>();
         try {
            for (String[] path : PAGES) { this.open(); for (String step : path) this.click(step); }
            this.host.news = Host.News.NONE; this.host.reports = List.of();
            for (String[] path : List.of(new String[]{"appnews"}, new String[]{"appflag", "reports"})) { this.open(); for (String step : path) this.click(step); }
            Set<String> english = new HashSet<>();
            for (String[] text : Words.TEXTS) if (!text[0].equals(text[language.equals("ru") ? 2 : 1]) && text[0].length() > 4) english.add(text[0]);
            for (String drawn : Ui.drawn) assertFalse(english.contains(drawn), language + " shows English: " + drawn);
         } finally { Ui.drawn = null; }
         this.host = new NewHost(this.now);
      }
   }

   /** Every single line of text stays inside the phone, in all languages and both fonts. */
   @Test void noTextLeavesTheScreen() {
      for (String font : List.of("inter", "block")) for (String[] language : Words.LANGUAGES) {
         this.host.saved.put("font", font); this.host.saved.put("language", language[0]);
         Ui.spans = new ArrayList<>();
         try {
            for (String[] path : PAGES) {
               this.open();
               Ui.spans.clear();
               for (String step : path) this.click(step);
               for (Ui.Span s : Ui.spans) assertTrue(s.from() >= -0.5 && s.to() <= 540.5, font + " " + language[0] + " " + String.join(">", path) + ": \"" + s.text() + "\" " + s.from() + ".." + s.to());
            }
         } finally { Ui.spans = null; }
      }
   }

   @Test void survivesAnything() {
      Random random = new Random(21L);
      String[] texts = new String[]{"a", "bridge", "Привет", " ", "x".repeat(260), "%s %d", "👨‍👩‍👧", "\n", "("};
      Set<String> seen = new HashSet<>();
      for (int i = 0; i < 6000; i++) {
         String last = "";
         try {
            if (i % 60 == 0) { this.open(); for (String step : PAGES[i / 60 % PAGES.length]) if (this.phone.where(step) != null) this.click(step); }
            if (i % 600 == 599) { this.host = new NewHost(this.now); this.open(); this.click("appflag"); this.phone.type("Lag"); this.look(); this.click("reportnext"); }
            List<String> ids = this.phone.ids(); seen.addAll(ids);
            switch (random.nextInt(10)) {
               case 0 -> this.phone.type(texts[random.nextInt(texts.length)]);
               case 1 -> this.phone.key(Phone.Key.values()[random.nextInt(Phone.Key.values().length)]);
               case 2 -> this.phone.scroll(random.nextInt(9) - 4);
               case 3 -> { this.phone.press(random.nextInt(540), random.nextInt(960)); this.phone.drag(random.nextInt(540), random.nextInt(960)); this.phone.release(random.nextInt(540), random.nextInt(960)); }
               case 4 -> {
                  this.host.saved.put("language", Words.LANGUAGES[random.nextInt(3)][0]); this.host.saved.put("dark", random.nextBoolean() ? "on" : "off");
                  this.host.saved.put("font", random.nextBoolean() ? "block" : "inter"); this.host.features = random.nextInt(8) > 0; this.host.older = random.nextBoolean() ? 0 : 900;
               }
               default -> { if (!ids.isEmpty()) { last = ids.get(random.nextInt(ids.size())); int[] at = this.phone.where(last); this.phone.press(at[0], at[1]); this.phone.release(at[0], at[1]); } }
            }
            this.now += random.nextInt(400); this.host.now = this.now;
            this.phone.paint(this.screen);
         } catch (RuntimeException | Error e) { throw new AssertionError("Step " + i + ", clicked " + last + ", on the screen " + this.phone.ids(), e); }
      }
      for (String page : List.of("sendreport", "delreport", "donews", "mapdeath", "mapfriend", "toneharp", "noreply", "addreact2", "menuclose")) assertTrue(seen.contains(page), "never seen: " + page);
   }
}
