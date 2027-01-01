package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

final class Webcam {
   private static final int PATIENCE = 6000;
   private final Webcam.Opener opener;
   private final Executor game;
   private final Consumer<BufferedImage> film;
   private final Consumer<String> say;
   private final Object device = new Object();
   private Webcam.Session session;
   private volatile boolean open;
   private volatile boolean wide;
   private volatile boolean slow;
   private volatile BufferedImage preview;

   Webcam(Webcam.Opener opener, Executor game, Consumer<BufferedImage> film, Consumer<String> say) {
      this.opener = opener;
      this.game = game;
      this.film = film;
      this.say = say;
   }

   boolean open() {
      return this.open;
   }

   boolean on() {
      return this.session != null;
   }

   BufferedImage preview() {
      return this.preview;
   }

   void wide(boolean yes) {
      this.wide = yes;
   }

   /** A call sends 30 pictures a second, so more would be for nothing. */
   void slow(boolean yes) {
      this.slow = yes;
   }

   void start() {
      if (this.session == null) {
         this.session = new Webcam.Session();
         this.session.start();
      }
   }

   void stop() {
      if (this.session != null) {
         this.session.running = false;
         this.session.interrupt();
         this.session = null;
      }
   }

   void quit() {
      Webcam.Session last = this.session;
      this.stop();
      if (last != null) {
         try {
            last.join(2000L);
         } catch (InterruptedException var3) {
            Thread.currentThread().interrupt();
         }
      }
   }

   record Frame(int width, int height, byte[] rgb) {
   }

   interface Opener {
      Webcam.Source open() throws IOException;
   }

   private final class Session extends Thread {
      private volatile boolean running;

      Session() {
         Objects.requireNonNull(Webcam.this);
         super("AkhuPhone webcam");
         this.running = true;
         this.setDaemon(true);
         this.setPriority(4);
      }

      @Override
      public void run() {
         String problem = null;
         synchronized (Webcam.this.device) {
            if (!this.running) {
               return;
            }

            Webcam.this.open = true;

            try (Webcam.Source camera = Webcam.this.opener.open()) {
               this.film(camera);
            } catch (IOException var16) {
               problem = var16.getMessage();
            } catch (LinkageError | RuntimeException var17) {
               AkhuPhoneMod.LOG.warn("The webcam does not work", var17);
               problem = "The webcam does not work on this computer.";
            } finally {
               Webcam.this.preview = null;
               Webcam.this.open = false;
            }
         }

         if (problem != null && this.running) {
            String text = problem;
            Webcam.this.game.execute(() -> {
               if (Webcam.this.session == this) {
                  Webcam.this.stop();
                  Webcam.this.say.accept(text);
               }
            });
         }
      }

      private void film(Webcam.Source camera) throws IOException {
         long good = System.currentTimeMillis();
         long sent = 0L;
         long shown = 0L;

         while (this.running) {
            long now = System.currentTimeMillis();
            boolean want = now - sent >= (Webcam.this.slow ? 28L : 12L);
            Webcam.Frame frame = camera.next(want);
            if (frame != null && want) {
               sent = now;
               BufferedImage image = Pictures.phone(frame.rgb, frame.width, frame.height, Webcam.this.wide);
               if (!Pictures.empty(image)) {
                  good = now;
                  // The small one beside the chat does not have to be as smooth.
                  if (now - shown >= 66L) {
                     shown = now;
                     Webcam.this.preview = image.getWidth() > image.getHeight() ? Pictures.scale(image, 160, 90) : Pictures.scale(image, 90, 160);
                  }

                  if (this.running) {
                     Webcam.this.film.accept(image);
                  }
               }
            }

            if (now - good > 6000L) {
               throw new IOException("The webcam gives no picture. Maybe another program uses it, or its cover is closed.");
            }

            try {
               Thread.sleep(2L);
            } catch (InterruptedException var11) {
            }
         }
      }
   }

   interface Source extends AutoCloseable {
      Webcam.Frame next(boolean var1) throws IOException;

      @Override
      void close();
   }
}
