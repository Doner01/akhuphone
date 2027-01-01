package uz.akhu.phone.mod.ui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** The browser: an address, and below it a hole in the screen where the page shows through. */
public final class WebPage {
   static final String START = "https://www.google.com/";
   static final String INSTAGRAM = "https://www.instagram.com/";
   private static final int TOP = 126;
   /** The bar above the page while the phone lies on its side. */
   private static final int LOW = 52;
   public static final int W = 540;
   public static final int H = 794;
   private static final Color NONE = new Color(0, 0, 0, 0);
   private final Phone phone;
   private boolean full;
   /** How the phone was before the video took the whole screen. */
   private boolean lay;

   WebPage(Phone phone) {
      this.phone = phone;
   }

   /** Only pages of the web, and nothing from the disk of the player. */
   public static boolean safe(String url) {
      String low = url.toLowerCase(Locale.ROOT);
      return low.startsWith("https://") || low.startsWith("http://");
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
      this.full = false;
      this.phone.lie(false);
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
      if (this.full != (this.ready() && this.phone.host.webFull())) {
         // A video on the whole screen turns the phone, and it turns back afterwards.
         this.full = !this.full;
         this.lay = this.full ? this.phone.wide() : this.lay;
         this.phone.lie(this.full || this.lay);
         this.phone.wake(16);
      }

      if (this.phone.wide()) {
         this.wide(g, state);
         return;
      }

      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      this.phone.status(g, Ui.INK);
      this.phone.button(g, "back", "close", 34.0, 94.0, 19.0, NONE, Ui.INK, this.phone::back);
      if (this.ready()) {
         this.tools(g, state, 540.0, 94.0);
         this.phone.hole(g, new Phone.Video(false, true, false, 0, TOP, W, H, 0));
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

   private void tools(Graphics2D g, String state, double w, double y) {
      this.phone.button(g, "webback", "back", 76.0, y, 19.0, NONE, Ui.BLUE, () -> this.phone.host.web("back", ""));
      this.phone.button(g, "rotate", "rotate", w - 70.0, y, 19.0, NONE, Ui.BLUE, this.phone::rotate);
      this.phone.button(g, "reload", "reload", w - 30.0, y, 19.0, NONE, Ui.BLUE, () -> this.phone.host.web("reload", ""));
      double room = w - 200.0;
      Ui.fill(g, Ui.round(102.0, y - 22.0, room, 44.0, 22.0), Ui.SOFT);
      if (this.phone.typing()) {
         this.phone.editor(g, "Search or type an address", y - 23.0, 1, 122.0, room - 40.0, false);
      } else {
         this.phone.hot("address", 102.0, y - 22.0, room, 44.0, () -> {
            this.phone.forget("web" + this.phone.page.arg());
            this.phone.focus(true);
         });
         String at = state.equals("loads") ? Words.of("Loading…") : host(this.phone.host.webAddress());
         Ui.text(g, Ui.fit(at, 0, 22.0, room - 40.0), 102.0 + room / 2.0, y + 7.0, 0, 22.0, Ui.INK, 1);
      }
   }

   /** The phone lies on its side: a low bar, and nothing at all around a video on the whole screen. */
   private void wide(Graphics2D g, String state) {
      int top = this.full ? 0 : LOW;
      if (!this.full) {
         AffineTransform old = g.getTransform();
         g.translate(540.0, 0.0);
         g.rotate(Math.PI / 2.0);
         Ui.fill(g, new Rectangle(0, 0, 960, LOW), Color.WHITE);
         this.phone.button(g, "back", "close", 34.0, 26.0, 19.0, NONE, Ui.INK, this.phone::back);
         this.tools(g, state, 960.0, 26.0);
         g.setTransform(old);
      }

      this.phone.hole(g, new Phone.Video(false, true, true, 0, 0, 540 - top, 960, 0));
      this.phone.wake(250);
   }
}
