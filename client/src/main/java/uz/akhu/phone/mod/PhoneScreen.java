package uz.akhu.phone.mod;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Method;
import java.nio.FloatBuffer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.system.MemoryStack;
import uz.akhu.phone.mod.ui.Phone;

final class PhoneScreen extends Screen {
   private static final int SCAN_R = 21;
   private static final int SCAN_A = 4;
   private static final int SCAN_D = 7;
   private static final int SCAN_S = 22;
   private static final int SCAN_W = 26;
   private static final int SCAN_SPACE = 44;
   private static final int SCAN_DOWN = 81;
   private static final int SCAN_UP = 82;
   private static final int SCAN_V = 25;
   private static final int SCAN_ENTER = 40;
   private static final int SCAN_ESCAPE = 41;
   private static final int SCAN_BACKSPACE = 42;
   private static final int SCAN_TAB = 43;
   private static final int SCAN_HOME = 74;
   private static final int SCAN_DELETE = 76;
   private static final int SCAN_END = 77;
   private static final int SCAN_RIGHT = 79;
   private static final int SCAN_LEFT = 80;
   private static final int SCAN_KEYPAD_ENTER = 88;
   private static final int RIGHT_BUTTON = 3;
   private final Minecraft game = Minecraft.getInstance();
   private final App app;
   private final Glass glass;
   private final KeyMapping key;
   private final KeyMapping side;
   private final Screen parent;
   private boolean walkLocked;
   private boolean rightHeld;
   private boolean looking;
   private boolean textInput;
   private boolean tabDown;
   private boolean sideDown;
   private boolean writing;
   private long window;

   PhoneScreen(App var1, Glass var2, Web web, KeyMapping var3, KeyMapping side, Screen var4) {
      super(Component.literal("Phone"));
      this.app = var1;
      this.glass = var2;
      this.key = var3;
      this.side = side;
      this.web = web;
      this.parent = var4;
   }

   boolean walking() {
      return (this.walkLocked || this.rightHeld) && this.game.player != null;
   }

   /** The browser, or null without the mod for it. */
   private final Web web;
   /** The button that was pressed on the page in the browser, or -1. */
   private int onPage = -1;

   private boolean surfs() {
      return this.web != null && !this.walking() && this.app.surfs();
   }

   private long typedAt;
   /** The key of the phone, as long as the press that opened the phone or took a call goes on. */
   private int held = -1;

   private boolean typing() {
      return !this.walking() && this.app.typing() || this.surfs();
   }

   public void added() {
      super.added();
      this.app.show(true);
      InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(this.key);
      if (bound.getType() == InputConstants.Type.KEYBOARD && bound.getValue() > 0 && InputConstants.isKeyDown(bound.getValue())) {
         this.held = bound.getValue();
      }
   }

   private boolean held() {
      if (this.held != -1 && !InputConstants.isKeyDown(this.held)) {
         this.held = -1;
      }

      return this.held != -1;
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      this.game.gui.setScreen(this.parent);
   }

   public void removed() {
      this.walkLocked = false;
      this.rightHeld = false;
      this.tabDown = false;
      this.sideDown = false;
      this.writing = false;
      this.setLooking(false);
      this.setTextInput(false);
      this.releaseMovement();
      this.app.show(false);
   }

   public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
      if (this.game.level == null) {
         super.extractBackground(var1, var2, var3, var4);
      }

      this.sync();
   }

   private void sync() {
      this.setLooking(this.walking());
      boolean var1 = this.typing();
      if (var1 && !this.writing) {
         this.releaseMovement();
      }

      this.writing = var1;
      // Without text input the game passes on no digits either.
      this.setTextInput(var1 || !this.walking() && this.app.counts());
   }

   private void setLooking(boolean var1) {
      if (var1 != this.looking) {
         try {
            if (var1) {
               this.window = SDLKeyboard.SDL_GetKeyboardFocus();
               if (this.window == 0L || !SDLMouse.SDL_SetWindowRelativeMouseMode(this.window, true)) {
                  return;
               }

               this.motion();
               this.app.input(var0 -> var0.hover(-1, -1));
            } else {
               SDLMouse.SDL_SetWindowRelativeMouseMode(this.window, false);
            }

            this.looking = var1;
         } catch (Throwable var3) {
            AkhuPhoneMod.LOG.warn("Phone: could not switch mouse look", var3);
         }
      }
   }

   private float[] motion() {
      MemoryStack var1 = MemoryStack.stackPush();

      float[] var4;
      try {
         FloatBuffer var2 = var1.mallocFloat(1);
         FloatBuffer var3 = var1.mallocFloat(1);
         SDLMouse.SDL_GetRelativeMouseState(var2, var3);
         var4 = new float[]{var2.get(0), var3.get(0)};
      } catch (Throwable var6) {
         if (var1 != null) {
            try {
               var1.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }
         }

         throw var6;
      }

      if (var1 != null) {
         var1.close();
      }

      return var4;
   }

   /** Before the world is drawn, so that the view turns in this frame and not in the next one. */
   void look() {
      if (this.looking && this.game.player != null) {
         float[] var1 = this.motion();
         if (var1[0] != 0.0F || var1[1] != 0.0F) {
            double var2 = this.sensitivity() * 0.6 + 0.2;
            double var4 = var2 * var2 * var2 * 8.0;
            this.game.player.turn(var1[0] * var4 * (this.inverted("invertMouseX") ? -1 : 1), var1[1] * var4 * (this.inverted("invertMouseY") ? -1 : 1));
         }
      }
   }

   private Object option(String var1) throws ReflectiveOperationException {
      Object var2 = this.game.options.getClass().getMethod(var1).invoke(this.game.options);
      return var2.getClass().getMethod("get").invoke(var2);
   }

   private double sensitivity() {
      try {
         return (Double)this.option("sensitivity");
      } catch (Throwable var2) {
         return 0.5;
      }
   }

   private boolean inverted(String var1) {
      try {
         return (Boolean)this.option(var1);
      } catch (Throwable var3) {
         return false;
      }
   }

   private void setTextInput(boolean var1) {
      if (var1 != this.textInput) {
         this.textInput = var1;

         try {
            for (Method var5 : Minecraft.class.getMethods()) {
               if (var5.getName().equals("onTextInputFocusChange") && var5.getParameterCount() == 2 && var5.getParameterTypes()[1] == boolean.class) {
                  var5.invoke(this.game, this, var1);
                  return;
               }
            }

            AkhuPhoneMod.LOG.warn("Phone: the game has no onTextInputFocusChange, typing will not work");
         } catch (Throwable var6) {
            AkhuPhoneMod.LOG.warn("Phone: could not switch text input", var6);
         }
      }
   }

   public void mouseMoved(double var1, double var3) {
      if (!this.walking()) {
         int[] var5 = this.glass.point(var1, var3);
         boolean var6 = var5[0] >= 0 && var5[1] >= 0 && var5[0] < 540 && var5[1] < 960;
         this.app.hover(var6 ? var5[0] : -1, var6 ? var5[1] : -1);
         int[] on = this.glass.onPage(var1, var3);
         if (this.surfs() && on[2] == 1) {
            this.web.move(on[0], on[1]);
         }
      }
   }

   public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
      if (var1.button() == 3) {
         this.rightHeld = true;
         this.sync();
         return true;
      } else if (var1.button() <= 1 && !this.walking()) {
         int[] var3 = this.glass.bannerPoint(var1.x(), var1.y());
         if (var3 != null) {
            this.app.input(var1x -> var1x.bannerPress(var3[0], var3[1]));
            return true;
         } else {
            int[] var4 = this.glass.point(var1.x(), var1.y());
            this.app.input(var1x -> var1x.press(var4[0], var4[1]));
            int[] on = this.glass.onPage(var1.x(), var1.y());
            if (this.surfs() && on[2] == 1) {
               this.onPage = var1.button();
               this.web.press(on[0], on[1], this.onPage);
            }

            return true;
         }
      } else {
         return false;
      }
   }

   public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
      if (!this.walking() && var1.button() <= 1) {
         if (this.onPage != -1) {
            int[] on = this.glass.onPage(var1.x(), var1.y());
            this.web.move(on[0], on[1]);
            return true;
         }

         int[] var6 = this.glass.point(var1.x(), var1.y());
         this.app.input(var1x -> var1x.drag(var6[0], var6[1]));
         return true;
      } else {
         return true;
      }
   }

   public boolean mouseReleased(MouseButtonEvent var1) {
      if (var1.button() == 3) {
         this.rightHeld = false;
         this.sync();
         return true;
      } else if (var1.button() > 1) {
         return false;
      } else {
         int[] var2 = this.glass.point(var1.x(), var1.y());
         this.app.input(var1x -> var1x.release(var2[0], var2[1]));
         if (this.onPage == var1.button()) {
            int[] on = this.glass.onPage(var1.x(), var1.y());
            this.web.release(on[0], on[1], this.onPage);
            this.onPage = -1;
         }

         return true;
      }
   }

   public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
      if (this.surfs()) {
         int[] on = this.glass.onPage(var1, var3);
         if (on[2] == 1) {
            this.web.scroll(on[0], on[1], var7);
         }

         return true;
      }

      this.app.input(var2 -> var2.scroll(var7));
      return true;
   }

   private KeyMapping[] movementKeys() {
      return new KeyMapping[]{
         this.game.options.keyUp,
         this.game.options.keyDown,
         this.game.options.keyLeft,
         this.game.options.keyRight,
         this.game.options.keyJump,
         this.game.options.keyShift,
         this.game.options.keySprint
      };
   }

   private boolean movement(KeyEvent var1, boolean var2) {
      if (var2 && this.typing()) {
         return false;
      } else {
         for (KeyMapping var6 : this.movementKeys()) {
            if (var6.matches(var1)) {
               var6.setDown(var2);
               return true;
            }
         }

         return false;
      }
   }

   private void releaseMovement() {
      for (KeyMapping var4 : this.movementKeys()) {
         var4.setDown(false);
      }
   }

   /** The keys of a game: arrows, W A S D, Space and Enter. */
   private static Phone.Key play(KeyEvent key) {
      return switch (key.key()) {
         case SCAN_RIGHT, SCAN_D -> Phone.Key.RIGHT;
         case SCAN_LEFT, SCAN_A -> Phone.Key.LEFT;
         case SCAN_DOWN, SCAN_S -> Phone.Key.DOWN;
         case SCAN_UP, SCAN_W -> Phone.Key.UP;
         case SCAN_SPACE -> Phone.Key.SPACE;
         case SCAN_ENTER -> Phone.Key.ENTER;
         default -> null;
      };
   }

   public boolean keyPressed(KeyEvent var1) {
      if (!this.key.matches(var1) && System.currentTimeMillis() - this.typedAt <= 1000L) {
         // The page of the call covers the text, but the player is still writing.
         this.typedAt = System.currentTimeMillis();
      }

      if (var1.key() == 43) {
         if (!this.tabDown) {
            this.tabDown = true;
            this.walkLocked = !this.walkLocked;
            this.sync();
         }

         return true;
      } else if (this.key.matches(var1) && this.held()) {
         return true;
      } else if (this.key.matches(var1) && this.app.ringing()) {
         // Who was writing when the call came did not mean to answer, or to close the phone, with a letter of the message.
         if (System.currentTimeMillis() - this.typedAt > 1000L) {
            this.held = var1.key();
            this.app.run(this.app::answer);
         }

         return true;
      } else if (!this.walking() && this.app.plays() && play(var1) != null) {
         Phone.Key steer = play(var1);
         this.app.input(phone -> phone.key(steer));
         return true;
      } else if (this.movement(var1, true)) {
         return true;
      } else if (this.side.matches(var1) && !this.key.matches(var1) && !this.typing()) {
         if (!this.sideDown) {
            this.sideDown = true;
            boolean walks = this.walking();
            this.app.run(() -> this.app.set("place", Glass.next(this.app.get("place", "middle"), walks)));
         }

         return true;
      } else if (var1.key() != 41 && (!this.key.matches(var1) || this.typing())) {
         if (this.walking()) {
            return true;
         } else if (this.surfs()) {
            this.web.key(var1, true);
            return true;
         } else if (var1.key() == 25 && var1.hasControlDownWithQuirk()) {
            String var3 = this.game.keyboardHandler.getClipboard();
            this.app.input(var1x -> var1x.type(var3));
            return true;
         } else if (var1.key() == SCAN_R && !this.typing()) {
            this.app.input(Phone::rotate);
            return true;
         } else {
            Phone.Key var2 = switch (var1.key()) {
               case 40, 88 -> Phone.Key.ENTER;
               case 42 -> Phone.Key.BACKSPACE;
               case 74 -> Phone.Key.HOME;
               case 76 -> Phone.Key.DELETE;
               case 77 -> Phone.Key.END;
               case 79 -> Phone.Key.RIGHT;
               case 80 -> Phone.Key.LEFT;
               case 81 -> Phone.Key.DOWN;
               case 82 -> Phone.Key.UP;
               case SCAN_SPACE -> Phone.Key.SPACE;
               default -> null;
            };
            if (var2 != null) {
               this.app.input(var1x -> var1x.key(var2));
            }

            return true;
         }
      } else if (var1.key() == 41 && this.surfs() && this.web.full()) {
         this.web.leaveFull();
         return true;
      } else {
         this.onClose();
         return true;
      }
   }

   public boolean keyReleased(KeyEvent var1) {
      if (this.side.matches(var1)) {
         this.sideDown = false;
      }

      if (var1.key() == 43) {
         this.tabDown = false;
         return true;
      } else {
         if (this.surfs()) {
            this.web.key(var1, false);
         }

         Phone.Key steer = play(var1);
         if (steer != null) {
            this.app.input(phone -> phone.lift(steer));
         }

         return this.movement(var1, false);
      }
   }

   public boolean charTyped(CharacterEvent var1) {
      if (this.walking() || this.held()) {
         return true;
      } else {
         if (this.typing()) {
            this.typedAt = System.currentTimeMillis();
         }

         String var2 = var1.codepointAsString();
         if (this.surfs()) {
            this.web.type(var2);
            return true;
         }

         this.app.input(var1x -> var1x.type(var2));
         return true;
      }
   }
}
