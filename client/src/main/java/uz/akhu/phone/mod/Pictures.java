package uz.akhu.phone.mod;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.jpeg.JPEGImageWriteParam;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

final class Pictures {
   private static final int BIGGEST_SIDE = 1920;

   private Pictures() {
   }

   static BufferedImage phone(byte[] rgb, int width, int height, boolean wide) {
      int toW = wide ? Shots.H : Shots.W;
      int toH = wide ? Shots.W : Shots.H;
      int w = Math.max(1, Math.min(width, height * toW / toH));
      int h = Math.max(1, Math.min(height, width * toH / toW));
      BufferedImage box = new BufferedImage(w, h, 1);
      int[] out = pixels(box);

      for (int y = 0; y < h; y++) {
         int at = ((y + (height - h) / 2) * width + (width - w) / 2) * 3;

         for (int x = 0; x < w; at += 3) {
            out[y * w + x] = (rgb[at] & 255) << 16 | (rgb[at + 1] & 255) << 8 | rgb[at + 2] & 255;
            x++;
         }
      }

      // A picture smaller than that stays as it is: making it bigger shows nothing new.
      return w <= toW && h <= toH ? box : scale(halve(box, Shots.W), toW, toH);
   }

   static int[] pixels(BufferedImage image) {
      return ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
   }

   /** Twice as big or more is halved first, so that no pixel gets lost. */
   static BufferedImage halve(BufferedImage image, int side) {
      while (Math.min(image.getWidth(), image.getHeight()) >= side * 2) {
         image = scale(image, image.getWidth() / 2, image.getHeight() / 2);
      }

      return image;
   }

   static BufferedImage scale(BufferedImage from, int w, int h) {
      BufferedImage to = new BufferedImage(w, h, 1);
      Graphics2D g = to.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.drawImage(from, 0, 0, w, h, null);
      g.dispose();
      return to;
   }

   static byte[] jpeg(BufferedImage image, float quality) throws IOException {
      return jpeg(image, quality, true);
   }

   static byte[] jpeg(BufferedImage image, float quality, boolean small) throws IOException {
      ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
      ByteArrayOutputStream out = new ByteArrayOutputStream(32768);

      try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
         ImageWriteParam how = writer.getDefaultWriteParam();
         how.setCompressionMode(2);
         how.setCompressionQuality(quality);
         if (how instanceof JPEGImageWriteParam jpeg) {
            // The same picture in fewer bytes, and every reader understands it. It only takes longer.
            jpeg.setOptimizeHuffmanTables(small);
         }

         writer.setOutput(stream);
         writer.write(null, new IIOImage(image, null, null), how);
      } finally {
         writer.dispose();
      }

      return out.toByteArray();
   }

   static byte[] jpeg(BufferedImage image, float quality, int most) throws IOException {
      while (quality > 0.05F) {
         byte[] data = jpeg(image, quality);
         if (data.length <= most) {
            return data;
         }

         quality -= 0.12F;
      }

      throw new IOException("The picture is too big");
   }

   static BufferedImage read(byte[] data) {
      if (data.length >= 4 && data[0] == -1 && data[1] == -40) {
         ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();

         Object w;
         try (MemoryCacheImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            reader.setInput(in, true, true);
            int wx = reader.getWidth(0);
            int h = reader.getHeight(0);
            return wx <= BIGGEST_SIDE && h <= BIGGEST_SIDE ? scale(reader.read(0), wx, h) : null;
         } catch (RuntimeException | IOException var13) {
            w = null;
         } finally {
            reader.dispose();
         }

         return (BufferedImage)w;
      } else {
         return null;
      }
   }

   static boolean empty(BufferedImage image) {
      int[] pixels = pixels(image);

      for (int p : pixels) {
         if (p != pixels[0]) {
            return false;
         }
      }

      return true;
   }
}
