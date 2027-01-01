package uz.akhu.phone.mod;

import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.input.KeyEvent;

/** The browser on the screen of the phone. Only the class behind it knows the mod Rinku, which may be missing. */
interface Web {
   /** As in Host.webState. */
   String state();

   String address();

   /** Opens a page, or the last one that was open under this name. */
   void open(String url);

   /** How much room the page has. It changes when the phone turns. */
   void size(int w, int h);

   /** Whether a video has the whole screen. */
   boolean full();

   void leaveFull();

   void load(String url);

   void back();

   void reload();

   void close();

   /** Called all the time. Off the screen the browser is silent, and after a minute it is gone. */
   void tick(boolean shown);

   TextureSetup view();

   void move(int x, int y);

   void press(int x, int y, int button);

   void release(int x, int y, int button);

   void scroll(int x, int y, double notches);

   void key(KeyEvent key, boolean down);

   void type(String text);
}
