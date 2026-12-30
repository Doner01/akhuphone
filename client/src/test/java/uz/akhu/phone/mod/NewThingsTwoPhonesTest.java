package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import uz.akhu.phone.TwoPhoneServer;
import uz.akhu.phone.mod.ui.Host;

/** What came with 2.1, between two real phones and the real plugin. */
class NewThingsTwoPhonesTest extends TwoPhones {
   private static final String HEART = "\u2764\uFE0F", LAUGH = "\uD83D\uDE02";

   private Host.Line last(Phone phone, String chat) throws Exception {
      var all = lines(phone, chat);
      return all == null || all.isEmpty() ? null : all.getLast();
   }

   private void goAway(Phone phone, Phone friend) throws Exception {
      phone.home = false; phone.app.visit();
      until("away", () -> phone.get(() -> phone.app.noCalls().startsWith("Calls work")));
      phone.app.show(true);
      phone.act(a -> a.open(friend.who()));
      until("chat opened through the relay", () -> lines(phone, friend.who()) != null);
   }

   private String group(Phone by, Phone... others) throws Exception {
      CompletableFuture<String> made = new CompletableFuture<>();
      by.act(a -> a.newGroup("Castle", Arrays.stream(others).map(Phone::who).toList(), made::complete));
      until("group made", made::isDone);
      return made.get();
   }

   @Test void answersAndReactionsReachBothPhones() throws Exception {
      openBoth(); text(ann, bob, "Where is the castle?");
      assertTrue(bob.get(() -> bob.app.features21()));
      long time = last(bob, ann.who()).time();
      bob.act(a -> a.reply(ann.who(), time, "Behind the hill"));
      until("answer arrives", () -> last(ann, bob.who()).text().equals("Behind the hill"));
      for (Phone phone : List.of(ann, bob)) {
         Host.Line line = last(phone, phone == ann ? bob.who() : ann.who());
         assertEquals(time, line.replyTo());
         assertEquals("Ann", line.replyFrom());
         assertEquals("Where is the castle?", line.replyText());
      }
      bob.act(a -> a.react(ann.who(), time, HEART));
      until("reaction at Ann", () -> lines(ann, bob.who()).getFirst().reactions().equals(Map.of(HEART, 1)));
      assertNull(lines(ann, bob.who()).getFirst().reacted());
      ann.act(a -> a.react(bob.who(), time, HEART));
      until("two hearts", () -> lines(bob, ann.who()).getFirst().reactions().equals(Map.of(HEART, 2)));
      assertEquals(HEART, lines(bob, ann.who()).getFirst().reacted());
      bob.act(a -> a.react(ann.who(), time, LAUGH));
      until("another one instead", () -> lines(ann, bob.who()).getFirst().reactions().equals(Map.of(HEART, 1, LAUGH, 1)));
      bob.act(a -> a.react(ann.who(), time, LAUGH));
      until("taken back", () -> lines(ann, bob.who()).getFirst().reactions().equals(Map.of(HEART, 1)));
      drain();
      ann.act(a -> a.deleteLine(bob.who(), time));
      until("deleted", () -> lines(bob, ann.who()).size() == 1);
      assertNull(last(bob, ann.who()).replyText(), "gone from the answer at once");
      bob.act(a -> a.open(ann.who())); drain();
      assertNull(last(bob, ann.who()).replyText(), "what was deleted is not shown in an answer");
      bob.act(a -> a.reply(ann.who(), time, "Still here?"));
      until("an answer to a deleted message still arrives", () -> last(ann, bob.who()).text().equals("Still here?"));
      assertEquals(0L, last(ann, bob.who()).replyTo());
   }

   @Test void onlyTheThreeReactionsAndOnlyFromPeopleWhoMayWrite() throws Exception {
      openBoth(); text(ann, bob, "hi");
      long time = last(bob, ann.who()).time();
      bob.act(a -> a.react(ann.who(), time, "\uD83D\uDCA9")); drain();
      assertTrue(last(ann, bob.who()).reactions().isEmpty());
      ann.act(a -> a.block(bob.who(), true)); drain();
      bob.act(a -> a.react(ann.who(), time, HEART)); drain();
      bob.act(a -> a.forward(ann.who(), time, ann.who())); drain();
      assertTrue(last(ann, bob.who()).reactions().isEmpty());
      assertEquals(1, server.messages(ann.id, bob.id));
   }

   @Test void forwardsTextAndPhotoToAGroup() throws Exception {
      openBoth(); text(ann, bob, "Look at this");
      String photo = media(ann, false, 0);
      ann.act(a -> a.sendPhoto(bob.who(), photo));
      until("photo", () -> last(bob, ann.who()).text().equals(photo));
      String group = group(bob, ann);
      ann.act(a -> a.open(group)); bob.act(a -> a.open(group)); drain();
      for (Host.Line line : lines(bob, ann.who())) {
         bob.act(a -> a.forward(ann.who(), line.time(), group));
         until("forwarded " + line.kind(), () -> last(ann, group) != null && last(ann, group).text().equals(line.text()));
         assertTrue(last(ann, group).forwarded());
         assertEquals("Bob", last(ann, group).from());
      }
      long first = lines(ann, bob.who()).getLast().time();
      ann.act(a -> a.deleteLine(bob.who(), first)); drain();
      ann.act(a -> a.deletePhoto(photo));
      ann.act(a -> a.photo(photo));
      until("the forwarded photo outlives the first one", () -> ann.get(() -> ann.app.photo(photo) != null));
   }


   @Test void aNewMemberDoesNotReadOlderMessagesThroughAnAnswer() throws Exception {
      try (Phone cy = new Phone(3, "Cy")) {
         until("third phone", () -> server.hellos(cy.id) > 0);
         String group = group(ann, bob);
         ann.act(a -> a.open(group)); bob.act(a -> a.open(group)); drain();
         ann.act(a -> a.send(group, "The chest is under the bed"));
         until("before the new member", () -> last(bob, group) != null);
         long time = last(bob, group).time();
         ann.act(a -> a.groupAdd(group, cy.who()));
         cy.act(a -> { a.open(group); a.loadGroup(group); });
         until("new member", () -> cy.get(() -> cy.app.group(group) != null) && lines(cy, group) != null);
         bob.act(a -> a.reply(group, time, "Nice"));
         for (Phone phone : List.of(ann, cy)) {
            until("the answer reaches " + phone.name, () -> last(phone, group) != null && last(phone, group).text().equals("Nice"));
            cy.act(a -> a.open(group)); drain();
            assertEquals(phone == ann ? "The chest is under the bed" : null, last(phone, group).replyText());
         }
         assertTrue(lines(cy, group).stream().noneMatch(l -> l.text().contains("chest")));
      }
   }

   @Test void readsALongChatToItsFirstMessage() throws Exception {
      server.fill(ann.id, bob.id, 2100);
      openBoth();
      assertEquals(60, lines(ann, bob.who()).size());
      until("everything is loaded at home", () -> { ann.act(a -> a.older(bob.who())); return ann.get(() -> ann.app.complete(bob.who())); });
      List<Host.Line> all = lines(ann, bob.who());
      assertEquals(2000, all.size());
      assertEquals("line 100", all.getFirst().text());
      for (int i = 1; i < all.size(); i++) assertTrue(all.get(i).time() > all.get(i - 1).time(), "no gap and nothing twice");
      goAway(bob, ann);
      assertEquals(100, lines(bob, ann.who()).size());
      // The server lets a phone elsewhere ask twice a second, so this takes a few seconds.
      for (int i = 0; i < 6 && !bob.get(() -> bob.app.complete(ann.who())); i++) {
         int have = lines(bob, ann.who()).size();
         until("an older page", () -> { bob.act(a -> a.older(ann.who())); return lines(bob, ann.who()).size() > have; });
      }
      assertTrue(lines(bob, ann.who()).size() >= 1300);
      assertEquals("line 2099", last(bob, ann.who()).text());
      ann.act(a -> a.send(bob.who(), "newest"));
      until("a new message comes after them", () -> last(bob, ann.who()).text().equals("newest"));
      List<Host.Line> away = lines(bob, ann.who());
      assertTrue(away.size() > 1300, "the older pages stay");
      for (int i = 1; i < away.size(); i++) assertTrue(away.get(i).time() > away.get(i - 1).time(), "no message twice");
   }

   @Test void photosAndVoiceArriveAwayFromTheServer() throws Exception {
      openBoth();
      String photo = media(ann, false, 0), voice = media(ann, false, 340000), video = media(ann, true, 700000);
      for (String id : List.of(photo, voice, video)) {
         ann.act(a -> a.sendPhoto(bob.who(), id));
         until("sent", () -> last(bob, ann.who()) != null && last(bob, ann.who()).text().equals(id));
      }
      goAway(bob, ann);
      assertEquals(List.of(photo, voice, video), lines(bob, ann.who()).stream().map(Host.Line::text).toList());
      bob.act(a -> a.photo(photo));
      until("photo through the relay", () -> bob.get(() -> bob.app.photo(photo) != null));
      assertEquals(650, bob.get(() -> bob.app.photo(photo).getWidth()));
      int heard = bob.heard.size();
      bob.act(a -> a.play(voice));
      assertTrue(bob.get(() -> bob.app.loading(voice)));
      until("voice is heard", () -> bob.heard.size() > heard);
      bob.act(a -> a.play(video));
      until("video plays", () -> bob.get(() -> bob.app.clipLength(video) == 500));
      // Somebody who is not in the chat gets nothing, even with the right name of the file.
      Phone cat = new Phone(3, "Cat");
      try {
         until("Cat is there", () -> server.hellos(cat.id) > 0 && server.tokens(cat.id) > 0);
         goAway(cat, ann);
         until("server version known", () -> cat.get(() -> cat.app.features21()));
         cat.act(a -> a.photo(photo)); cat.act(a -> a.play(voice));
         until("refused", () -> cat.get(() -> !cat.app.loading(voice)));
         assertNull(cat.get(() -> cat.app.photo(photo)));
         assertEquals(-1, cat.get(() -> cat.app.clipLength(voice)));
      } finally { cat.close(); }
   }

   @Test void answersReactsAndForwardsFromElsewhere() throws Exception {
      openBoth(); text(ann, bob, "hello traveller");
      long time = last(ann, bob.who()).time();
      goAway(bob, ann);
      until("server version known", () -> bob.get(() -> bob.app.features21()));
      bob.act(a -> a.reply(ann.who(), time, "from far away"));
      until("answer from elsewhere", () -> last(ann, bob.who()).text().equals("from far away"));
      assertEquals("hello traveller", last(ann, bob.who()).replyText());
      bob.act(a -> a.react(ann.who(), time, LAUGH));
      until("reaction from elsewhere", () -> lines(ann, bob.who()).getFirst().reactions().equals(Map.of(LAUGH, 1)));
      until("and on the own phone", () -> LAUGH.equals(lines(bob, ann.who()).getFirst().reacted()));
      bob.act(a -> a.forward(ann.who(), time, Link.ALL));
      until("forwarded from elsewhere", () -> server.messages(bob.id, new UUID(0, 0)) == 1);
      assertNotNull(bob.get(() -> bob.app.noServer()), "news and reports need the server itself");
   }

   @Test void newsReachEverybodyAndOnlyOperatorsWriteThem() throws Exception {
      bob.act(a -> a.postNews("Fake", "", () -> fail("not an operator"))); drain();
      assertTrue(bob.get(() -> bob.app.news().news().isEmpty()));
      server.operator(ann.id);
      ann.act(Host::loadNews);
      until("Ann may write", () -> ann.get(() -> ann.app.news().post()));
      CompletableFuture<Boolean> out = new CompletableFuture<>();
      ann.act(a -> a.postNews("Event on Friday", "Bring a sword.\nStart at 18:00", () -> out.complete(true)));
      until("Bob has the news", () -> out.isDone() && bob.get(() -> bob.app.news().news().size() == 1));
      Host.NewsItem item = bob.get(() -> bob.app.news().news().getFirst());
      assertEquals("Event on Friday|Bring a sword.\nStart at 18:00|Ann", item.title() + "|" + item.text() + "|" + item.from());
      assertFalse(bob.get(() -> bob.app.news().post()));
      bob.act(a -> a.deleteNews(item.time())); drain();
      assertEquals(1, ann.get(() -> ann.app.news().news().size()));
      drain();
      ann.act(a -> a.deleteNews(item.time()));
      until("deleted everywhere", () -> bob.get(() -> bob.app.news().news().isEmpty()));
   }

   @Test void reportsAreReadByOperatorsOnly() throws Exception {
      String text = "The camera is black. /login secret123 \nmy mail is bob@example.com, server 10.20.30.40:25565";
      String shown = bob.get(() -> bob.app.reportPreview(text));
      for (String secret : List.of("secret123", "bob@example.com", "10.20.30.40")) assertFalse(shown.contains(secret), shown);
      CompletableFuture<Boolean> sent = new CompletableFuture<>();
      bob.act(a -> a.sendReport(text, () -> sent.complete(true)));
      until("sent", sent::isDone);
      drain();
      bob.act(Host::loadReports); drain();
      assertTrue(bob.get(() -> bob.app.reports().isEmpty()), "Bob is not an operator");
      assertEquals(-1, bob.get(() -> bob.app.reportCount()));
      server.operator(ann.id); drain();
      ann.act(Host::loadReports);
      until("Ann reads it", () -> ann.get(() -> ann.app.reports().size() == 1));
      Host.Report one = ann.get(() -> ann.app.reports().getFirst());
      assertNull(one.mods());
      ann.act(a -> a.openReport(one.time()));
      until("with the mods", () -> ann.get(() -> ann.app.reports().getFirst().mods() != null));
      assertEquals(shown, Host.Report.words(ann.get(() -> ann.app.reports().getFirst())), "what was shown is what was sent");
      drain();
      ann.act(a -> a.deleteReport(one.time()));
      until("deleted", () -> ann.get(() -> ann.app.reports().isEmpty()));
      assertEquals(0, ann.get(() -> ann.app.reportCount()));
   }

   @Test void friendsAreOnTheMapOnlyWhenTheyWant() throws Exception {
      server.together();
      bob.world = new Host.MapView("Overworld", 1, 64, 1, List.of(), false, new Host.MapPoint("Nether", 5, 70, 5));
      assertFalse(ann.get(() -> ann.app.map().sharing()), "off until somebody turns it on");
      ann.act(a -> a.shareLocation(true)); drain();
      bob.act(Host::loadMap); drain();
      assertTrue(bob.get(() -> bob.app.map().friends().isEmpty()), "not a friend yet");
      ann.act(a -> a.friend(bob.who(), "ask")); drain();
      bob.act(a -> a.friend(ann.who(), "yes")); drain();
      bob.act(Host::loadMap);
      until("Ann is on the map of Bob", () -> bob.get(() -> bob.app.map().friends().equals(List.of(new Host.MapFriend(ann.who(), "Ann", 12, -3)))));
      ann.act(Host::loadMap); drain();
      assertTrue(ann.get(() -> ann.app.map().friends().isEmpty()), "Bob does not share");
      assertEquals("Nether", bob.get(() -> bob.app.map().death().world()));
      ann.act(a -> a.shareLocation(false)); drain();
      bob.act(Host::loadMap);
      until("gone", () -> bob.get(() -> bob.app.map().friends().isEmpty()));
   }

   @Test void aPlaceFromTheMapArrivesAsALocation() throws Exception {
      openBoth();
      ann.act(a -> a.sendSpot(bob.who(), new Host.MapPoint("Overworld", 1200, Host.MapPoint.NO_HEIGHT, -350)));
      until("a chosen place", () -> last(bob, ann.who()) != null);
      assertEquals("l", last(bob, ann.who()).kind());
      assertEquals("Overworld  x 1200 z -350", last(bob, ann.who()).text());
      assertEquals("Overworld  x 1200 z -350", last(ann, bob.who()).text(), "Ann sees it too");
      server.died(ann.id, 10, 63, -7);
      drain();
      ann.act(a -> a.sendDeath(bob.who()));
      until("the death point", () -> last(bob, ann.who()).text().equals("Overworld  10 63 -7"));
      drain();
      ann.act(a -> a.sendSpot(bob.who(), new Host.MapPoint("Nether", 1, Host.MapPoint.NO_HEIGHT, 1))); drain();
      ann.act(a -> a.sendSpot(bob.who(), new Host.MapPoint("Overworld", 30000001, Host.MapPoint.NO_HEIGHT, 1))); drain();
      bob.act(a -> a.sendDeath(ann.who())); drain();
      assertEquals(2, lines(bob, ann.who()).size(), "another world, behind the end of the world, and no death");
      bob.act(a -> a.block(ann.who(), true)); drain();
      ann.act(a -> a.sendSpot(bob.who(), new Host.MapPoint("Overworld", 5, Host.MapPoint.NO_HEIGHT, 5))); drain();
      assertEquals(2, lines(bob, ann.who()).size(), "blocked");
      goAway(bob, ann);
      assertEquals("Overworld  x 1200 z -350", lines(bob, ann.who()).getFirst().text(), "also from elsewhere");
      assertEquals("l", lines(bob, ann.who()).getFirst().kind());
      bob.act(a -> a.sendSpot(ann.who(), new Host.MapPoint("Overworld", 5, Host.MapPoint.NO_HEIGHT, 5))); drain();
      assertEquals(2, lines(ann, bob.who()).size(), "only on the server itself");
   }

   @Test void strangeOrdersForAPlaceAreRefused() throws Exception {
      openBoth();
      for (String what : List.of(
         "\"to\":\"%s\"", "\"to\":\"%s\",\"world\":\"Overworld\",\"x\":1.5,\"z\":2", "\"to\":\"%s\",\"world\":\"Overworld\",\"x\":\"1 2 3\",\"z\":2",
         "\"to\":\"%s\",\"world\":\"Overworld\",\"x\":1e999999,\"z\":2", "\"to\":\"%s\",\"world\":\"arena\",\"x\":1,\"z\":2", "\"to\":\"%s\",\"x\":1,\"z\":2",
         "\"to\":\"00000000-0000-0000-0000-00000000abcd\",\"world\":\"Overworld\",\"x\":1,\"z\":2")) {
         server.send(ann.id, TwoPhoneServer.APP, ("{\"do\":\"spot\",\"n\":-5," + what.formatted(bob.who()) + "}").getBytes(java.nio.charset.StandardCharsets.UTF_8));
         drain();
      }
      assertTrue(lines(bob, ann.who()).isEmpty(), lines(bob, ann.who()).toString());
      assertEquals(7, server.errors().size(), "each one gets an answer: " + server.errors());
   }

   @Test void ringsWithTheToneOfTheCallerUntilAnswered() throws Exception {
      bob.act(a -> { a.set("ring", "harp"); a.set("ring." + ann.who(), "pling"); });
      ann.act(a -> a.call(bob.who(), false));
      until("a melody rings", () -> bob.sounds.stream().filter(s -> s.startsWith("ring:")).count() >= 4);
      assertTrue(bob.sounds.stream().filter(s -> s.startsWith("ring:")).allMatch(s -> s.startsWith("ring:pling:")), bob.sounds.toString());
      assertTrue(ann.sounds.stream().noneMatch(s -> s.startsWith("ring:")));
      bob.act(App::answer);
      until("answered", () -> bob.get(() -> bob.app.call().state().equals("on")));
      int rang = bob.sounds.size();
      Thread.sleep(400);
      assertEquals(rang, bob.sounds.size(), "silent after the answer");
      bob.act(App::hangup);
      until("over", () -> bob.get(() -> bob.app.call() == null));
      bob.act(a -> a.set("quiet", "on")); drain();
      ann.act(a -> a.call(bob.who(), false));
      until("rings again", () -> bob.get(() -> bob.app.call() != null && bob.app.call().state().equals("ringing")));
      Thread.sleep(300);
      assertEquals(rang, bob.sounds.size(), "quiet stays quiet");
   }

   private void allOf(Phone phone, Phone friend, int count) throws Exception {
      until("every page", () -> {
         phone.act(a -> a.older(friend.who()));
         return lines(phone, friend.who()).size() == count;
      });
   }

   @Test void whatChangesInOldPagesReachesAPhoneElsewhere() throws Exception {
      server.fill(ann.id, bob.id, 520);
      openBoth(); goAway(bob, ann); allOf(bob, ann, 520);
      List<Host.Line> all = lines(bob, ann.who());
      long first = all.get(0).time(), second = all.get(1).time(), middle = all.get(250).time();
      ann.act(a -> { a.deleteLine(bob.who(), first); a.deleteLine(bob.who(), middle); a.react(bob.who(), second, HEART); });
      until("both are gone and the heart is there", () -> {
         List<Host.Line> now = lines(bob, ann.who());
         return now.size() == 518 && now.getFirst().time() == second && now.getFirst().reactions().equals(Map.of(HEART, 1)) && now.stream().noneMatch(l -> l.time() == middle);
      });
      List<Long> times = lines(bob, ann.who()).stream().map(Host.Line::time).toList();
      assertEquals(times.stream().distinct().sorted().toList(), times, "in order and nothing twice");
   }

   @Test void manyMessagesAtOnceLeaveNoHoleElsewhere() throws Exception {
      server.fill(ann.id, bob.id, 50);
      openBoth(); goAway(bob, ann);
      until("the first fifty", () -> lines(bob, ann.who()).size() == 50);
      server.fill(ann.id, bob.id, 330);
      until("all of them", () -> lines(bob, ann.who()).size() == 380);
      List<Long> times = lines(bob, ann.who()).stream().map(Host.Line::time).toList();
      assertEquals(times.stream().distinct().sorted().toList(), times);
   }
}
