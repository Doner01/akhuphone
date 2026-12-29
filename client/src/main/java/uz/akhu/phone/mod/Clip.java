package uz.akhu.phone.mod;

import java.awt.image.BufferedImage;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A short recording: pictures, a voice, or both, each piece with its time. */
final class Clip {
   /** 220 parts of 28000 bytes. The server has the same limit. */
   static final int PARTS = 220;
   static final int BIGGEST = PARTS * 28000;
   private static final byte[] START = "AKC1".getBytes(StandardCharsets.US_ASCII);

   record Piece(boolean voice, int time, byte[] data) {
   }

   final int length;
   final List<Piece> pieces;

   private Clip(int length, List<Piece> pieces) {
      this.length = length;
      this.pieces = pieces;
   }

   boolean video() {
      return this.pieces.stream().anyMatch(piece -> !piece.voice());
   }

   BufferedImage first() {
      return this.pieces.stream().filter(piece -> !piece.voice()).findFirst().map(piece -> Pictures.read(piece.data())).orElse(null);
   }

   static byte[] pack(int length, List<Piece> pieces) {
      ByteBuffer out = ByteBuffer.allocate(8 + pieces.stream().mapToInt(piece -> 9 + piece.data().length).sum());
      out.put(START).putInt(length);
      for (Piece piece : pieces) {
         out.put((byte)(piece.voice() ? 1 : 0)).putInt(piece.time()).putInt(piece.data().length).put(piece.data());
      }

      return out.array();
   }

   /** Reads what somebody sent. Anything strange gives null. */
   static Clip read(byte[] data) {
      if (data.length < 8 || data.length > BIGGEST || !Arrays.equals(data, 0, 4, START, 0, 4)) {
         return null;
      }

      try {
         ByteBuffer in = ByteBuffer.wrap(data, 4, data.length - 4);
         int length = in.getInt();
         List<Piece> pieces = new ArrayList<>();
         int last = 0;
         while (in.hasRemaining()) {
            boolean voice = in.get() == 1;
            int time = in.getInt();
            int size = in.getInt();
            if (size < 1 || size > in.remaining() || time < last || time > length || voice && size > Codec.BIGGEST) {
               return null;
            }

            byte[] piece = new byte[size];
            in.get(piece);
            pieces.add(new Piece(voice, time, piece));
            last = time;
         }

         return length < 1 || length > 120000 || pieces.isEmpty() ? null : new Clip(length, pieces);
      } catch (BufferUnderflowException e) {
         return null;
      }
   }
}
