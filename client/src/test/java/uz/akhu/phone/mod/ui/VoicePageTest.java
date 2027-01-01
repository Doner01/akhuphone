package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class VoicePageTest {
   private final BufferedImage screen = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_ARGB_PRE);
   private long now = 1_790_000_000_000L;
   private boolean testing;
   private final FakeHost host = new FakeHost(this.now) {
      @Override public void testMic(boolean on) { VoicePageTest.this.testing = on; }
      @Override public double micLevel() { return VoicePageTest.this.testing ? 0.7 : -1.0; }
   };
   private final Phone phone = new Phone(this.host);

   @AfterEach void stop() {
      Phone.clock = System::currentTimeMillis;
      Words.use("en");
   }

   private void look() {
      this.now += 700L;
      this.phone.paint(this.screen);
      this.phone.paint(this.screen);
   }

   private int[] at(String id) {
      int[] at = this.phone.where(id);
      assertNotNull(at, id + " in " + this.phone.ids());
      return at;
   }

   private void click(String id) {
      int[] at = this.at(id);
      this.phone.press(at[0], at[1]);
      this.phone.release(at[0], at[1]);
      this.look();
   }

   private void save(String name) throws Exception {
      String to = System.getProperty("akhuphone.pictures");
      if (to != null) ImageIO.write(this.screen, "png", new File(to, name + ".png"));
   }

   private void open() {
      Phone.clock = () -> this.now;
      this.phone.open();
      this.look();
      this.click("lock");
      this.click("appbell");
   }

   @Test void slidersGoToTwoHundred() throws Exception {
      this.open();
      this.save("voice-settings");
      this.click("voice");
      int[] at = this.at("slide.micvolume");
      this.phone.press(at[0], at[1]);
      assertEquals("100", this.host.get("micvolume", ""));
      this.phone.drag(600, at[1]);
      this.phone.release(600, at[1]);
      assertEquals("200", this.host.get("micvolume", ""));
      at = this.at("slide.gate");
      this.phone.press(at[0] - 120, at[1]);
      this.phone.release(at[0] - 120, at[1]);
      assertEquals(21, Integer.parseInt(this.host.get("gate", "")), 1);
      this.click("setclean");
      assertEquals("off", this.host.get("clean", ""));
   }

   @Test void theTestStopsWithThePage() throws Exception {
      this.open();
      this.click("voice");
      this.click("testmic");
      assertTrue(this.testing);
      this.save("voice-page");
      for (String language : new String[]{"uz", "ru"}) {
         this.host.set("language", language);
         this.look();
         this.look();
         this.save("voice-" + language);
      }
      this.phone.close();
      assertFalse(this.testing);
      this.phone.open();
      this.look();
      this.click("testmic");
      assertTrue(this.testing);
      this.click("back");
      assertFalse(this.testing);
   }
}
