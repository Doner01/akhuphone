package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Uses the phone like a player does: by looking at the screen and clicking what is there. */
class PhoneTest {
   private final BufferedImage screen = new BufferedImage(540, 960, 3);
   private static final String[][] PAGES = new String[][]{
      {}, {"appdots"}, {"appdots", "newgroup"}, {"appdots", "chatp1", "profile"}, {"appdots", "chat" + FakeHost.GROUP, "groupinfo", "leave"}, {"appdots", "chat" + FakeHost.GROUP, "groupinfo", "addpeople"},
      {"apppeople"}, {"appcamera", "filters"}, {"apppicture"}, {"apppicture", "shotffffffffffffffffffffffffffffff01"}, {"appdots", "chatp1", "voice"}, {"appgear"}, {"appcase"}, {"appbell"}, {"appphone"}, {"appwrite"}, {"appwrite", "newnote"}, {"appcalc"}, {"appclock"}, {"appsnake"}, {"apptiles"}, {"appbricks"}
   };
   private long now = 1_800_000_000_000L;
   private FakeHost host;
   private Phone phone;

   @BeforeEach
   void start() {
      Phone.clock = () -> this.now;
      this.host = new FakeHost(this.now);
      this.phone = new Phone(this.host);
      this.phone.open();
      this.look();
      this.phone.scroll(1.0);
      this.look();
   }

   @AfterEach
   void stop() {
      Phone.clock = System::currentTimeMillis;
   }

   private void look() {
      this.now += 700L;
      this.host.now = this.now;
      this.phone.paint(this.screen);
      this.phone.paint(this.screen);
   }

   private void click(String id) {
      int[] at = this.phone.where(id);
      assertNotNull(at, "Nothing to click: " + id + " in " + this.phone.ids());
      this.phone.press(at[0], at[1]);
      this.phone.release(at[0], at[1]);
      this.look();
   }

   @Test
   void makesAGroup() {
      this.click("appdots");
      this.click("newgroup");
      this.phone.type("Castle");
      this.look();
      this.click("memberp1");
      this.click("memberp3");
      this.click("make");
      assertTrue(this.host.did.contains("group Castle [p1, p3]"), this.host.did.toString());
      assertEquals(FakeHost.GROUP, this.phone.reading());
   }

   @Test
   void leavingAGroupNeedsTwoClicks() {
      this.click("appdots");
      this.click("chat" + FakeHost.GROUP);
      this.click("groupinfo");
      this.click("leave");
      assertFalse(this.host.did.contains("leave " + FakeHost.GROUP));
      this.click("leave");
      assertTrue(this.host.did.contains("leave " + FakeHost.GROUP));
      this.phone.gone(FakeHost.GROUP);
      this.look();
      assertNull(this.phone.reading());
   }

   @Test
   void placeAndDeletingNeedTwoClicks() {
      this.click("appdots");
      this.click("chatp1");
      this.click("where");
      assertFalse(this.host.did.contains("place p1"));
      this.click("where");
      assertTrue(this.host.did.contains("place p1"));
      int[] line = this.phone.where("line7");
      this.phone.hover(line[0], line[1]);
      this.look();
      this.click("del7");
      this.click("del7");
      assertTrue(this.host.did.stream().anyMatch(d -> d.startsWith("delete ")), this.host.did.toString());
   }

   @Test
   void aFirstClickIsForgottenOnAnotherPage() {
      this.click("appdots");
      this.click("chatp1");
      this.click("where");
      this.click("back");
      this.click("chatp3");
      this.click("where");
      assertFalse(this.host.did.contains("place p3"));
   }

   @Test
   void aFirstClickDoesNotLastForever() {
      this.click("appdots");
      this.click("chatp1");
      this.click("where");
      this.now += 6000L;
      this.look();
      this.click("where");
      assertFalse(this.host.did.contains("place p1"));
   }

   @Test
   void playersTextsAreNotTranslated() {
      Words.use("ru");
      try {
         assertEquals("Stop", Words.last("Stop"));
         assertEquals("Call me", Words.last("Call me"));
         assertEquals("Bob left", Words.last("Bob left"));
         assertEquals("Звонок 01:05", Words.last("Call 01:05"));
      } finally {
         Words.use("en");
      }
   }

   @Test
   void timerTakesThePictureLater() {
      this.click("appcamera");
      this.click("timerset");
      this.click("shoot");
      assertFalse(this.host.did.contains("shot"));
      this.now += 2500L;
      this.look();
      assertTrue(this.host.did.contains("shot"));
      this.host.did.clear();
      this.click("shoot");
      this.click("shoot");
      this.now += 9000L;
      this.look();
      assertFalse(this.host.did.contains("shot"), "a second click stops the timer");
      this.click("shoot");
      this.phone.close();
      this.now += 9000L;
      this.phone.open();
      this.look();
      assertFalse(this.host.did.contains("shot"), "closing the phone stops the timer");
   }

   @Test
   void recordsAVideoAndSendsIt() {
      this.click("appcamera");
      this.click("film");
      this.now += 3000L;
      this.look();
      this.click("shoot");
      assertFalse(this.host.did.contains("shot"), "the shutter ends the video and takes no photo");
      this.click("play");
      this.click("sendclip");
      this.click("manp2");
      assertTrue(this.host.did.contains("photo p2"));
   }

   @Test
   void sendsAVoiceMessageOrDropsIt() {
      this.click("appdots");
      this.click("chatp1");
      this.click("voice");
      this.click("dropvoice");
      assertFalse(this.host.did.contains("photo p1"));
      this.click("voice");
      this.click("sendvoice");
      assertTrue(this.host.did.contains("photo p1"));
      this.click("voice");
      this.click("back");
      assertEquals("", this.host.recording, "leaving the chat ends the recording");
   }

   @Test
   void turnsOnItsSideOnlyWhereThatHelps() {
      this.phone.rotate();
      assertFalse(this.phone.wide());
      this.click("appcamera");
      this.click("rotate");
      assertTrue(this.phone.wide());
      this.click("back");
      assertFalse(this.phone.wide());
   }

   @Test
   void choosesAFilterAndTheGrid() {
      this.click("appcamera");
      this.click("grid");
      this.click("filters");
      this.click("filtermono");
      assertEquals("mono", this.host.saved.get("filter"));
      assertEquals("on", this.host.saved.get("grid"));
   }

   @Test
   void answersAFriendRequest() {
      this.phone.asked("p5", "Aziz_uz", false);
      assertNotNull(this.phone.banner());
      this.phone.bannerPress(10, 10);
      this.phone.open();
      this.look();
      this.click("accept");
      assertTrue(this.host.did.contains("friend p5 yes"));
      this.click("back");
      this.click("apppeople");
      this.click("nop5");
      assertTrue(this.host.did.contains("friend p5 no"));
   }

   @Test
   void blocksFromTheProfile() {
      this.click("appdots");
      this.click("chatp1");
      this.click("profile");
      this.click("befriend");
      assertTrue(this.host.did.contains("friend p1 ask"));
      this.click("block");
      assertFalse(this.host.did.contains("block p1 true"));
      this.click("block");
      assertTrue(this.host.did.contains("block p1 true"));
   }

   /** In Russian, a text of the phone in Latin letters is one that nobody translated. */
   @Test
   void everyTextIsTranslated() {
      this.host.saved.put("language", "ru");
      Ui.drawn = new java.util.TreeSet<>();
      try {
         for (String[] path : PAGES) {
            this.phone = new Phone(this.host);
            this.phone.open();
            this.look();
            this.phone.scroll(1.0);
            this.look();
            for (String step : path) {
               this.click(step);
            }

            this.phone.scroll(-6.0);
            this.look();
         }

         for (Host.Call call : new Host.Call[]{
            new Host.Call("ringing", "p1", "Bob", true, 0L, false, false, ""), new Host.Call("calling", "p1", "Bob", false, 0L, false, false, ""),
            new Host.Call("on", "p1", "Bob", true, this.now, false, true, ""), new Host.Call("ended", "p1", "Bob", false, 0L, false, false, "Declined")
         }) {
            this.host.call = call;
            this.look();
         }

         List<String> names = List.of("Bob", "Dina", "Cat", "Steve_2009", "Foxy", "Aziz_uz", "Builders", "AKHU SMP", "English", "O'zbekcha", "Castle", "C", "E", "Error", "fps", "Hi!", "I", "found", "Nice", "Where", "Overworld", "On my way", "Are you", "See you", "2048", "Headset");
         List<String> left = Ui.drawn.stream()
            .filter(t -> t.matches(".*[A-Za-z]{2,}.*") && !t.matches(".*[А-Яа-я].*"))
            .filter(t -> names.stream().noneMatch(t::contains))
            .toList();
         assertEquals(List.of(), left);
      } finally {
         Ui.drawn = null;
      }
   }

   @Test
   void notesAreKept() {
      this.click("appwrite");
      this.click("newnote");
      this.phone.type("Shopping");
      this.phone.key(Phone.Key.ENTER);
      this.phone.type("iron");
      this.look();
      this.click("back");
      assertEquals("Shopping\niron", this.host.saved.get("note.0"));
      this.click("note0");
      this.phone.type("!");
      this.phone.close();
      assertEquals("Shopping\niron!", this.host.saved.get("note.0"));
      this.phone.open();
      this.look();
      this.click("delnote");
      this.click("delnote");
      assertEquals("", this.host.saved.get("note.0"));
   }

   @Test
   void pinnedChatGoesFirst() {
      this.click("appdots");
      int[] row = this.phone.where("chatp3");
      this.phone.hover(row[0], row[1]);
      this.look();
      this.click("starp3");
      assertTrue(this.phone.where("chatp3")[1] < this.phone.where("chatp1")[1]);
      this.click("starp3");
      assertEquals("", this.host.saved.get("pinned"));
   }

   @Test
   void timerRingsWithThePhoneClosed() {
      this.click("appclock");
      this.click("add0");
      this.click("timer");
      this.phone.close();
      assertNull(this.phone.banner());
      this.now += 11_000L;
      assertNotNull(this.phone.banner());
      this.phone.bannerPress(10, 10);
      this.phone.open();
      this.look();
      assertTrue(this.phone.ids().contains("timer"));
   }

   @Test
   void groupsCannotBeCalled() {
      this.click("appdots");
      this.click("chat" + FakeHost.GROUP);
      assertFalse(this.phone.ids().contains("call"));
   }

   /** Thousands of random clicks, keys and drags, in every language and both looks. Nothing may break. */
   @Test
   void survivesAnything() {
      Set<String> seen = new HashSet<>();
      Random random = new Random(7L);
      String[] texts = new String[]{"a", "Salom 😀", "Привет", " ", "1+2=", "x".repeat(260), "%s %d", "👨‍👩‍👧", "\n"};

      for (int i = 0; i < 6000; i++) {
         String last = "";
         try {
            if (i % 150 == 149) {
               // Now and then to a page that is hard to reach by chance.
               this.host.call = null;
               this.phone = new Phone(this.host);
               this.phone.open();
               this.look();
               this.phone.scroll(1.0);
               this.look();
               for (String step : PAGES[i / 150 % PAGES.length]) {
                  this.click(step);
               }
            }

            List<String> ids = this.phone.ids();
            seen.addAll(ids);
            switch (random.nextInt(12)) {
               case 0 -> this.phone.type(texts[random.nextInt(texts.length)]);
               case 1 -> this.phone.key(Phone.Key.values()[random.nextInt(Phone.Key.values().length)]);
               case 2 -> {
                  this.phone.scroll(random.nextInt(9) - 4);
                  if (random.nextInt(4) == 0) {
                     this.phone.rotate();
                  }
               }
               case 3 -> {
                  this.phone.press(random.nextInt(540), random.nextInt(960));
                  this.phone.drag(random.nextInt(540), random.nextInt(960));
                  this.phone.release(random.nextInt(540), random.nextInt(960));
               }
               case 4 -> {
                  if (random.nextInt(12) == 0) {
                     this.phone.close();
                     this.phone.banner();
                     this.now += random.nextInt(90_000);
                     this.phone.open();
                  }
               }
               case 5 -> {
                  if (random.nextInt(25) == 0) {
                     this.host.call = this.host.call == null ? new Host.Call(random.nextBoolean() ? "ringing" : "ended", "p1", "Bob", random.nextBoolean(), 0L, false, false, "Declined") : null;
                  }
               }
               case 6 -> {
                  this.host.saved.put("language", Words.LANGUAGES[random.nextInt(3)][0]);
                  this.host.saved.put("dark", random.nextBoolean() ? "on" : "off");
                  this.host.writes = random.nextBoolean() ? "p1" : "";
                  this.host.cam = Host.Cam.values()[random.nextInt(4)];
               }
               default -> {
                  if (!ids.isEmpty()) {
                     last = ids.get(random.nextInt(ids.size()));
                     int[] at = this.phone.where(last);
                     this.phone.press(at[0], at[1]);
                     this.phone.release(at[0], at[1]);
                  }
               }
            }

            this.now += random.nextInt(400);
            this.host.now = this.now;
            this.phone.paint(this.screen);
         } catch (RuntimeException | Error e) {
            throw new AssertionError("Step " + i + ", clicked " + last + ", on the screen " + this.phone.ids(), e);
         }
      }

      for (String page : List.of("make", "leave", "delnote", "key7", "timer", "play", "turnblock", "recent0", "setdark", "send", "again0", "filternight", "befriend", "yesp5", "setonlyfriends")) {
         assertTrue(seen.contains(page), "never seen: " + page);
      }
   }
}
