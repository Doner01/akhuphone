package uz.akhu.phone.mod;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import de.keksuccino.rinku.Rinku;
import de.keksuccino.rinku.RinkuBrowser;
import de.keksuccino.rinku.RinkuSettings;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.input.KeyEvent;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefDisplayHandler;
import org.cef.handler.CefLifeSpanHandlerAdapter;
import org.cef.handler.CefLoadHandlerAdapter;
import uz.akhu.phone.mod.ui.WebPage;

/** Chromium, as the mod Rinku brings it. Everything but the getters runs on the thread of the game. */
final class RinkuWeb implements Web {
   private static final long KEEP = 60000L;
   /** The Chromium of Rinku 3.0.7. */
   private static final String CHROME = "158";
   private static final String AGENT = "Mozilla/5.0 (%s) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/%s.0.0.0 Safari/537.36";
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
   private volatile boolean full;
   private int w = WebPage.W;
   private int h = WebPage.H;

   RinkuWeb(Minecraft game) {
      this.game = game;
      // Before Rinku starts Chromium. As "Rinku/2" it is an unknown browser, and Instagram sends it pages with half of the styles.
      RinkuSettings settings = Rinku.getSettings();
      String agent = settings.getUserAgent();
      if (agent == null || agent.isBlank() || agent.matches("Mozilla/5\\.0 \\([^)]*\\) AppleWebKit/537\\.36 \\(KHTML, like Gecko\\) Chrome/\\d+\\.0\\.0\\.0 Safari/537\\.36")) {
         settings.setUserAgent(AGENT.formatted(system(System.getProperty("os.name")), CHROME));
      }

      // Rinku lets every page read every other one. Here players are logged in, so a page must not read the Instagram of a player.
      settings.setDisableWebSecurity(false);
   }

   private static String system(String os) {
      return os.startsWith("Windows") ? "Windows NT 10.0; Win64; x64" : (os.startsWith("Mac") ? "Macintosh; Intel Mac OS X 10_15_7" : "X11; Linux x86_64");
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
         // Rinku does not pass on that a video wants the whole screen, so this stands before it and passes on the rest.
         CefDisplayHandler rinku = Rinku.getClient();
         Rinku.getClient().getHandle().removeDisplayHandler();
         Rinku.getClient().getHandle().addDisplayHandler((CefDisplayHandler)Proxy.newProxyInstance(
            RinkuWeb.class.getClassLoader(), new Class<?>[]{CefDisplayHandler.class}, (me, method, args) -> {
               if (method.getName().equals("onFullscreenModeChange") && args[0] == this.browser) {
                  this.full = (Boolean)args[1];
               }

               try {
                  return method.invoke(rinku, args);
               } catch (InvocationTargetException e) {
                  throw e.getCause();
               }
            }
         ));
         // A phone has no scroll bars.
         Rinku.getClient().addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadEnd(CefBrowser from, CefFrame frame, int status) {
               if (from == RinkuWeb.this.browser && frame.isMain()) {
                  frame.executeJavaScript(
                     "{const s=new CSSStyleSheet();s.replaceSync('::-webkit-scrollbar{display:none}');document.adoptedStyleSheets.push(s)}", "", 0
                  );
               }
            }
         });
      }

      try {
         this.browser = Rinku.createBrowser(this.last.getOrDefault(this.app, this.app), false, this.w, this.h);
         this.browser.resize(this.w, this.h);
         this.shown = false;
      } catch (RuntimeException | LinkageError e) {
         AkhuPhoneMod.LOG.warn("The browser does not start", e);
         this.state = "failed";
      }
   }

   @Override
   public void size(int w, int h) {
      if (w != this.w || h != this.h) {
         this.w = w;
         this.h = h;
         if (this.browser != null) {
            this.browser.resize(w, h);
         }
      }
   }

   @Override
   public boolean full() {
      return this.full;
   }

   @Override
   public void leaveFull() {
      if (this.browser != null) {
         this.browser.executeJavaScript("document.exitFullscreen()", "", 0);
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
         this.full = false;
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
         // A video that nobody sees would slow the game down for another minute. It goes on when the page is back.
         this.browser.executeJavaScript(shown
            ? "document.querySelectorAll('video,audio').forEach(v=>{if(v.akhu){v.akhu=0;v.play().catch(()=>{})}})"
            : "document.querySelectorAll('video,audio').forEach(v=>{if(!v.paused){v.akhu=1;v.pause()}})", "", 0);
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
