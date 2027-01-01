package uz.akhu.phone.mod;

import io.github.jaredmdobson.concentus.OpusException;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

final class Voice {
   private static final int PATIENCE = 3000;
   private final Voice.Opener<Voice.Mic> mics;
   private final Voice.Opener<Voice.Speaker> speakers;
   private final Executor game;
   private final Consumer<byte[]> send;
   private final Consumer<String> say;
   private final Object micDevice = new Object();
   private final Object speakerDevice = new Object();
   private final Jitter jitter = new Jitter();
   private final Object sending = new Object();
   private volatile Thread mic;
   private volatile Thread speaker;
   private volatile boolean open;
   private volatile long heard;
   private boolean speakerBroken;
   private volatile double gain = 1.0;
   private volatile double gate = 0.5;
   private volatile boolean clean = true;
   private volatile double level = -1.0;

   Voice(Voice.Opener<Voice.Mic> mics, Voice.Opener<Voice.Speaker> speakers, Executor game, Consumer<byte[]> send, Consumer<String> say) {
      this.mics = mics;
      this.speakers = speakers;
      this.game = game;
      this.send = send;
      this.say = say;
   }

   boolean open() {
      return this.open || this.mic != null;
   }

   /** How loud the microphone is, how loud a voice must be to be sent, and whether noise is taken out. */
   void tune(double gain, double gate, boolean clean) {
      this.gain = gain;
      this.gate = gate;
      this.clean = clean;
   }

   /** What the microphone hears now, as with the gate, or -1 while it is closed. */
   double level() {
      return this.level;
   }

   void mic(boolean on) {
      if (!on) {
         synchronized (this.sending) {
            this.mic = null;
         }
      } else if (this.mic == null) {
         this.mic = thread("AkhuPhone microphone", this::record);
         this.mic.start();
      }
   }

   void hear(byte[] frame) {
      if (frame.length != 0 && frame.length <= 500 && !this.speakerBroken) {
         this.heard = System.currentTimeMillis();
         this.jitter.add(frame, this.heard);
         if (this.speaker == null) {
            this.speaker = thread("AkhuPhone speaker", this::play);
            this.speaker.start();
         }
      }
   }

   /** The next sound opens the speaker that was chosen now. */
   void newSpeaker() {
      this.speaker = null;
      this.speakerBroken = false;
   }

   /** A new call may try the speaker again. */
   void retry() {
      this.speakerBroken = false;
   }

   void stop() {
      this.mic(false);
      this.speaker = null;
      this.speakerBroken = false;
      this.jitter.clear();
   }

   void quit() {
      Thread[] last = new Thread[]{this.mic, this.speaker};
      this.stop();

      try {
         for (Thread t : last) {
            if (t != null) {
               t.join(1000L);
            }
         }
      } catch (InterruptedException var6) {
         Thread.currentThread().interrupt();
      }
   }

   private static Thread thread(String name, Runnable work) {
      Thread t = new Thread(work, name);
      t.setDaemon(true);
      return t;
   }

   private void record() {
      Thread me = Thread.currentThread();
      String problem = null;
      synchronized (this.micDevice) {
         if (this.mic != me) {
            return;
         }

         this.open = true;

         try (Voice.Mic device = this.mics.open()) {
            Codec.Out codec = new Codec.Out();
            Codec.Gate gate = new Codec.Gate();
            Clean cleaner = new Clean();
            short[] frame = new short[Codec.FRAME];
            // The moment before a voice is loud enough, or words would lose their first letter.
            short[] before = new short[Codec.FRAME];
            boolean was = true;
            long last = System.currentTimeMillis();

            while (this.mic == me) {
               if (device.read(frame)) {
                  last = System.currentTimeMillis();
                  if (this.clean) {
                     cleaner.clean(frame);
                  }

                  Codec.louder(frame, this.gain);
                  this.level = Codec.heard(frame);
                  boolean loud = gate.open(this.level, this.gate);
                  if (loud && !was) {
                     this.send(me, codec.encode(before));
                  }

                  if (loud) {
                     this.send(me, codec.encode(frame));
                  }

                  was = loud;
                  System.arraycopy(frame, 0, before, 0, frame.length);
               } else {
                  if (System.currentTimeMillis() - last > 3000L) {
                     throw new IOException("The microphone gives no sound.");
                  }

                  Thread.sleep(2L);
               }
            }
         } catch (IOException var26) {
            problem = var26.getMessage();
         } catch (RuntimeException | LinkageError | OpusException var27) {
            AkhuPhoneMod.LOG.warn("Microphone", var27);
            problem = "The microphone does not work.";
         } catch (InterruptedException var28) {
            me.interrupt();
         } finally {
            this.level = -1.0;
            this.open = false;
         }
      }

      String text = problem;
      this.game.execute(() -> {
         if (this.mic == me) {
            this.mic = null;
            if (text != null) {
               this.say.accept(text + " You can still hear the other one.");
            }
         }
      });
   }

   private void send(Thread me, byte[] packet) {
      synchronized (this.sending) {
         if (this.mic == me) {
            this.send.accept(packet);
         }
      }
   }

   private void play() {
      Thread me = Thread.currentThread();
      String problem = null;
      synchronized (this.speakerDevice) {
         if (this.speaker != me) {
            return;
         }

         try (Voice.Speaker device = this.speakers.open()) {
            Codec.In codec = new Codec.In();

            while (this.speaker == me && System.currentTimeMillis() - this.heard < 3000L) {
               byte[] packet = device.ready() ? this.jitter.take(System.currentTimeMillis()) : null;
               if (packet != null) {
                  short[] sound = codec.decode(packet);
                  if (sound != null) {
                     device.play(sound);
                  }
               } else {
                  if (device.dry() && this.jitter.size() == 0) {
                     this.jitter.dry();
                  }

                  Thread.sleep(2L);
               }
            }
         } catch (IOException var11) {
            problem = var11.getMessage();
         } catch (LinkageError | RuntimeException var12) {
            AkhuPhoneMod.LOG.warn("Speaker", var12);
            problem = "The voice cannot be played.";
         } catch (InterruptedException var13) {
            me.interrupt();
         }
      }

      String text = problem;
      this.game.execute(() -> {
         if (this.speaker == me) {
            this.speaker = null;
            if (text != null) {
               this.speakerBroken = true;
               this.say.accept(text);
            }
         }
      });
   }

   interface Mic extends AutoCloseable {
      boolean read(short[] var1) throws IOException;

      @Override
      void close();
   }

   interface Opener<T> {
      T open() throws IOException;
   }

   interface Speaker extends AutoCloseable {
      boolean ready();

      void play(short[] var1);

      boolean dry();

      @Override
      void close();
   }
}
