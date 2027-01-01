package uz.akhu.phone.mod;

import java.io.IOException;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLCamera;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDL_CameraSpec;
import org.lwjgl.sdl.SDL_Surface;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class SdlCamera implements Webcam.Source {
   private long camera;
   /** Kept for the next picture, because 6 MB for each one keep the garbage collector busy. */
   private byte[] rgb = new byte[0];

   private SdlCamera(long camera) {
      this.camera = camera;
   }

   static SdlCamera open(String name) throws IOException {
      if (System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("mac")) {
         throw new IOException("The webcam does not work on a Mac.");
      } else {
         start();

         try {
            for (int id : ids()) {
               String found = String.valueOf(SDLCamera.SDL_GetCameraName(id));
               if (found.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))) {
                  return new SdlCamera(open(id));
               }
            }

            throw new IOException(name.isEmpty() ? "No webcam found." : "No webcam with the name \"" + name + "\" found.");
         } catch (RuntimeException | IOException var4) {
            SDLInit.SDL_QuitSubSystem(65536);
            throw var4;
         }
      }
   }

   private static void start() throws IOException {
      if (!SDLInit.SDL_InitSubSystem(65536)) {
         AkhuPhoneMod.LOG.warn("SDL camera: {}", SDLError.SDL_GetError());
         throw new IOException("The webcam does not work on this computer.");
      }
   }

   private static List<Integer> ids() {
      List<Integer> ids = new ArrayList<>();
      IntBuffer found = SDLCamera.SDL_GetCameras();
      if (found != null) {
         for (int i = 0; i < found.remaining(); i++) {
            ids.add(found.get(i));
         }

         SDLStdinc.SDL_free(found);
      }

      return ids;
   }

   private static long open(int id) throws IOException {
      MemoryStack stack = MemoryStack.stackPush();

      long var6;
      try {
         SDL_CameraSpec want = SDL_CameraSpec.calloc(stack);
         PointerBuffer formats = SDLCamera.SDL_GetCameraSupportedFormats(id);
         if (formats != null) {
            List<SDL_CameraSpec> all = new ArrayList<>();

            for (int i = 0; i < formats.remaining(); i++) {
               all.add(SDL_CameraSpec.create(formats.get(i)));
            }

            all.stream()
               .filter(s -> s.height() >= 240 && s.width() >= 160 && s.framerate_numerator() >= 5 * s.framerate_denominator())
               .min(
                  Comparator.<SDL_CameraSpec>comparingInt(s -> worse(s.width(), s.height(), s.framerate_numerator() / Math.max(1, s.framerate_denominator())))
                     .thenComparingInt(s -> s.format() == 1196444237 ? 1 : 0)
               )
               .ifPresent(
                  s -> want.colorspace(301991328)
                     .width(s.width())
                     .height(s.height())
                     .framerate_numerator(s.framerate_numerator())
                     .framerate_denominator(s.framerate_denominator())
               );
            SDLStdinc.SDL_free(formats);
         }

         if (want.width() == 0) {
            want.colorspace(301991328).width(1920).height(1080).framerate_numerator(30).framerate_denominator(1);
         }

         want.format(386930691);
         long camera = SDLCamera.SDL_OpenCamera(id, want);
         if (camera == 0L) {
            AkhuPhoneMod.LOG.warn("SDL camera: {}", SDLError.SDL_GetError());
            throw new IOException("The webcam cannot be opened. Maybe another program uses it, or Windows does not allow it (Settings, Privacy, Camera).");
         }

         var6 = camera;
      } catch (Throwable var9) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var8) {
               var9.addSuppressed(var8);
            }
         }

         throw var9;
      }

      if (stack != null) {
         stack.close();
      }

      return var6;
   }

   /** How far a format is from 1920 x 1080 with 60 pictures a second; less is better. Smooth comes first, then sharp, then smoother. */
   static int worse(int width, int height, int rate) {
      int slow = Math.max(0, 24 - rate) * 20_000_000;
      int far = Math.abs(width * height - 1920 * 1080);
      return slow + far * 2 + (60 - Math.min(60, rate));
   }

   @Override
   public Webcam.Frame next(boolean want) {
      SDL_Surface picture = SDLCamera.SDL_AcquireCameraFrame(this.camera, null);
      if (picture == null) {
         return null;
      } else {
         Webcam.Frame var13;
         try {
            if (!want || picture.format() != 386930691) {
               return null;
            }

            int w = picture.w();
            int h = picture.h();
            if (this.rgb.length != w * h * 3) {
               this.rgb = new byte[w * h * 3];
            }

            byte[] rgb = this.rgb;
            long pixels = MemoryUtil.memGetAddress(picture.address() + SDL_Surface.PIXELS);

            for (int y = 0; y < h; y++) {
               MemoryUtil.memByteBuffer(pixels + (long)y * picture.pitch(), w * 3).get(rgb, y * w * 3, w * 3);
            }

            var13 = new Webcam.Frame(w, h, rgb);
         } finally {
            SDLCamera.SDL_ReleaseCameraFrame(this.camera, picture);
         }

         return var13;
      }
   }

   @Override
   public void close() {
      if (this.camera != 0L) {
         SDLCamera.SDL_CloseCamera(this.camera);
         this.camera = 0L;
         SDLInit.SDL_QuitSubSystem(65536);
      }
   }

   static List<String> list() throws IOException {
      start();

      Object var7;
      try {
         List<String> names = new ArrayList<>();

         for (int id : ids()) {
            PointerBuffer formats = SDLCamera.SDL_GetCameraSupportedFormats(id);
            names.add(SDLCamera.SDL_GetCameraName(id) + " (" + (formats == null ? 0 : formats.remaining()) + " formats)");
            if (formats != null) {
               SDLStdinc.SDL_free(formats);
            }
         }

         var7 = names;
      } finally {
         SDLInit.SDL_QuitSubSystem(65536);
      }

      return (List<String>)var7;
   }
}
