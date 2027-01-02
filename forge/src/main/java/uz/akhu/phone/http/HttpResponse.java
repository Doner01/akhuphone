package uz.akhu.phone.http;

import java.util.function.Function;

public final class HttpResponse<T> {
   private final int code;
   private final T body;

   HttpResponse(int code, T body) {
      this.code = code;
      this.body = body;
   }

   public int statusCode() {
      return this.code;
   }

   public T body() {
      return this.body;
   }

   public static final class Body<T> {
      private final Function<byte[], T> how;
      private final long limit;

      Body(Function<byte[], T> how, long limit) {
         this.how = how;
         this.limit = limit;
      }

      T make(byte[] data) {
         return this.how.apply(data);
      }

      long limit() {
         return this.limit;
      }
   }

   public static final class BodyHandlers {
      private BodyHandlers() {
      }

      public static Body<byte[]> ofByteArray() {
         return new Body<>(data -> data, Integer.MAX_VALUE);
      }

      public static <T> Body<T> limiting(Body<T> body, long limit) {
         return new Body<>(body.how, limit);
      }
   }
}
