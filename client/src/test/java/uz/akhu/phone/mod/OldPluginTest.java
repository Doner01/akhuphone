package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import uz.akhu.phone.TwoPhoneServer;
import uz.akhu.phone.mod.ui.Host;

/** The mod updates itself while the server still runs the 2.0.0 plugin. */
class OldPluginTest extends TwoPhones {
   private static final String NEWER = "This needs a newer server.";

   @Override boolean old() { return true; }

   private void nothingUnknown() {
      assertEquals(List.of(), server.unknown(), "orders that 2.0.0 does not know");
   }

   @Test void chatsPhotosAndPlacesStillWork() throws Exception {
      openBoth();
      text(ann, bob, "hello"); text(bob, ann, "hi");
      ann.act(a -> a.typing(bob.who()));
      String photo = media(ann, false, 0);
      ann.act(a -> a.sendPhoto(bob.who(), photo));
      until("photo announced", () -> lines(bob, ann.who()).stream().anyMatch(l -> l.text().equals(photo)));
      bob.act(a -> a.photo(photo));
      until("photo arrives", () -> bob.get(() -> bob.app.photo(photo) != null));
      long time = lines(ann, bob.who()).getFirst().time();
      ann.act(a -> a.deleteLine(bob.who(), time));
      until("deleted at both", () -> lines(bob, ann.who()).stream().noneMatch(l -> l.time() == time));
      nothingUnknown();
      assertTrue(server.errors().isEmpty(), server.errors().toString());
   }

   @Test void aLongChatIsReadToItsFirstMessage() throws Exception {
      server.fill(ann.id, bob.id, 100);
      openBoth();
      until("all pages", () -> {
         bob.act(a -> a.older(ann.who()));
         return bob.get(() -> bob.app.complete(ann.who()));
      });
      List<Host.Line> all = lines(bob, ann.who());
      assertEquals(100, all.size());
      assertEquals("line 0", all.getFirst().text());
      nothingUnknown();
   }

   @Test void callsAndTheirVoiceStillWork() throws Exception {
      connectCall(true);
      until("microphones open", () -> ann.mic && bob.mic);
      server.send(ann.id, TwoPhoneServer.VOICE, new Codec.Out().encode(new short[Codec.FRAME]));
      until("voice reaches Bob", () -> bob.heard.size() == 1);
      bob.act(App::hangup);
      until("both stop", () -> !ann.mic && !bob.mic);
      nothingUnknown();
   }

   @Test void whatIsNewSaysThatTheServerIsTooOld() throws Exception {
      openBoth(); text(ann, bob, "hello");
      assertFalse(ann.get(() -> ann.app.features21()), "no replies, reactions or forwarding");
      assertEquals(NEWER, ann.get(() -> ann.app.noServer()));
      assertEquals(NEWER, ann.get(() -> ann.app.leaderProblem()));
      assertEquals("", ann.get(() -> ann.app.leaders("snake")));
      ann.act(a -> a.leaderScore("snake", 22));
      assertEquals("", ann.get(() -> ann.app.chess(bob.who())), "the chess page says that it needs an updated server");
      ann.act(a -> {
         a.loadNews(); a.loadMap(); a.shareLocation(true);
         a.sendReport("The camera is black", () -> fail("not sent"));
         a.sendDeath(bob.who()); a.sendSpot(bob.who(), new Host.MapPoint("minecraft:overworld", 1, Host.MapPoint.NO_HEIGHT, 2));
         a.chess(bob.who(), "invite", "", "", "");
      });
      drain();
      nothingUnknown();
      assertEquals(List.of("hello"), lines(bob, ann.who()).stream().map(Host.Line::text).collect(Collectors.toList()));
      BufferedImage screen = new BufferedImage(540, 960, BufferedImage.TYPE_INT_ARGB);
      ann.app.show(true);
      for (int i = 0; i < 5; i++) {
         ann.app.input(p -> p.paint(screen)); drain();
      }
      nothingUnknown();
   }
}
