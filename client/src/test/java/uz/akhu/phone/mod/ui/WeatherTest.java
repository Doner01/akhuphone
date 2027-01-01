package uz.akhu.phone.mod.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class WeatherTest {
   private final BufferedImage screen = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_ARGB_PRE);
   private long now = 1_790_000_000_000L;
   private Host.Sky sky = new Host.Sky(12L * 24000L + 6000L, "clear", "Plains");
   private final FakeHost host = new FakeHost(this.now) {
      @Override
      public Host.Sky sky() {
         return WeatherTest.this.sky;
      }
   };
   private final Phone phone = new Phone(this.host);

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
   void countsToNightAndMorning() {
      assertEquals("12:00", Weather.clock(6000L));
      assertEquals("00:00", Weather.clock(24000L * 7L + 18000L));
      assertEquals(6542L, Weather.left(6000L));
      assertTrue(Weather.night(13000L));
      assertEquals(23460L - 13000L, Weather.left(13000L));
      assertFalse(Weather.night(23500L));
      assertEquals(500L + 12542L, Weather.left(23500L));
   }

   @Test
   void opensFromTheHomeScreenAndWarnsOnce() throws Exception {
      Phone.clock = () -> this.now;
      this.phone.open();
      this.look();
      this.phone.scroll(1.0);
      this.look();
      this.save("weather-home");
      this.click("weather");
      this.look();
      this.save("weather-day");
      this.sky = new Host.Sky(12L * 24000L + 11341L, "rain", "Plains");
      assertNull(this.phone.banner(), "off until the player wants it");
      this.click("nightwarning");
      this.save("weather-rain");
      assertNull(this.phone.banner());
      this.sky = new Host.Sky(12L * 24000L + 11345L, "rain", "Plains");
      assertNotNull(this.phone.banner());
      this.now += 6000L;
      this.sky = new Host.Sky(12L * 24000L + 11400L, "rain", "Plains");
      assertNull(this.phone.banner());
      for (String[] s : new String[][]{{"en", "storm"}, {"uz", "snow"}, {"ru", "cloud"}, {"ru", "clear"}}) {
         this.host.set("language", s[0]);
         this.sky = new Host.Sky((10L + s[1].length()) * 24000L + 14000L, s[1], "Plains");
         this.look();
         this.save("weather-" + s[0] + "-" + s[1]);
      }
   }
}
