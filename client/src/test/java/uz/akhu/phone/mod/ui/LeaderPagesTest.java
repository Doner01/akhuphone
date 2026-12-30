package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;

class LeaderPagesTest {
   private long now = 1_800_000_000_000L;
   private Phone phone;
   private BufferedImage screen;
   @AfterEach void stop() { Phone.clock = System::currentTimeMillis; }
   private void look() { now += 700; phone.paint(screen); phone.paint(screen); }
   private void click(String id) {
      int[] at = phone.where(id); assertNotNull(at, id);
      phone.press(at[0], at[1]); phone.release(at[0], at[1]); look();
   }
   private JsonObject state(String game) {
      JsonObject out = new JsonObject(); JsonArray rows = new JsonArray();
      for (int i = 1; i <= 10; i++) {
         JsonObject row = row(i, "LongPlayerName" + i, game.equals("mines") ? i * 25 : 900 - i * 20, i == 4);
         rows.add(row);
         if (i == 4) out.add("own", row);
      }
      out.add("leaders", rows); return out;
   }
   private JsonObject row(int rank, String name, int score, boolean mine) {
      JsonObject out = new JsonObject();
      out.addProperty("id", "fixture-" + rank); out.addProperty("name", name);
      out.addProperty("place", rank); out.addProperty("score", score); out.addProperty("mine", mine); return out;
   }
   @Test void allLanguagesWidthsThemesAndGamesAreReadableAndEveryIconWorks() throws Exception {
      Path shots = Files.createDirectories(Path.of("/tmp/leaders-screens"));
      for (String lang : new String[]{"en", "uz", "ru"}) for (boolean dark : new boolean[]{false, true}) for (int width : new int[]{270, 810}) {
         FakeHost host = new FakeHost(now) {
            @Override public String leaderProblem() { return null; }
            @Override public String leaders(String game) { return state(game).toString(); }
         };
         host.set("font", "block"); host.set("language", lang); host.set("dark", dark ? "on" : "off");
         Phone.clock = () -> now;
         screen = new BufferedImage(width, width * 16 / 9, BufferedImage.TYPE_INT_ARGB);
         phone = new Phone(host); phone.open(); look(); phone.go("leaders", "snake", "push"); look();
         for (String game : LeaderPages.GAMES) {
            click("leader-" + game);
            assertEquals(game, phone.page.arg());
            for (String other : LeaderPages.GAMES) {
               var area = phone.area("leader-" + other); assertNotNull(area);
               assertTrue(area.getMinX() >= 20 && area.getMaxX() <= 520);
            }
            ImageIO.write(screen, "png", shots.resolve(lang + "-" + (dark ? "dark" : "light") + "-" + width + "-" + game + ".png").toFile());
         }
      }
   }
   @Test void emptyLoadingOldServerAndOutsideTenRenderWithoutMissingButtons() throws Exception {
      String[] response = {"{}"};
      String[] problem = {null};
      FakeHost host = new FakeHost(now) {
         @Override public String leaderProblem() { return problem[0]; }
         @Override public String leaders(String game) { return response[0]; }
      };
      Phone.clock = () -> now;
      screen = new BufferedImage(270, 480, BufferedImage.TYPE_INT_ARGB);
      phone = new Phone(host); phone.open(); look(); phone.go("leaders", "snake", "push"); look();
      response[0] = "{\"leaders\":[]}"; look();
      JsonObject state = state("snake"); state.add("own", row(87, "MyVeryLongNameHere", 15, true));
      response[0] = state.toString(); look();
      ImageIO.write(screen, "png", Path.of("/tmp/leaders-screens/own-outside-ten.png").toFile());
      for (String message : new String[]{"This needs a newer server.", "This works on AKHU SMP only."}) {
         problem[0] = message; look(); assertNotNull(phone.where("back"));
      }
   }
   @Test void gamesHasTrophyEntry() {
      FakeHost host = new FakeHost(now);
      Phone.clock = () -> now;
      screen = new BufferedImage(270, 480, BufferedImage.TYPE_INT_ARGB);
      phone = new Phone(host); phone.open(); look(); phone.go("games", "", "push"); look();
      click("leaders"); assertEquals("leaders", phone.page.name());
   }
}
