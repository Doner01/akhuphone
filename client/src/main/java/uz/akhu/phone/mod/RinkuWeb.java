package uz.akhu.phone.mod;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import de.keksuccino.rinku.Rinku;
import de.keksuccino.rinku.RinkuBrowser;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.input.KeyEvent;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefLifeSpanHandlerAdapter;
import uz.akhu.phone.mod.ui.WebPage;

/** Chromium, as the mod Rinku brings it. Everything but the getters runs on the thread of the game. */
final class RinkuWeb implements Web {
   private static final long KEEP = 60000L;
   private final Minecraft game;
   /** Where the player left off, by the address of the app. */
   private final Map<String, String> last = new HashMap<>();
   private RinkuBrowser browser;
   private String app = "";
   private boolean asked;
   private boolean handles;
   private boolean shown;
   private long seen;
   private boolean started;
   private boolean drawn;
   private volatile String state = "wait";
   private volatile String address = "";

   RinkuWeb(Minecraft game) {
      this.game = game;
   }

   @Override
   public String state() {
      return this.state;
   }

   @Override
   public String address() {
      return this.address;
   }

   @Override
   public void open(String url) {
      this.close();
      this.app = url;
      this.seen = System.currentTimeMillis();
      if (Rinku.isInitialized()) {
         this.create();
      } else if (!this.asked) {
         // The first time Rinku downloads Chromium, which takes a while.
         this.asked = true;
         Rinku.scheduleForInit(good -> this.game.execute(() -> {
            if (!good) {
               this.state = "failed";
            } else if (!this.app.isEmpty() && this.browser == null) {
               this.create();
            }
         }));
      }
   }

   private void create() {
      if (!this.handles) {
         this.handles = true;
         // A link that wants a new window opens right here.
         Rinku.getClient().getHandle().addLifeSpanHandler(new CefLifeSpanHandlerAdapter() {
            @Override
            public boolean onBeforePopup(CefBrowser from, CefFrame frame, String url, String name) {
               RinkuWeb.this.game.execute(() -> {
                  if (from == RinkuWeb.this.browser && WebPage.safe(url)) {
                     RinkuWeb.this.browser.loadURL(url);
                  }
               });
               return from == RinkuWeb.this.browser;
            }
         });
      }

      try {
         this.browser = Rinku.createBrowser(this.last.getOrDefault(this.app, this.app), false, WebPage.W, WebPage.H);
         this.browser.resize(WebPage.W, WebPage.H);
         this.shown = false;
      } catch (RuntimeException | LinkageError e) {
         AkhuPhoneMod.LOG.warn("The browser does not start", e);
         this.state = "failed";
      }
   }

   @Override
   public void load(String url) {
      if (this.browser != null && WebPage.safe(url)) {
         this.browser.loadURL(url);
      }
   }

   @Override
   public void back() {
      if (this.browser != null) {
         this.browser.goBack();
      }
   }

   @Override
   public void reload() {
      if (this.browser != null) {
         this.browser.reload();
      }
   }

   @Override
   public void close() {
      this.stop();
      this.app = "";
   }

   private void stop() {
      if (this.browser != null) {
         this.browser.close();
         this.browser = null;
         this.state = "wait";
         this.address = "";
      }
   }

   @Override
   public void tick(boolean shown) {
      if (!this.started && Rinku.isInitialized()) {
         this.started = true;
         BrowserEngine.works(this.game.gameDirectory.toPath(), false);
      }

      long now = System.currentTimeMillis();
      if (shown) {
         this.seen = now;
      }

      if (this.browser == null) {
         if (shown && !this.app.isEmpty() && Rinku.isInitialized() && !this.state.equals("failed")) {
            this.create();
         }

         return;
      }

      if (shown != this.shown) {
         this.shown = shown;
         this.browser.setAudioMuted(!shown);
         this.browser.setFocus(shown);
      }

      String at = this.browser.getURL();
      if (at != null && WebPage.safe(at)) {
         this.address = at;
         this.last.put(this.app, at);
      }

      if (!this.drawn && this.browser.isTextureReady()) {
         this.drawn = true;
         BrowserEngine.works(this.game.gameDirectory.toPath(), true);
      }

      this.state = !this.browser.isTextureReady() ? "wait" : (this.browser.isLoading() ? "loads" : "on");
      if (now - this.seen > KEEP) {
         this.stop();
      }
   }

   @Override
   public TextureSetup view() {
      if (this.browser == null || !this.browser.isTextureReady()) {
         return null;
      }

      GpuTextureView view = this.game.getTextureManager().getTexture(this.browser.getTextureIdentifier()).getTextureView();
      return view == null ? null : TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, false));
   }

   @Override
   public void move(int x, int y) {
      if (this.browser != null) {
         this.browser.sendMouseMove(x, y);
      }
   }

   @Override
   public void press(int x, int y, int button) {
      if (this.browser != null) {
         this.browser.setFocus(true);
         this.browser.sendMousePress(x, y, button);
      }
   }

   @Override
   public void release(int x, int y, int button) {
      if (this.browser != null) {
         this.browser.sendMouseRelease(x, y, button);
      }
   }

   @Override
   public void scroll(int x, int y, double notches) {
      if (this.browser != null) {
         this.browser.sendMouseWheel(x, y, notches, 0);
      }
   }

   @Override
   public void key(KeyEvent key, boolean down) {
      if (this.browser != null) {
         if (down) {
            this.browser.sendKeyPress(key);
         } else {
            this.browser.sendKeyRelease(key);
         }
      }
   }

   @Override
   public void type(String text) {
      if (this.browser != null) {
         // Chromium takes letters outside the basic plane, like most emoji, as two halves.
         for (char c : text.toCharArray()) {
            this.browser.sendKeyTyped(c, 0);
         }
      }
   }
}
