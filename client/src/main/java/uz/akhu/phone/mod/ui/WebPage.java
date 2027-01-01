package uz.akhu.phone.mod.ui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** The browser: an address, and below it a hole in the screen where the page shows through. */
public final class WebPage {
   static final String START = "https://www.google.com/";
   static final String INSTAGRAM = "https://www.instagram.com/";
   public static final int TOP = 126;
   public static final int W = 540;
   public static final int H = 794;
   private final Phone phone;

   WebPage(Phone phone) {
      this.phone = phone;
   }

   /** Only pages of the web, and nothing from the disk of the player. */
   public static boolean safe(String url) {
      String low = url.toLowerCase(Locale.ROOT);
      return low.startsWith("https://") || low.startsWith("http://");
   }

   /** Whether a point of the phone is on the page. */
   public static boolean on(int x, int y) {
      return x >= 0 && x < W && y >= TOP && y < TOP + H;
   }

   /** What was typed is an address, or something to look for. */
   static String address(String typed) {
      String s = typed.strip();
      if (safe(s)) {
         return s;
      }

      return s.matches("[^\\s:/?#]+\\.[^\\s:/?#.]{2,}(:\\d+)?([/?#]\\S*)?|\\d+(\\.\\d+){3}(:\\d+)?(/\\S*)?")
         ? "https://" + s
         : "https://www.google.com/search?q=" + URLEncoder.encode(s, StandardCharsets.UTF_8);
   }

   static String host(String url) {
      try {
         String host = URI.create(url).getHost();
         return host == null ? url : host.replaceFirst("^www\\.", "");
      } catch (IllegalArgumentException e) {
         return url;
      }
   }

   void enter() {
      this.phone.host.web("open", this.phone.page.arg());
   }

   void go() {
      String typed = this.phone.field().s.toString();
      if (!typed.isBlank()) {
         this.phone.host.web("load", address(typed));
      }

      this.phone.focus(false);
   }

   boolean ready() {
      return List.of("on", "loads").contains(this.phone.host.webState());
   }

   void draw(Graphics2D g) {
      String state = this.phone.host.webState();
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      this.phone.status(g, Ui.INK);
      this.phone.button(g, "back", "close", 34.0, 94.0, 19.0, new Color(0, 0, 0, 0), Ui.INK, this.phone::back);
      if (this.ready()) {
         this.phone.button(g, "webback", "back", 80.0, 94.0, 19.0, new Color(0, 0, 0, 0), Ui.BLUE, () -> this.phone.host.web("back", ""));
         this.phone.button(g, "reload", "reload", 506.0, 94.0, 19.0, new Color(0, 0, 0, 0), Ui.BLUE, () -> this.phone.host.web("reload", ""));
         Ui.fill(g, Ui.round(108.0, 72.0, 372.0, 44.0, 22.0), Ui.SOFT);
         if (this.phone.typing()) {
            this.phone.editor(g, "Search or type an address", 71.0, 1, 128.0, 332.0, false);
         } else {
            this.phone.hot("address", 108.0, 72.0, 372.0, 44.0, () -> {
               this.phone.forget("web" + this.phone.page.arg());
               this.phone.focus(true);
            });
            String at = state.equals("loads") ? Words.of("Loading…") : host(this.phone.host.webAddress());
            Ui.text(g, Ui.fit(at, 0, 22.0, 332.0), 294.0, 101.0, 0, 22.0, Ui.INK, 1);
         }

         this.phone.hole(g, new Phone.Video(false, true, 0, TOP, W, H, 0));
         // The address changes without a click here.
         this.phone.wake(250);
      } else if (state.isEmpty() || state.equals("offline")) {
         boolean again = !state.isEmpty();
         this.phone.empty(g, "globe", again ? "The download did not work" : "The browser needs two free mods", again ? "Check the internet and try again." : "The phone can install them for you.");
         int s = this.phone.hot("install", 130.0, 590.0, 280.0, 60.0, () -> this.phone.click(() -> this.phone.host.web("install", "")));
         Ui.fill(g, Ui.round(130.0, 590.0, 280.0, 60.0, 30.0), s > 0 ? Ui.mix(Ui.BLUE, Color.BLACK, 0.12) : Ui.BLUE);
         Ui.text(g, Words.of("About 340 MB, one time."), 270.0, 684.0, 0, 19.0, Ui.GREY, 1);
         Ui.text(g, Words.of("Install"), 270.0, 628.0, 2, 23.0, Color.WHITE, 1);
      } else if (state.startsWith("gets")) {
         this.phone.empty(g, "globe", "Installing the browser", state.substring(4).strip() + " %");
         this.phone.wake(250);
      } else if (state.equals("restart")) {
         this.phone.empty(g, "globe", "The browser is installed", "Close Minecraft and start it again.");
      } else if (state.equals("old")) {
         this.phone.empty(g, "globe", "Your Fabric API is too old", "Update it, then try again.");
      } else if (state.equals("loader")) {
         this.phone.empty(g, "globe", "Your Fabric Loader is too old", "The browser needs 0.19.5 or newer.");
      } else if (state.equals("failed")) {
         this.phone.empty(g, "globe", "The browser does not start", "Restart Minecraft and try again.");
      } else {
         this.phone.empty(g, "globe", "The browser is getting ready", "The first time takes some minutes.");
         this.phone.wake(250);
      }

      this.phone.bar(g, Ui.INK);
   }
}
