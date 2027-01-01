package uz.akhu.phone.mod;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.ByteArrayOutputStream;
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
import java.util.Base64;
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
import java.util.function.Consumer;
import uz.akhu.phone.mod.ui.Host;

final class Link {
   static final String ALL = "00000000-0000-0000-0000-000000000000";
   private static final int EVERY = 3000;
   private static final int RESTING = 10000;
   private static final int SLOWEST = 60000;
   private static final int BIGGEST = 524288;
   /** The first server that can do what is new in 2.1. */
   static final int VERSION = 7;
   private static final long LARGEST = Clip.PARTS * 28000L;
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
   private Link.Post waiting;
   private final Map<String, Long> known = new HashMap<>();
   private boolean first = true;
   private long groupNews;
   private boolean watched;
   private String open;
   private boolean loaded;
   /** The version of the server as it said itself, or 0. */
   private int server;
   private boolean paging;
   private boolean complete;
   /** The number of the last change to the open chat, and before which message everything has to be read again, or 0. */
   private long edits;
   private long check;
   private List<Host.Chat> chats = List.of();
   private List<Host.Person> people = List.of();
   private final List<Host.Line> lines = new ArrayList<>();
   private String problem = "";
   private String[] returned;

   /** Something for the server: a text, or one of the actions of 2.1. The text goes back into its field when it does not arrive. */
   record Post(String chat, String text, JsonObject act, Runnable done) {
      Post(String chat, String text) {
         this(chat, text, null, null);
      }
   }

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
      } else if (!this.busy && (away || this.watched || this.waiting != null) && now >= this.next) {
         this.busy = true;
         Link.Post post = this.waiting;
         Link.Ask ask = new Link.Ask(
            // A timestamp-only delta cannot report deletions or a lost group membership.
            // Ask for the retained chat snapshot; this also works with older plugins.
            this.open, 0L, this.watched && this.open == null, post == null || post.act != null ? null : post.chat, post == null || post.act != null ? null : post.text,
            VERSION, 0L, post == null ? null : post.act, null, 0L
         );
         this.writing = post != null;
         this.waiting = null;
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
            this.game.execute(() -> this.done(ask, post, good, bad, away));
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
         Link.Answer answer;
         try {
            answer = GSON.fromJson(key.unlock(this.number, response.body()), Link.Answer.class);
         } catch (RuntimeException e) {
            // Anything else than an IOException here would end all chats until the next start.
            throw new IOException(e);
         }

         if (answer != null && (answer.last != 0L || answer.chats != null || answer.version > 0)) {
            return answer;
         } else {
            throw new IOException("Empty answer");
         }
      }
   }

   private void done(Link.Ask ask, Link.Post post, Link.Answer answer, String error, boolean away) {
      this.busy = false;
      this.writing = false;
      long now = System.currentTimeMillis();
      if (answer == null) {
         this.problem = error;
         this.pause = Math.min(60000, this.pause * 2);
         this.next = now + this.pause;
         if (post != null && post.text != null) {
            this.returned = new String[]{post.chat, post.text};
            this.problem = "Maybe not sent. Look at the chat before you send it again.";
         }
      } else {
         this.pause = 3000;
         this.next = this.waiting == null && (!this.watched || Objects.equals(ask.open, this.open)) ? now + (this.watched ? EVERY : RESTING) : 0L;
         this.problem = answer.error == null ? "" : answer.error;
         if (answer.error != null && post != null && post.text != null) {
            this.returned = new String[]{post.chat, post.text};
         } else if (answer.error == null && post != null && post.done != null) {
            post.done.run();
         }

         this.server = answer.version;
         this.chats = answer.chats == null ? this.chats : answer.chats;
         if (answer.people != null) {
            this.people = answer.people;
         }

         if (this.open != null && this.open.equals(answer.open)) {
            boolean before = this.loaded;
            this.loaded = true;
            // A missing snapshot means this chat is no longer accessible (e.g. removed from a group).
            List<Host.Line> newest = answer.lines == null ? List.of() : answer.lines;
            // Older pages stay in front of the snapshot. Within it, what is missing was deleted.
            long from = newest.isEmpty() ? Long.MIN_VALUE : newest.getFirst().time();
            boolean hole = before && !this.lines.isEmpty() && this.lines.getLast().time() < from;
            this.lines.removeIf(line -> line.time() >= from);
            boolean older = !this.lines.isEmpty();
            this.lines.addAll(newest);
            if (this.modern() && older && (hole || before && answer.edits != this.edits)) {
               this.check = from;
            }

            this.edits = answer.edits;
            this.check();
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
         this.loaded = this.complete = false;
         this.edits = this.check = 0L;
         this.lines.clear();
      }

      this.next = 0L;
   }

   void send(Link.Post post) {
      this.waiting = post;
      this.next = 0L;
   }

   boolean sending() {
      return this.waiting != null || this.writing;
   }

   /** Takes back what is not on its way yet, or null. */
   Link.Post unsent() {
      Link.Post post = this.waiting;
      this.waiting = null;
      return post;
   }

   /** Whether the server knows answers, reactions, older pages and files. */
   boolean modern() {
      return this.server >= VERSION;
   }

   boolean complete(String chat) {
      return !this.modern() || chat.equals(this.open) && this.complete;
   }

   /** Gets a page of older messages for the open chat. */
   void older(String chat) {
      if (this.modern() && this.loaded && !this.paging && !this.complete && chat.equals(this.open) && !this.lines.isEmpty()) {
         this.page(chat, this.lines.getFirst().time(), found -> {
            long first = this.lines.getFirst().time();
            this.lines.addAll(0, found.stream().filter(line -> line.time() < first).toList());
            this.complete = found.isEmpty();
         });
      }
   }

   /** The messages of the open chat before this time, unless another chat is open by then. */
   private void page(String chat, long before, Consumer<List<Host.Line>> to) {
      this.paging = true;
      Link.Ask ask = new Link.Ask(chat, 0L, false, null, null, VERSION, before, null, null, 0L);
      this.thread.execute(() -> {
         List<Host.Line> page = null;
         try {
            Link.Answer answer = this.talk(ask);
            page = answer.lines == null ? List.of() : answer.lines;
         } catch (GeneralSecurityException | JsonParseException | IOException e) {
            AkhuPhoneMod.LOG.debug("Older messages", e);
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }

         List<Host.Line> found = page;
         this.game.execute(() -> {
            if (found == null) {
               // Later again, not at once.
               CompletableFuture.delayedExecutor(2L, TimeUnit.SECONDS, this.game).execute(() -> this.paging = false);
            } else {
               this.paging = false;
               if (chat.equals(this.open) && !this.lines.isEmpty()) {
                  to.accept(found);
               }
            }
         });
      });
   }

   /** Reads the older pages again after something in them changed, one at a time and not too fast for the server. */
   private void check() {
      if (this.check > 0L && !this.paging && this.open != null) {
         String chat = this.open;
         long before = this.check;
         this.page(chat, before, found -> {
            if (this.check == before) {
               long from = found.isEmpty() ? Long.MIN_VALUE : found.getFirst().time();
               this.lines.removeIf(line -> line.time() >= from && line.time() < before);
               int at = (int)this.lines.stream().filter(line -> line.time() < before).count();
               this.lines.addAll(at, found);
               this.check = at == 0 ? 0L : from;
               this.complete |= found.isEmpty();
               CompletableFuture.delayedExecutor(600L, TimeUnit.MILLISECONDS, this.game).execute(this::check);
            }
         });
      }
   }

   /** Gets a photo or a recording in parts, with chats in between. Null when that is not possible. */
   void file(String id, Consumer<byte[]> done) {
      this.part(id, new ByteArrayOutputStream(), 0, done);
   }

   private void part(String id, ByteArrayOutputStream have, int failed, Consumer<byte[]> done) {
      this.thread.execute(() -> {
         byte[] end = null;
         try {
            Link.Answer answer = this.talk(new Link.Ask(null, 0L, false, null, null, VERSION, 0L, null, id, have.size()));
            if (answer.part != null && answer.size > 0L && answer.size <= LARGEST && answer.from == have.size()) {
               have.write(Base64.getDecoder().decode(answer.part));
               if (have.size() < answer.size) {
                  this.part(id, have, 0, done);
                  return;
               }

               end = have.toByteArray();
            }
         } catch (Link.NoKey | GeneralSecurityException | JsonParseException | IllegalArgumentException e) {
            AkhuPhoneMod.LOG.debug("File", e);
         } catch (IOException e) {
            AkhuPhoneMod.LOG.debug("File", e);
            if (failed < 4) {
               CompletableFuture.delayedExecutor(1500L, TimeUnit.MILLISECONDS).execute(() -> this.part(id, have, failed + 1, done));
               return;
            }
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }

         byte[] all = end;
         this.game.execute(() -> done.accept(all));
      });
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

   /** The fields from "version" on come from servers since 2.1. */
   record Answer(
      long last, String error, boolean quiet, List<Host.Chat> chats, List<Host.Person> people, String open, List<Host.Line> lines,
      int version, String file, long size, long from, String part, long edits
   ) {
   }

   /** Older servers do not look at the fields from "v" on. */
   record Ask(String open, long since, boolean people, String to, String text, int v, long before, JsonObject act, String file, long from) {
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
