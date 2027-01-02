package uz.akhu.phone.http;

import java.net.URI;
import java.time.Duration;

public final class HttpRequest {
   private final URI address;
   private int time = 8000;
   private byte[] body;

   private HttpRequest(URI address) {
      this.address = address;
   }

   public static HttpRequest newBuilder(URI address) {
      return new HttpRequest(address);
   }

   public HttpRequest timeout(Duration time) {
      this.time = (int)time.toMillis();
      return this;
   }

   public HttpRequest POST(byte[] body) {
      this.body = body;
      return this;
   }

   public HttpRequest build() {
      return this;
   }

   URI address() {
      return this.address;
   }

   int time() {
      return this.time;
   }

   byte[] body() {
      return this.body;
   }

   public static final class BodyPublishers {
      private BodyPublishers() {
      }

      public static byte[] ofByteArray(byte[] data) {
         return data;
      }
   }
}
