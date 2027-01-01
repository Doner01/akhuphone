package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WebPageTest {
   private final BufferedImage screen = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_ARGB_PRE);
   private final List<String> did = new ArrayList<>();
   private String state = "on";
   private boolean full;
   private long now = 1_790_000_000_000L;
   private Phone phone;
   private FakeHost host;

   @BeforeEach
   void start() {
      Phone.clock = () -> this.now;
      this.host = new FakeHost(this.now) {
         @Override
         public String webState() {
            return WebPageTest.this.state;
         }

         @Override
         public boolean webFull() {
            return WebPageTest.this.full;
         }

         @Override
         public String webAddress() {
            return "https://www.instagram.com/akhu/";
         }

         @Override
         public void web(String what, String url) {
            WebPageTest.this.did.add(what + " " + url);
         }
      };
      this.phone = new Phone(this.host);
      this.phone.open();
      this.look();
      this.phone.scroll(1.0);
      this.look();
   }

   @AfterEach
   void stop() {
      Phone.clock = System::currentTimeMillis;
      Words.use("en");
   }

   private void look() {
      this.now += 700L;
      this.phone.paint(this.screen);
      this.phone.paint(this.screen);
   }

   private void click(String id) {
      int[] at = this.phone.where(id);
      assertNotNull(at, id + " in " + this.phone.ids());
      this.phone.press(at[0], at[1]);
      this.phone.release(at[0], at[1]);
      this.look();
   }

   private void save(String name) throws Exception {
      String to = System.getProperty("akhuphone.pictures");
      if (to != null) {
         ImageIO.write(this.screen, "png", new File(to, name + ".png"));
      }
   }

   @Test
   void instagramOpensInTheBrowser() throws Exception {
      this.save("home");
      this.click("appinsta");
      assertEquals(List.of("open https://www.instagram.com/"), this.did);
      assertTrue(this.phone.surfs(), "the keyboard belongs to the page");
      assertFalse(this.phone.typing());
      Phone.Video hole = this.phone.video().getFirst();
      assertTrue(hole.web());
      assertEquals(0, this.screen.getRGB(540, 1000) >>> 24, "the page shows through");
      this.save("instagram");
      this.click("webback");
      this.click("reload");
      this.click("back");
      assertEquals(List.of("back ", "reload ", "close "), this.did.subList(1, 4));
      assertFalse(this.phone.surfing());
   }

   @Test
   void thePhoneTurnsForThePageAndForAVideo() throws Exception {
      this.click("appglobe");
      this.click("rotate");
      assertTrue(this.phone.wide());
      assertEquals(new Phone.Video(false, true, true, 0, 0, 488, 960, 0), this.phone.video().getFirst());
      this.save("wide");
      this.click("address");
      assertTrue(this.phone.typing());
      this.phone.type("abc");
      this.phone.key(Phone.Key.ENTER);
      this.look();
      this.click("rotate");
      assertFalse(this.phone.wide());
      this.full = true;
      this.look();
      assertTrue(this.phone.wide());
      assertEquals(540, this.phone.video().getFirst().w());
      this.full = false;
      this.look();
      assertFalse(this.phone.wide(), "it turns back");
   }

   @Test
   void anAddressIsTyped() throws Exception {
      this.click("appglobe");
      this.click("address");
      assertTrue(this.phone.typing());
      assertFalse(this.phone.surfs());
      this.phone.type("minecraft wiki");
      this.look();
      this.save("address");
      this.phone.key(Phone.Key.ENTER);
      this.look();
      assertEquals("load https://www.google.com/search?q=minecraft+wiki", this.did.getLast());
      assertTrue(this.phone.surfs());
      this.click("address");
      this.phone.press(270, 500);
      this.look();
      assertTrue(this.phone.surfs(), "a click on the page takes the keyboard back");
   }

   @Test
   void withoutTheModItSaysWhatIsMissing() throws Exception {
      for (String language : new String[]{"ru", "uz", "en"}) {
         this.host.set("language", language);
         this.state = "";
         this.look();
         this.click("appglobe");
         assertFalse(this.phone.surfs());
         this.save("missing-" + language);
         this.click("install");
         assertEquals("install ", this.did.getLast());
         for (String next : List.of("gets 42", "restart", "offline", "old", "loader", "wait")) {
            this.state = next;
            this.look();
            this.save(next + "-" + language);
         }

         this.click("back");
      }
   }

   @Test
   void onlyAddressesOfTheWeb() {
      assertEquals("https://youtube.com", WebPage.address(" youtube.com "));
      assertEquals("https://a.uz/b?c=d e".replace(" e", ""), WebPage.address("a.uz/b?c=d"));
      assertEquals("http://1.2.3.4:80/x", WebPage.address("http://1.2.3.4:80/x"));
      assertEquals("https://1.2.3.4:80", WebPage.address("1.2.3.4:80"));
      for (String bad : new String[]{"file:///C:/a.txt", "javascript:alert(1)", "data:text/html,a.b", "chrome://gpu", "what is 2.5 kg"}) {
         assertTrue(WebPage.address(bad).startsWith("https://www.google.com/search?q="), bad);
      }

      assertFalse(WebPage.safe("file:///C:/a.txt"));
      assertEquals("instagram.com", WebPage.host("https://www.instagram.com/a"));
   }
}
