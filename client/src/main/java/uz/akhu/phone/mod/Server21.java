package uz.akhu.phone.mod;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import uz.akhu.phone.mod.ui.Host;

/** What a phone knows of the news, the reports and the shared locations of a server since 2.1. Used on the phone thread. */
final class Server21 {
   private static final Gson GSON = new Gson();
   private static final int ERRORS = 10;
   private final App app;
   private Host.News news = Host.News.NONE;
   private int count = -1;
   private List<Host.Report> reports = List.of();
   private boolean sharing;
   private List<Host.MapFriend> friends = List.of();
   private final Deque<String> errors = new ArrayDeque<>();

   Server21(App app) {
      this.app = app;
   }

   void visit() {
      this.news = Host.News.NONE;
      this.count = -1;
      this.reports = List.of();
      this.sharing = false;
      this.friends = List.of();
   }

   void hello(JsonObject answer) {
      this.count = answer.has("reports") ? answer.get("reports").getAsInt() : -1;
      if (this.app.noServer() == null) {
         this.loadNews();
         this.loadMap();
      }
   }

   // ---- news

   Host.News news() {
      return this.news;
   }

   void loadNews() {
      if (this.app.noServer() == null) {
         this.app.ask("news", null, a -> {
            if (a.has("news")) {
               this.news = new Host.News(App.list(a.getAsJsonArray("news"), Host.NewsItem.class), a.get("post").getAsBoolean());
            }
         });
      }
   }

   // ---- map

   Host.MapView map(Host.MapView here) {
      return new Host.MapView(here.world(), here.x(), here.y(), here.z(), here.world().isEmpty() || !this.app.atHome() ? List.of() : this.friends, this.sharing, here.death());
   }

   void loadMap() {
      if (this.app.noServer() == null) {
         this.app.ask("map", null, this::found);
      }
   }

   void share(boolean on) {
      if (this.app.noServer() != null) {
         this.app.input(phone -> phone.note(this.app.noServer()));
      } else {
         this.app.ask("map", App.with("share", on), this::found);
      }
   }

   private void found(JsonObject a) {
      if (a.has("friends")) {
         this.sharing = a.get("sharing").getAsBoolean();
         this.friends = App.list(a.getAsJsonArray("friends"), Host.MapFriend.class);
      }
   }

   // ---- reports

   int reportCount() {
      return this.count;
   }

   void reported(int count) {
      this.count = count;
   }

   List<Host.Report> reports() {
      return this.reports;
   }

   void reports(String what, long time) {
      this.app.ask(what, App.with("time", time), a -> {
         if (a.has("reports")) {
            this.count = a.get("count").getAsInt();
            this.reports = App.list(a.getAsJsonArray("reports"), Host.Report.class);
         }
      });
   }

   void open(long time) {
      this.app.ask("report-open", App.with("time", time), a -> {
         if (a.has("report")) {
            Host.Report whole = GSON.fromJson(a.get("report"), Host.Report.class);
            this.reports = this.reports.stream().map(r -> r.time() == time ? whole : r).toList();
         }
      });
   }

   /** Remembers what kind of mistake happened and where in the phone. Never its text, which may say more than that. */
   void failed(RuntimeException e) {
      String where = "";
      for (StackTraceElement at : e.getStackTrace()) {
         if (at.getClassName().startsWith("uz.akhu.phone")) {
            where = " " + at.getClassName().substring(at.getClassName().lastIndexOf('.') + 1) + "." + at.getMethodName() + ":" + at.getLineNumber();
            break;
         }
      }

      String text = e.getClass().getSimpleName() + where;
      this.errors.remove(text);
      this.errors.addLast(text);
      if (this.errors.size() > ERRORS) {
         this.errors.removeFirst();
      }
   }

   /** Takes out what nobody should send by mistake: addresses, mail, long keys and passwords. */
   static String redact(String text) {
      return text.replaceAll("(?i)(/(?:login|l|register|reg|changepassword)\\s+)[^\\n]*", "$1[...]")
         .replaceAll("(?i)((?:password|parol|пароль|token|key)\\s*[:=]?\\s+)\\S+", "$1[...]")
         .replaceAll("(?i)[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+", "[...]")
         .replaceAll("\\b\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?\\b", "[...]")
         .replaceAll("\\b[0-9a-fA-F]{24,}\\b", "[...]");
   }

   private JsonObject report(String description) {
      JsonObject out = JsonParser.parseString(this.app.diagnostics()).getAsJsonObject();
      // A hidden word can be shorter than what stands there now, and the server takes 500 letters.
      String text = redact(description.strip());
      out.addProperty("text", text.codePointCount(0, text.length()) > 500 ? text.substring(0, text.offsetByCodePoints(0, 500)) : text);
      JsonArray wrong = new JsonArray();
      this.errors.forEach(wrong::add);
      out.add("errors", wrong);
      return out;
   }

   private static List<String> all(JsonObject from, String key) {
      List<String> out = new ArrayList<>();
      if (from.has(key)) {
         for (JsonElement one : from.getAsJsonArray(key)) {
            out.add(one.getAsString());
         }
      }

      return out;
   }

   /** The same as what is sent, for people. */
   String preview(String description) {
      Host.Report r = GSON.fromJson(this.report(description), Host.Report.class);
      return Host.Report.words(new Host.Report(0L, "", r.text(), r.mod(), r.minecraft(), all(this.report(description), "mods"), all(this.report(description), "errors")));
   }

   void send(String description, Runnable done) {
      if (this.app.noServer() != null) {
         this.app.input(phone -> phone.note(this.app.noServer()));
      } else {
         this.app.ask("report", this.report(description), a -> {
            if (!a.has("error")) {
               done.run();
            }
         });
      }
   }
}
