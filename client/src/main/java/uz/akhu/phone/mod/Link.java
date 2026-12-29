package uz.akhu.phone.mod;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import uz.akhu.phone.mod.ui.Host;

final class Link {
   static final String ALL = "00000000-0000-0000-0000-000000000000";
   private static final int EVERY = 3000;
   private static final int RESTING = 10000;
   private static final int SLOWEST = 60000;
   private static final int BIGGEST = 524288;
   private static final Gson GSON = new Gson();
   private final URI address;
   private final Executor game;
   private final Link.News news;
   private final HttpClient http = HttpClient.newBuilder().version(Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(6L)).build();
   private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "AkhuPhone link");
      t.setDaemon(true);
      return t;
   });
   private volatile Secret secret;
   private long number;
   private boolean busy;
   private long next;
   private int pause = 3000;
   private boolean writing;
   private String waitingTo;
   private String waitingText;
   private final Map<String, Long> known = new HashMap<>();
   private boolean first = true;
   private long groupNews;
   private boolean watched;
   private String open;
   private boolean loaded;
   private List<Host.Chat> chats = List.of();
   private List<Host.Person> people = List.of();
   private final List<Host.Line> lines = new ArrayList<>();
   private String problem = "";
   private String[] returned;

   Link(URI address, Executor game, Link.News news) {
      this.address = address;
      this.game = game;
      this.news = news;
   }

   void use(Secret key) {
      this.secret = key;
      this.problem = "";
      this.next = 0L;
   }

   void tick(boolean away) {
      long now = System.currentTimeMillis();
      if (this.secret == null) {
         this.problem = new Link.NoKey().getMessage();
      } else if (!this.busy && (away || this.watched || this.waitingText != null) && now >= this.next) {
         this.busy = true;
         Link.Ask ask = new Link.Ask(
            // A timestamp-only delta cannot report deletions or a lost group membership.
            // Ask for the retained chat snapshot; this also works with older plugins.
            this.open, 0L, this.watched && this.open == null, this.waitingTo, this.waitingText
         );
         this.writing = this.waitingText != null;
         this.waitingTo = null;
         this.waitingText = null;
         this.thread.execute(() -> {
            Link.Answer answer = null;
            String error = null;

            try {
               answer = this.talk(ask);
            } catch (Link.NoKey var7) {
               error = var7.getMessage();
            } catch (GeneralSecurityException | JsonParseException | IOException var8) {
               AkhuPhoneMod.LOG.debug("Phone link", var8);
               error = "No connection to AKHU SMP. Trying again.";
            } catch (InterruptedException var9) {
               Thread.currentThread().interrupt();
               error = "";
            }

            Link.Answer good = answer;
            String bad = error;
            this.game.execute(() -> this.done(ask, good, bad, away));
         });
      }
   }

   private Link.Answer talk(Link.Ask ask) throws IOException, GeneralSecurityException, InterruptedException {
      Link.Answer answer = this.once(ask);
      if (answer.last > 0L) {
         this.number = answer.last;
         answer = this.once(ask);
      }

      if (answer.last > 0L) {
         throw new IOException("Wrong number twice");
      } else {
         return answer;
      }
   }

   private Link.Answer once(Link.Ask ask) throws IOException, GeneralSecurityException, InterruptedException {
      Secret key = this.secret;
      this.number = Math.max(this.number + 1L, System.currentTimeMillis());
      HttpRequest request = HttpRequest.newBuilder(this.address)
         .timeout(Duration.ofSeconds(8L))
         .POST(BodyPublishers.ofByteArray(key.lock(this.number, GSON.toJson(ask))))
         .build();
      CompletableFuture<HttpResponse<byte[]>> coming = this.http.sendAsync(request, BodyHandlers.limiting(BodyHandlers.ofByteArray(), 524288L));

      HttpResponse<byte[]> response;
      try {
         response = coming.get(10L, TimeUnit.SECONDS);
      } catch (TimeoutException | ExecutionException var7) {
         coming.cancel(true);
         throw new IOException(var7);
      }

      if (response.statusCode() == 401) {
         throw new Link.NoKey();
      } else if (response.statusCode() != 200) {
         throw new IOException("HTTP " + response.statusCode());
      } else {
         Link.Answer answer = (Link.Answer)GSON.fromJson(key.unlock(this.number, response.body()), Link.Answer.class);
         if (answer != null && (answer.last != 0L || answer.chats != null)) {
            return answer;
         } else {
            throw new IOException("Empty answer");
         }
      }
   }

   private void done(Link.Ask ask, Link.Answer answer, String error, boolean away) {
      this.busy = false;
      this.writing = false;
      long now = System.currentTimeMillis();
      if (answer == null) {
         this.problem = error;
         this.pause = Math.min(60000, this.pause * 2);
         this.next = now + this.pause;
         if (ask.text != null) {
            this.returned = new String[]{ask.to, ask.text};
            this.problem = "Maybe not sent. Look at the chat before you send it again.";
         }
      } else {
         this.pause = 3000;
         this.next = this.waitingText == null && (!this.watched || Objects.equals(ask.open, this.open)) ? now + (this.watched ? EVERY : RESTING) : 0L;
         this.problem = answer.error == null ? "" : answer.error;
         if (answer.error != null && ask.text != null) {
            this.returned = new String[]{ask.to, ask.text};
         }

         this.chats = answer.chats;
         if (answer.people != null) {
            this.people = answer.people;
         }

         if (this.open != null && this.open.equals(answer.open)) {
            this.loaded = true;
            this.lines.clear();
            // A missing snapshot means this chat is no longer accessible (e.g. removed from a group).
            if (answer.lines != null) {
               this.lines.addAll(answer.lines);
            }
         }

         this.tell(answer, away, now);
      }
   }

   private void tell(Link.Answer answer, boolean away, long now) {
      int unread = 0;

      for (Host.Chat chat : this.chats) {
         long before = this.known.getOrDefault(chat.id(), 0L);
         this.known.put(chat.id(), chat.time());
         boolean fresh = chat.time() > before && !chat.mine() && chat.unread() > 0;
         boolean group = chat.id().equals("00000000-0000-0000-0000-000000000000");
         if (this.first) {
            unread += group ? 0 : chat.unread();
         } else if (fresh && away && !chat.id().equals(this.open) && (!group || now - this.groupNews > 60000L)) {
            this.groupNews = group ? now : this.groupNews;
            this.news.tell(chat.id(), chat.name(), chat.last());
         }
      }

      if (this.first && unread > 0 && away) {
         this.news.tell(null, "Akhu Phone", "New messages: " + unread);
      }

      this.first = false;
   }

   void watch(boolean yes) {
      this.watched = yes;
      this.open = yes ? this.open : null;
      this.next = 0L;
   }

   void open(String chat) {
      String before = this.open;
      this.open = chat;
      if (!chat.equals(before)) {
         this.loaded = false;
         this.lines.clear();
      }

      this.next = 0L;
   }

   void send(String to, String text) {
      this.waitingTo = to;
      this.waitingText = text;
      this.next = 0L;
   }

   boolean sending() {
      return this.waitingText != null || this.writing;
   }

   /** Takes back a message that is not on its way yet, as {chat, text}, or null. */
   String[] unsent() {
      String[] text = this.waitingText == null ? null : new String[]{this.waitingTo, this.waitingText};
      this.waitingTo = null;
      this.waitingText = null;
      return text;
   }

   /** A message that did not arrive, as {chat, text}, or null. */
   String[] returned() {
      String[] text = this.returned;
      this.returned = null;
      return text;
   }

   List<Host.Chat> chats() {
      return this.chats;
   }

   List<Host.Person> people() {
      return this.people;
   }

   List<Host.Line> lines(String chat) {
      return this.loaded && chat.equals(this.open) ? List.copyOf(this.lines) : null;
   }

   String problem() {
      return this.problem;
   }

   record Answer(long last, String error, boolean quiet, List<Host.Chat> chats, List<Host.Person> people, String open, List<Host.Line> lines) {
   }

   record Ask(String open, long since, boolean people, String to, String text) {
   }

   interface News {
      void tell(String var1, String var2, String var3);
   }

   private static final class NoKey extends IOException {
      NoKey() {
         super("Join AKHU SMP once with this mod, then your phone works everywhere.");
      }
   }
}
