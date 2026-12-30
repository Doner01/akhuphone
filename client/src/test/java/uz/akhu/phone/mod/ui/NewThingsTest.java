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
      {"appmap"}, {"appmap", "mapdeath"}, {"appmap", "mapdeath", "mapsend"}, {"appmap", "mapfriend"}, {"appmap", "mapshare"}, {"appnews"}, {"appnews", "newspost"}, {"appflag"}, {"appflag", "reports"}, {"appflag", "reports", "report*"}, {"appbell", "ringtone"}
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

   private void tap(int x, int y) { this.phone.press(x, y); this.phone.release(x, y); this.look(); }

   @Test void aPlaceOnTheMapGoesIntoAChat() {
      this.click("appmap");
      assertNull(this.phone.where("mapsend"), "nothing is chosen yet");
      this.tap(420, 617);
      // Two points for a block, so this is 75 blocks to the right of the player and 75 below.
      this.click("mapsend");
      this.click("top1");
      assertTrue(this.did("spot p1 Overworld x 15  z 375"), this.host.did.toString());
      this.look();
      assertNotNull(this.phone.where("mapsend"), "back at the map with the same place");
      this.tap(420, 617);
      assertNull(this.phone.where("mapsend"), "a second click takes it away");
      this.click("mapdeath"); this.click("mapsend"); this.click("top2");
      assertTrue(this.did("death p2"));
      this.click("mapme");
      assertNull(this.phone.where("mapsend"));
   }

   @Test void draggingTheMapChoosesNothing() {
      this.click("appmap");
      this.phone.press(200, 400);
      for (int i = 0; i < 20; i++) this.phone.drag(200 + i * 2, 400 + i);
      for (int i = 20; i >= 0; i--) this.phone.drag(200 + i * 2, 400 + i);
      this.phone.release(200, 400); this.look();
      assertNull(this.phone.where("mapsend"), "it ends where it began, and still was a drag");
      this.phone.press(200, 400); this.phone.drag(203, 402); this.phone.release(203, 402); this.look();
      assertNotNull(this.phone.where("mapsend"), "a hand is never quite still");
   }

   @Test void aFriendOnTheMapOpensTheChat() {
      this.click("appmap");
      // Bob stands at -112 352, the player in the middle at -60 300.
      this.tap(270 - 104, 467 + 104);
      assertEquals("p1", this.phone.reading());
      this.click("back");
      assertNotNull(this.phone.where("mapme"));
      assertTrue(this.host.did.stream().noneMatch(d -> d.startsWith("spot")));
   }

   @Test void theMapSaysWhenItCannotSend() {
      this.host.noServer = "This needs a newer server.";
      Ui.drawn = new TreeSet<>();
      try {
         this.click("appmap"); this.tap(420, 617);
         assertNull(this.phone.where("mapsend"));
         assertTrue(Ui.drawn.contains("This needs a newer server."), Ui.drawn.toString());
         Ui.drawn.clear();
         this.click("mapdeath"); this.click("mapsend");
         assertTrue(Ui.drawn.contains("This needs a newer server."));
         assertNotNull(this.phone.where("mapsend"), "still at the map");
      } finally { Ui.drawn = null; }
   }

   @Test void readsBothKindsOfPlaces() {
      assertEquals(new Host.MapPoint("The End", -5, 64, 7), MapPage.read("The End  -5 64 7"));
      assertEquals(new Host.MapPoint("Overworld", 100, Host.MapPoint.NO_HEIGHT, -20), MapPage.read("Overworld  x 100 z -20"));
      for (String no : List.of("", "Overworld", "Overworld x 5", "Overworld  1 2", "Overworld  x 123456789 z 1")) assertNull(MapPage.read(no), no);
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

   @Test void searchTakesLettersThatGetLongerWhenSmall() {
      this.host.bob.clear();
      long time = this.now - 1000L;
      this.host.bob.add(new Host.Line(time, "Bob", false, "t", "\u0130\u015E\u0130M \u0130\u0130\u0130\u0130 m"));
      this.click("appdots"); this.click("chatp1"); this.click("search");
      this.phone.type("m"); this.look();
      assertNotNull(this.phone.where("found" + time), this.phone.ids().toString());
      assertEquals(3, Talk.at("\u0130\u015E\u0130M", "m"));
      assertEquals(4, Talk.at("abc \u041F\u0420\u0418\u0412\u0415\u0422", "\u043F\u0440\u0438"));
      assertEquals(-1, Talk.at("ab", "abc"));
   }

   @Test void newsThatAreTooLongStayOnTheScreen() {
      this.click("appnews"); this.click("newspost");
      this.phone.type("A"); this.phone.key(Phone.Key.ENTER); this.phone.type("x".repeat(501)); this.look();
      this.click("donews");
      assertTrue(this.host.did.stream().noneMatch(d -> d.startsWith("news ")), this.host.did.toString());
      this.phone.key(Phone.Key.BACKSPACE); this.look(); this.click("donews");
      assertTrue(this.host.did.stream().anyMatch(d -> d.startsWith("news ") && d.endsWith("x".repeat(500))), this.host.did.toString());
   }

   @Test void pastedTextKeepsItsRows() {
      this.click("appnews"); this.click("newspost");
      this.phone.type("Short title\r\nThis body is a separate paragraph with enough words\nto be longer\tthan sixty letters."); this.look();
      this.click("donews");
      assertTrue(this.did("news Short title|This body is a separate paragraph with enough words\nto be longer than sixty letters."), this.host.did.toString());
      this.click("back"); this.click("appdots"); this.click("chatp1");
      this.phone.type("one\r\ntwo"); this.look(); this.click("send");
      assertTrue(this.did("send one two"), "a chat message has one row");
   }
}
