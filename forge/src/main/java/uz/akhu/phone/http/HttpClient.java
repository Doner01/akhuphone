package uz.akhu.phone.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** The small part of the HTTP client of new Java versions that the phone uses, for Java 8. */
public final class HttpClient {
   public enum Version { HTTP_1_1 }

   private int connect = 6000;

   private HttpClient() {
   }

   public static HttpClient newBuilder() {
      return new HttpClient();
   }

   public HttpClient version(Version version) {
      return this;
   }

   public HttpClient connectTimeout(Duration time) {
      this.connect = (int)time.toMillis();
      return this;
   }

   public HttpClient build() {
      return this;
   }

   public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.Body<T> body) {
      CompletableFuture<HttpResponse<T>> coming = new CompletableFuture<>();
      HttpURLConnection web;
      try {
         web = (HttpURLConnection)request.address().toURL().openConnection();
      } catch (IOException | RuntimeException e) {
         coming.completeExceptionally(e);
         return coming;
      }

      // Who gives up waiting closes the connection too.
      coming.whenComplete((answer, error) -> {
         if (error != null) {
            web.disconnect();
         }
      });
      Thread t = new Thread(() -> {
         try {
            web.setConnectTimeout(this.connect);
            web.setReadTimeout(request.time());
            web.setUseCaches(false);
            if (request.body() != null) {
               web.setRequestMethod("POST");
               web.setDoOutput(true);
               web.setRequestProperty("Content-Type", "application/octet-stream");
               web.setFixedLengthStreamingMode(request.body().length);
               try (OutputStream out = web.getOutputStream()) {
                  out.write(request.body());
               }
            }

            int code = web.getResponseCode();
            coming.complete(new HttpResponse<>(code, body.make(read(code < 400 ? web.getInputStream() : web.getErrorStream(), body.limit()))));
         } catch (Throwable e) {
            coming.completeExceptionally(e);
         }
      }, "AkhuPhone http");
      t.setDaemon(true);
      t.start();
      return coming;
   }

   private static byte[] read(InputStream from, long limit) throws IOException {
      ByteArrayOutputStream all = new ByteArrayOutputStream();
      if (from != null) {
         try (InputStream in = from) {
            byte[] some = new byte[8192];
            for (int n = in.read(some); n >= 0; n = in.read(some)) {
               all.write(some, 0, n);
               if (all.size() > limit) {
                  throw new IOException("The answer is too long");
               }
            }
         }
      }

      return all.toByteArray();
   }
}
