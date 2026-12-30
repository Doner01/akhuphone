package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import uz.akhu.phone.ChessFixtures;

class ChessPagesTest {
   private long now = 1_800_000_000_000L;
   private final List<String> actions = new ArrayList<>();
   private JsonObject board = new JsonObject();
   private BufferedImage screen;
   private Phone phone;

   private FakeHost host(boolean black) {
      board = ChessFixtures.start(black);
      return new FakeHost(now) {
         @Override public String chess(String chat) { return board.toString(); }
         @Override public void chess(String chat, String action, String from, String to, String promotion) {
            actions.add(action + ":" + from + to + promotion);
         }
      };
   }
   private void look() {
      now += 700; phone.paint(screen); phone.paint(screen);
   }
   private void click(String id) {
      int[] at = phone.where(id);
      assertNotNull(at, id + " not in " + phone.ids());
      phone.press(at[0], at[1]); phone.release(at[0], at[1]); look();
   }
   private void open(FakeHost host, int width) {
      Phone.clock = () -> now;
      screen = new BufferedImage(width, width * 16 / 9, BufferedImage.TYPE_INT_ARGB);
      phone = new Phone(host); phone.open(); look(); phone.go("chess", "p1", "push"); look();
   }
   @AfterEach void stop() { Phone.clock = System::currentTimeMillis; }

   @Test void blockFontAllLanguagesThemesSizesAndBothBoardOrientations() throws Exception {
      Path screenshots = Path.of("/tmp/chess-screens"); Files.createDirectories(screenshots);
      for (String language : new String[]{"en", "uz", "ru"}) for (boolean dark : new boolean[]{false, true}) {
         for (int width : new int[]{270, 1080}) for (boolean black : new boolean[]{false, true}) {
            FakeHost host = host(black);
            host.set("font", "block"); host.set("language", language); host.set("dark", dark ? "on" : "off");
            open(host, width);
            assertNotNull(phone.where("chess-" + (black ? "e7" : "e2")));
            assertNotNull(phone.where("chess-resign"));
            assertTrue(phone.area("chess-resign").getMaxY() < phone.area("chess-claim").getMinY());
            assertTrue(phone.area("chess-claim").getMaxY() < 930);
            var area = phone.area("chess-a1");
            assertTrue(area.getMinX() >= 0 && area.getMaxX() <= 540);
            assertTrue(area.getMinY() >= 134 && area.getMaxY() < 960);
            click("chess-" + (black ? "e7" : "e2"));
            assertTrue(board.getAsJsonArray("legal").toString().contains(black ? "e7e6" : "e2e3"));
            ImageIO.write(screen, "png", screenshots.resolve(language + "-" + (dark ? "dark" : "light") + "-" + width + (black ? "-black" : "-white") + ".png").toFile());
            click("chess-" + (black ? "e5" : "e4"));
            assertEquals(black ? "move:e7e5" : "move:e2e4", actions.getLast());
         }
      }
   }

   @Test void legalTargetsOnlyPromotionChoicesAndConfirmedResignation() {
      open(host(false), 540);
      click("chess-e2"); click("chess-e5");
      assertTrue(actions.isEmpty());
      click("chess-e2"); click("chess-e4");
      assertEquals(List.of("move:e2e4"), actions);
      board.addProperty("board", "K...............................................P..............k");
      JsonArray promotion = new JsonArray();
      for (String p : new String[]{"q", "r", "b", "n"}) promotion.add("a7a8" + p);
      board.add("legal", promotion); board.addProperty("revision", 3); look();
      click("chess-a7"); click("chess-a8");
      for (String p : new String[]{"q", "r", "b", "n"}) assertNotNull(phone.where("promote-" + p));
      click("promote-n"); assertEquals("move:a7a8n", actions.getLast());
      click("chess-resign"); assertFalse(actions.contains("resign:"));
      click("chess-resign"); assertEquals("resign:", actions.getLast());
   }

   @Test void invitationEndedAndOldHostScreensNeverOfferMoves() {
      FakeHost host = host(false);
      for (String state : new String[]{"none", "invited", "draw-stalemate", "white-wins-mate"}) {
         board.addProperty("state", state); open(host, 540);
         assertNull(phone.where("chess-e2"));
         if (state.equals("none")) click("chess-invite");
         if (state.equals("invited")) click("chess-decline");
         if (state.startsWith("draw-")) click("chess-rematch");
      }
      open(new FakeHost(now), 540);
      assertNull(phone.where("chess-invite")); assertNull(phone.where("chess-e2"));
   }

   @Test void profileEntryIsReachableForFriendsAndBackWorks() {
      FakeHost host = host(false);
      host.friends = new Host.Friends(List.of(new Host.Person("p1", "Bob", true)), List.of(), List.of(), List.of(), false, false);
      open(host, 540);
      phone.go("profile", "p1", "push"); look();
      // The profile may scroll when photos precede the chess card.
      for (int i = 0; i < 4 && phone.where("profilechess") == null; i++) { phone.scroll(-3); look(); }
      click("profilechess");
      assertNotNull(phone.where("chess-e2"));
      click("back"); assertNull(phone.where("chess-e2"));
   }

   @Test void iconActionsKeepTheirLabelsConfirmationAndDrawCommands() throws Exception {
      FakeHost host = host(false);
      host.set("font", "block"); host.set("language", "en"); host.set("dark", "on");
      open(host, 1080);
      click("chess-draw"); assertEquals("offer:", actions.getLast());
      board.addProperty("offer", "p1"); board.addProperty("revision", 3); look();
      click("chess-draw"); assertEquals("draw:", actions.getLast());
      click("chess-reject"); assertEquals("reject:", actions.getLast());
      board.addProperty("offer", ""); board.addProperty("claim", true); board.addProperty("revision", 4); look();
      click("chess-claim"); assertEquals("claim:", actions.getLast());
      board.addProperty("claim", false); board.addProperty("revision", 5); look();
      click("chess-claim"); click("chess-e2"); click("chess-e4");
      assertEquals("claim:e2e4", actions.getLast());
      click("chess-resign"); assertFalse(actions.contains("resign:"));
      ImageIO.write(screen, "png", Path.of("/tmp/chess-screens/en-dark-1080-confirm-resign.png").toFile());
   }

   @Test void shadedPromotionPiecesAndLabelsWorkInEveryLanguageAndTheme() throws Exception {
      Path screenshots = Path.of("/tmp/chess-screens"); Files.createDirectories(screenshots);
      for (String language : new String[]{"en", "uz", "ru"}) for (boolean dark : new boolean[]{false, true}) {
         for (int width : new int[]{270, 1080}) for (boolean black : new boolean[]{false, true}) {
            FakeHost host = host(black); board = ChessFixtures.promotion(black);
            host.set("font", "block"); host.set("language", language); host.set("dark", dark ? "on" : "off");
            open(host, width); click(black ? "chess-a2" : "chess-a7"); click(black ? "chess-a1" : "chess-a8");
            for (String piece : new String[]{"q", "r", "b", "n"}) assertNotNull(phone.where("promote-" + piece));
            ImageIO.write(screen, "png", screenshots.resolve(language + "-" + (dark ? "dark" : "light") + "-" + width + "-promotion" + (black ? "-black" : "") + ".png").toFile());
            click("promote-r"); assertEquals(black ? "move:a2a1r" : "move:a7a8r", actions.getLast());
         }
      }
   }

   @Test void primaryAndSecondaryCardsUseTheSameVisibleGap() {
      open(host(false), 540);
      var resign = phone.area("chess-resign");
      var draw = phone.area("chess-draw");
      var claim = phone.area("chess-claim");
      double across = draw.getMinX() - resign.getMaxX();
      double down = claim.getMinY() - resign.getMaxY() - 4; // the raised card's lower shadow
      assertEquals(across, down, .01, "the lower card needs the same clear gap as the pair");
   }

   @Test void allChessPagesKeepControlsAlignedAndSeparatedFromLegendsAndFooter() {
      for (String language : new String[]{"en", "uz", "ru"}) for (boolean dark : new boolean[]{false, true}) {
         for (int width : new int[]{270, 1080}) for (boolean black : new boolean[]{false, true}) {
            for (String state : new String[]{"none", "invited", "playing", "draw-stalemate", "white-wins-mate"}) {
               FakeHost host = host(black); board.addProperty("state", state);
               if (state.equals("playing")) board.addProperty("offer", black ? "p1" : "other");
               host.set("font", "block"); host.set("language", language); host.set("dark", dark ? "on" : "off");
               open(host, width);
               for (String id : phone.ids()) {
                  if (!id.startsWith("chess-") || id.matches("chess-[a-h][1-8]")) continue;
                  var area = phone.area(id);
                  assertTrue(area.getMinX() >= ChessLayout.FRAME_X && area.getMaxX() <= ChessLayout.FRAME_X + ChessLayout.FRAME_WIDTH, id);
                  assertTrue(area.getMinY() >= ChessLayout.ACTIONS_Y && area.getMaxY() + 4 <= 930, id);
               }
               if (state.equals("playing")) {
                  var first = phone.area("chess-resign");
                  var lower = phone.area("chess-reject");
                  assertNotNull(lower);
                  assertEquals(ChessLayout.GAP, lower.getMinY() - first.getMaxY() - 4, .01);
               }
            }
         }
      }
   }
}
