package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import uz.akhu.phone.TwoPhoneServer;
import uz.akhu.phone.mod.ui.Host;

/** Two actual mod Apps connected to the actual plugin protocol and persistence. No Paper server or EULA. */
class TwoPhonesTest extends TwoPhones {
   @Test void textTypingReadingAndDeleting() throws Exception {
      openBoth();
      ann.act(a -> a.typing(bob.who()));
      until("typing arrives", () -> bob.get(() -> bob.app.writes(ann.who())));
      text(ann, bob, "Hello 👩‍🚀");
      assertEquals(1, server.unread(bob.id, ann.id));
      bob.act(a -> a.open(ann.who()));
      until("read receipt arrives", () -> ann.get(() -> ann.app.read(bob.who()) > 0));
      long time = lines(ann, bob.who()).getLast().time();
      ann.act(a -> a.deleteLine(bob.who(), time));
      until("deleted at both ends", () -> lines(ann, bob.who()).isEmpty() && lines(bob, ann.who()).isEmpty());
   }

   @Test void friendsPrivacyAndBlocking() throws Exception {
      openBoth();
      bob.act(a -> a.set("onlyfriends", "on"));
      drain();
      ann.act(a -> a.send(bob.who(), "not allowed"));
      drain();
      assertEquals(0, server.messages(ann.id, bob.id));
      ann.act(a -> a.friend(bob.who(), "ask"));
      until("request reaches real App", () -> bob.get(() -> bob.app.friends().requests().size() == 1));
      bob.act(a -> a.friend(ann.who(), "yes"));
      until("both become friends", () -> ann.get(() -> ann.app.friends().friends().size() == 1)
         && bob.get(() -> bob.app.friends().friends().size() == 1));
      text(ann, bob, "friends can send");
      bob.act(a -> a.block(ann.who(), true));
      until("friendship removed", () -> ann.get(() -> ann.app.friends().friends().isEmpty()));
      ann.act(a -> a.call(bob.who(), false));
      drain();
      assertNull(bob.get(() -> bob.app.call()));
   }

   @Test void groupMembershipChangesReachBothApps() throws Exception {
      CompletableFuture<String> made = new CompletableFuture<>();
      ann.act(a -> a.newGroup("Castle", List.of(bob.who()), made::complete));
      until("group created", made::isDone);
      String group = made.get();
      ann.act(a -> a.open(group)); bob.act(a -> { a.open(group); a.loadGroup(group); });
      until("group members loaded", () -> bob.get(() -> bob.app.group(group) != null));
      bob.act(a -> a.send(group, "hi group"));
      until("group text", () -> lines(ann, group).stream().anyMatch(l -> l.text().equals("hi group")));
      ann.act(a -> a.groupRemove(group, bob.who()));
      until("removed player loses chat", () -> bob.get(() -> bob.app.lines(group) == null && bob.app.group(group) == null));
      ann.act(a -> a.loadGroup(group));
      drain();
      assertEquals(1, ann.get(() -> ann.app.group(group).members().size()));
   }

   @Test void largePhotoAndBothClipKindsRoundTripAndDelete() throws Exception {
      openBoth();
      for (int mode = 0; mode < 3; mode++) {
         boolean clip = mode > 0;
         String id = media(ann, mode == 2, clip ? 340000 : 0);
         ann.act(a -> a.sendPhoto(bob.who(), id));
         until("media announcement", () -> lines(bob, ann.who()).stream().anyMatch(l -> l.text().equals(id)));
         if (clip) {
            bob.act(a -> a.play(id));
            until("download crosses photo limit and parses", () -> bob.get(() -> bob.app.clipLength(id) == 500));
         } else {
            bob.act(a -> a.photo(id));
            until("JPEG assembled", () -> bob.get(() -> bob.app.photo(id) != null));
            assertEquals(650, bob.get(() -> bob.app.photo(id).getWidth()));
         }
         long time = lines(ann, bob.who()).stream().filter(l -> l.text().equals(id)).findFirst().orElseThrow().time();
         ann.act(a -> a.deleteLine(bob.who(), time));
         until("media message deleted", () -> lines(bob, ann.who()).stream().noneMatch(l -> l.text().equals(id)));
      }
   }

   @Test void callVoiceMuteGameSoundsAndHangup() throws Exception {
      connectCall(false);
      until("microphones open", () -> ann.mic && bob.mic);
      byte[] packet = new Codec.Out().encode(new short[Codec.FRAME]);
      server.send(ann.id, TwoPhoneServer.VOICE, packet);
      until("voice reaches Bob", () -> bob.heard.size() == 1);
      ann.act(a -> a.mute(true));
      until("muted", () -> !ann.mic && bob.get(() -> bob.app.call().muted()));
      server.send(ann.id, TwoPhoneServer.VOICE, packet);
      drain(); assertEquals(1, bob.heard.size());
      ann.act(a -> a.mute(false));
      until("unmuted", () -> ann.mic && ann.get(() -> ann.app.carries()));
      ann.app.noise(new App.Noise("minecraft:entity.pig.ambient", .8F, 1.2F));
      until("game sound reaches Bob", () -> bob.noises.size() == 1);
      bob.act(App::hangup);
      until("both stop hearing", () -> !ann.mic && !bob.mic);
      assertFalse(server.hearing(ann.id)); assertFalse(server.hearing(bob.id));
   }

   @Test void liveVideoStopsWhenCameraTurnsOff() throws Exception {
      connectCall(true);
      ann.film.picture(Host.Cam.SELFIE, new BufferedImage(160, 240, BufferedImage.TYPE_INT_RGB));
      until("real Film frame crosses server", () -> bob.film.other() != null);
      ann.act(a -> a.cam(Host.Cam.OFF));
      until("camera off clears peer frame", () -> bob.film.other() == null);
   }

   @Test void leavingDuringCallClosesOtherMicrophoneAndReconnects() throws Exception {
      connectCall(false);
      bob.home = false; bob.app.visit(); server.leave(bob.id);
      until("remaining call ends", () -> ann.get(() -> ann.app.call().state().equals("ended")) && !ann.mic);
      bob.home = true; bob.app.visit();
      server.join(bob.id, "Bob", (kind, data) -> {
         if (kind.equals(TwoPhoneServer.APP)) bob.app.json(data);
         if (kind.equals("akhuphone:state")) bob.mic = data[0] == 2;
      });
      until("new handshake", () -> server.hellos(bob.id) == 2);
      openBoth(); text(bob, ann, "back again");
   }

   @Test void relayTalksToRealPluginAndReflectsDeletion() throws Exception {
      openBoth(); text(ann, bob, "remove while away");
      long time = lines(ann, bob.who()).getLast().time();
      bob.home = false; bob.app.visit();
      until("phone switches to away mode", () -> bob.get(() -> bob.app.noCalls().startsWith("Calls work")));
      bob.app.show(true);
      bob.act(a -> a.open(ann.who()));
      until("real encrypted HTTP relay opens chat", () -> {
         var all = lines(bob, ann.who()); return all != null && all.size() == 1;
      });
      ann.act(a -> a.deleteLine(bob.who(), time));
      until("server deleted", () -> server.messages(ann.id, bob.id) == 0);
      bob.act(a -> a.open(ann.who()));
      until("away phone reconciles deleted messages", () -> lines(bob, ann.who()).isEmpty());
      bob.act(a -> a.send(ann.who(), "from another world"));
      until("away message delivered", () -> lines(ann, bob.who()).stream().anyMatch(l -> l.text().equals("from another world")));
   }

   @Test void rejectedVideoCallAfterHangupDoesNotLeaveCameraRunning() throws Exception {
      connectCall(false);
      ann.act(App::hangup);
      until("previous call ended", () -> ann.get(() -> ann.app.call().state().equals("ended")));
      bob.act(a -> a.block(ann.who(), true));
      drain();
      ann.act(a -> a.call(bob.who(), true));
      until("refused video call releases camera", () -> ann.get(() -> ann.app.cam() == Host.Cam.OFF));
   }

   @Test void removedGroupIsNotStillReadableOnAwayPhone() throws Exception {
      CompletableFuture<String> made = new CompletableFuture<>();
      ann.act(a -> a.newGroup("Castle", List.of(bob.who()), made::complete));
      until("group made", made::isDone);
      String group = made.get();
      bob.act(a -> a.set("quiet", "on")); drain();
      bob.home = false; bob.app.visit();
      until("away", () -> bob.get(() -> bob.app.noCalls().startsWith("Calls work")));
      bob.app.show(true); bob.act(a -> a.open(group));
      until("away group loaded", () -> {
         var all = lines(bob, group); return all != null && !all.isEmpty();
      });
      ann.act(a -> a.groupRemove(group, bob.who())); drain();
      bob.act(a -> a.open(group));
      until("removed group cache cleared", () -> lines(bob, group).isEmpty());
      assertTrue(bob.get(() -> bob.app.chats().stream().noneMatch(c -> c.id().equals(group))));
   }

   @Test void blockDuringCallClosesBothMicrophones() throws Exception {
      connectCall(true);
      until("microphones ready", () -> ann.mic && bob.mic);
      bob.act(a -> a.block(ann.who(), true));
      until("block ends call", () -> ann.get(() -> ann.app.call().state().equals("ended")) && !ann.mic && !bob.mic);
      assertFalse(server.hearing(ann.id)); assertFalse(server.hearing(bob.id));
      assertEquals(Host.Cam.OFF, ann.get(() -> ann.app.cam()));
   }

   @Test void hiddenSeenDoesNotLeakReadReceipt() throws Exception {
      openBoth();
      bob.act(a -> a.set("hideseen", "on")); drain();
      text(ann, bob, "private reader");
      bob.act(a -> a.open(ann.who()));
      until("server marks read", () -> server.unread(bob.id, ann.id) == 0);
      ann.act(a -> a.open(bob.who())); drain();
      assertEquals(0L, ann.get(() -> ann.app.read(bob.who())));
   }

   @Test void onlyFriendsRejectsCallsAndGroupsUntilAccepted() throws Exception {
      bob.act(a -> a.set("onlyfriends", "on")); drain();
      ann.act(a -> a.call(bob.who(), false)); drain();
      assertNull(bob.get(() -> bob.app.call()));
      CompletableFuture<String> made = new CompletableFuture<>();
      ann.act(a -> a.newGroup("No invite", List.of(bob.who()), made::complete));
      drain(); assertFalse(made.isDone());
      assertTrue(server.errors().stream().anyMatch(s -> s.contains("friends only")));
      ann.act(a -> a.friend(bob.who(), "ask"));
      until("request", () -> bob.get(() -> bob.app.friends().requests().size() == 1));
      bob.act(a -> a.friend(ann.who(), "yes"));
      until("accepted", () -> ann.get(() -> ann.app.friends().friends().size() == 1));
      ann.act(a -> a.newGroup("Friends", List.of(bob.who()), made::complete));
      until("friend can invite", made::isDone);
   }

   @Test void emptyAndDamagedPhotosDoNotPoisonNextUpload() throws Exception {
      openBoth();
      for (byte[] bad : List.of(new byte[0], new byte[]{-1, -40, 1, 2, 3})) {
         String id = UUID.randomUUID().toString().replace("-", "");
         Files.write(ann.files.resolve("photos").resolve(id + ".jpg"), bad);
         ann.act(a -> a.sendPhoto(bob.who(), id)); drain();
         assertTrue(lines(bob, ann.who()).isEmpty());
      }
      String id = media(ann, false, 0);
      ann.act(a -> a.sendPhoto(bob.who(), id));
      until("valid upload after broken files", () -> lines(bob, ann.who()).stream().anyMatch(l -> l.text().equals(id)));
   }

   @Test void legacyModCanStillChatAndCallWithoutDuplicateGameSounds() throws Exception {
      server.legacy(bob.id); drain();
      openBoth(); text(ann, bob, "legacy");
      connectCall(false);
      until("sound relay enabled in sender", () -> ann.get(() -> ann.app.carries()));
      ann.app.noise(new App.Noise("minecraft:entity.pig.ambient", 1, 1)); drain();
      assertTrue(bob.noises.isEmpty(), "a v1 peer must use the server's sound route, not both");
      bob.act(App::hangup); until("legacy peer can hang up", () -> !ann.mic && !bob.mic);
   }

   @Test void oldPlayerDataStillWorksWithRealApps() throws Exception {
      ann.close(); bob.close(); server.close();
      Path people = Files.createDirectories(folder.resolve("server/people"));
      // The 1.x player file has none of the 2.0 friends/privacy keys.
      Files.writeString(people.resolve(new UUID(1, 1) + ".yml"), "name: Ann\nquiet: false\nmap: -1\nphotos: []\n");
      Files.writeString(people.resolve(new UUID(2, 2) + ".yml"), "name: Bob\nquiet: false\nmap: -1\nphotos: []\n");
      server = new TwoPhoneServer(folder.resolve("server"));
      ann = new Phone(1, "Ann"); bob = new Phone(2, "Bob");
      until("old players handshake", () -> server.hellos(ann.id) > 0 && server.hellos(bob.id) > 0);
      openBoth(); text(ann, bob, "old files, new phones");
      assertTrue(bob.get(() -> bob.app.friends().friends().isEmpty()));
      assertFalse(bob.get(() -> bob.app.friends().onlyFriends()));
   }

   @Test void realAppRecordingsCanBeSentAndPlayed() throws Exception {
      openBoth();
      byte[] voice = new Codec.Out().encode(new short[Codec.FRAME]);
      for (boolean video : List.of(false, true)) {
         ann.act(a -> { a.cam(video ? Host.Cam.SELFIE : Host.Cam.OFF); a.record(video); });
         ann.app.recordVoice(voice);
         if (video) ann.film.picture(Host.Cam.SELFIE, image(160, 240));
         until("recording reaches minimum length", () -> ann.get(() -> ann.app.recorded() >= 550));
         CompletableFuture<String> recorded = new CompletableFuture<>();
         ann.act(a -> a.recordEnd(recorded::complete));
         assertTrue(recorded.isDone(), "the real App/Recorder wrote a playable recording");
         String id = recorded.get();
         ann.act(a -> a.sendPhoto(bob.who(), id));
         until("recording sent", () -> lines(bob, ann.who()).stream().anyMatch(l -> l.text().equals(id)));
         int heard = bob.heard.size();
         bob.act(a -> a.play(id));
         until("recorded voice is played", () -> bob.heard.size() > heard);
         assertTrue(bob.get(() -> bob.app.clipLength(id) >= 550));
      }
   }
}
