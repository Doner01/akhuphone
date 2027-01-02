package uz.akhu.phone.mod;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import uz.akhu.phone.mod.ui.Phone;

/** The open phone: mouse and keys, and walking around with it. */
final class PhoneScreen extends GuiScreen {
   private final Minecraft game = Minecraft.getMinecraft();
   private final App app;
   private final Glass glass;
   private final KeyBinding key;
   private final KeyBinding side;
   private final GuiScreen parent;
   private final KeyBinding[] walk;
   private final IKeyConflictContext[] before;
   private boolean there;
   private boolean walkLocked;
   private boolean rightHeld;
   private boolean looking;
   private boolean writing;
   private long typedAt;
   /** The key of the phone, as long as the press that opened the phone or took a call goes on. */
   private int held;

   PhoneScreen(App app, Glass glass, KeyBinding key, KeyBinding side, GuiScreen parent) {
      this.app = app;
      this.glass = glass;
      this.key = key;
      this.side = side;
      this.parent = parent;
      GameSettings s = this.game.gameSettings;
      this.walk = new KeyBinding[]{s.keyBindForward, s.keyBindBack, s.keyBindLeft, s.keyBindRight, s.keyBindJump, s.keyBindSneak, s.keyBindSprint};
      this.before = new IKeyConflictContext[this.walk.length];
   }

   boolean walking() {
      return (this.walkLocked || this.rightHeld) && this.game.player != null;
   }

   private boolean typing() {
      return !this.walking() && this.app.typing();
   }

   @Override
   public void initGui() {
      Keyboard.enableRepeatEvents(true);
      // A new size of the window comes here too.
      if (!this.there) {
         this.there = true;
         this.app.show(true);
         this.held = down(this.key.getKeyCode()) ? this.key.getKeyCode() : 0;
         for (int i = 0; i < this.walk.length; i++) {
            this.before[i] = this.walk[i].getKeyConflictContext();
            this.walk[i].setKeyConflictContext(KeyConflictContext.UNIVERSAL);
         }
      }
   }

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
      if (this.there) {
         this.there = false;
         this.walkLocked = false;
         this.rightHeld = false;
         this.writing = false;
         this.look(false);
         this.stand();
         for (int i = 0; i < this.walk.length; i++) {
            this.walk[i].setKeyConflictContext(this.before[i]);
         }

         this.app.show(false);
      }
   }

   private static boolean down(int key) {
      return key > 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key);
   }

   private boolean held() {
      if (this.held != 0 && !down(this.held)) {
         this.held = 0;
      }

      return this.held != 0;
   }

   @Override
   public boolean doesGuiPauseGame() {
      return false;
   }

   private void leave() {
      this.game.displayGuiScreen(this.parent);
      if (this.game.currentScreen == null) {
         this.game.setIngameFocus();
      }
   }

   @Override
   public void drawScreen(int x, int y, float time) {
      if (this.game.world == null) {
         this.drawDefaultBackground();
      }

      this.sync();
   }

   private void sync() {
      this.look(this.walking());
      boolean now = this.typing();
      if (now && !this.writing) {
         this.stand();
      }

      this.writing = now;
   }

   private void look(boolean yes) {
      if (yes != this.looking) {
         this.looking = yes;
         Mouse.setGrabbed(yes);
         if (yes) {
            Mouse.getDX();
            Mouse.getDY();
            this.app.input(phone -> phone.hover(-1, -1));
         }
      }
   }

   /** Before the world is drawn, so that the view turns in this frame and not in the next one. */
   void look() {
      if (this.looking && this.game.player != null) {
         int dx = Mouse.getDX();
         int dy = Mouse.getDY();
         float much = this.game.gameSettings.mouseSensitivity * 0.6F + 0.2F;
         much = much * much * much * 8.0F;
         this.game.player.turn(dx * much, dy * much * (this.game.gameSettings.invertMouse ? -1 : 1));
      }
   }

   private void stand() {
      for (KeyBinding key : this.walk) {
         KeyBinding.setKeyBindState(key.getKeyCode(), false);
      }
   }

   private boolean movement(int code, boolean down) {
      if (down && this.typing()) {
         return false;
      }

      for (KeyBinding key : this.walk) {
         if (key.getKeyCode() == code && code != 0) {
            KeyBinding.setKeyBindState(code, down);
            return true;
         }
      }

      return false;
   }

   @Override
   public void handleMouseInput() throws IOException {
      int x = Mouse.getEventX();
      int y = this.game.displayHeight - Mouse.getEventY() - 1;
      int button = Mouse.getEventButton();
      boolean down = Mouse.getEventButtonState();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.app.input(phone -> phone.scroll(Math.clamp(wheel / 120.0, -5.0, 5.0)));
      }

      if (button == 1) {
         this.rightHeld = down;
         this.sync();
      } else if (!this.walking() && button <= 0) {
         int[] at = this.glass.point(x, y);
         if (button == -1) {
            if (Mouse.isButtonDown(0)) {
               this.app.input(phone -> phone.drag(at[0], at[1]));
            } else {
               boolean in = at[0] >= 0 && at[1] >= 0 && at[0] < 540 && at[1] < 960;
               this.app.hover(in ? at[0] : -1, in ? at[1] : -1);
            }
         } else if (down) {
            int[] banner = this.glass.bannerPoint(x, y);
            if (banner != null) {
               this.app.input(phone -> phone.bannerPress(banner[0], banner[1]));
            } else {
               this.app.input(phone -> phone.press(at[0], at[1]));
            }
         } else {
            this.app.input(phone -> phone.release(at[0], at[1]));
         }
      }
   }

   @Override
   public void handleKeyboardInput() throws IOException {
      int code = Keyboard.getEventKey();
      char letter = Keyboard.getEventCharacter();
      if (!Keyboard.getEventKeyState() && code != 0) {
         this.up(code);
         return;
      }

      if (code != 0) {
         this.press(code, Keyboard.isRepeatEvent());
      }

      if (this.game.currentScreen == this && letter >= ' ' && letter != 127 && !this.walking() && !this.held() && (this.typing() || this.app.counts())) {
         if (this.typing()) {
            this.typedAt = System.currentTimeMillis();
         }

         String text = String.valueOf(letter);
         this.app.input(phone -> phone.type(text));
      }

      this.game.dispatchKeypresses();
   }

   /** The keys of a game: arrows, W A S D, Space and Enter. */
   private static Phone.Key play(int code) {
      return switch (code) {
         case Keyboard.KEY_RIGHT, Keyboard.KEY_D -> Phone.Key.RIGHT;
         case Keyboard.KEY_LEFT, Keyboard.KEY_A -> Phone.Key.LEFT;
         case Keyboard.KEY_DOWN, Keyboard.KEY_S -> Phone.Key.DOWN;
         case Keyboard.KEY_UP, Keyboard.KEY_W -> Phone.Key.UP;
         case Keyboard.KEY_SPACE -> Phone.Key.SPACE;
         case Keyboard.KEY_RETURN -> Phone.Key.ENTER;
         default -> null;
      };
   }

   private void press(int code, boolean again) {
      boolean mine = code == this.key.getKeyCode();
      if (!mine && System.currentTimeMillis() - this.typedAt <= 1000L) {
         // The page of the call covers the text, but the player is still writing.
         this.typedAt = System.currentTimeMillis();
      }

      if (code == Keyboard.KEY_TAB) {
         if (!again) {
            this.walkLocked = !this.walkLocked;
            this.sync();
         }
      } else if (mine && this.held()) {
         return;
      } else if (mine && this.app.ringing()) {
         // Who was writing when the call came did not mean to answer, or to close the phone, with a letter of the message.
         if (System.currentTimeMillis() - this.typedAt > 1000L) {
            this.held = code;
            this.app.run(this.app::answer);
         }
      } else if (!this.walking() && this.app.plays() && play(code) != null) {
         Phone.Key steer = play(code);
         this.app.input(phone -> phone.key(steer));
      } else if (this.movement(code, true)) {
         return;
      } else if (code == this.side.getKeyCode() && !mine && !this.typing()) {
         if (!again) {
            boolean walks = this.walking();
            this.app.run(() -> this.app.set("place", Glass.next(this.app.get("place", "middle"), walks)));
         }
      } else if (code == Keyboard.KEY_ESCAPE || mine && !this.typing()) {
         this.leave();
      } else if (this.walking()) {
         return;
      } else if (code == Keyboard.KEY_V && isCtrlKeyDown()) {
         String text = getClipboardString();
         this.app.input(phone -> phone.type(text));
      } else if (code == Keyboard.KEY_R && !this.typing()) {
         this.app.input(Phone::rotate);
      } else {
         Phone.Key to = switch (code) {
            case Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> Phone.Key.ENTER;
            case Keyboard.KEY_BACK -> Phone.Key.BACKSPACE;
            case Keyboard.KEY_HOME -> Phone.Key.HOME;
            case Keyboard.KEY_DELETE -> Phone.Key.DELETE;
            case Keyboard.KEY_END -> Phone.Key.END;
            case Keyboard.KEY_RIGHT -> Phone.Key.RIGHT;
            case Keyboard.KEY_LEFT -> Phone.Key.LEFT;
            case Keyboard.KEY_DOWN -> Phone.Key.DOWN;
            case Keyboard.KEY_UP -> Phone.Key.UP;
            case Keyboard.KEY_SPACE -> Phone.Key.SPACE;
            default -> null;
         };
         if (to != null) {
            this.app.input(phone -> phone.key(to));
         }
      }
   }

   private void up(int code) {
      Phone.Key steer = play(code);
      if (steer != null) {
         this.app.input(phone -> phone.lift(steer));
      }

      this.movement(code, false);
   }
}
