package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** What the server has to say to everybody. Offline players find it when they come back. */
final class News {
   static final String PERMISSION = "akhuphone.news";
   private static final int KEEP = 30;
   static final int TITLE = 60;
   static final int TEXT = 500;
   private static final Gson GSON = new Gson();
   private final PhonePlugin plugin;
   private final Path file;
   /** The newest first. */
   private final List<News.Item> all = new ArrayList<>();

   record Item(long time, String from, String title, String text) {
   }

   News(PhonePlugin plugin, Path folder) {
      this.plugin = plugin;
      this.file = folder.resolve("news.json");
      try {
         if (Files.exists(this.file)) {
            for (News.Item item : GSON.fromJson(Files.readString(this.file), News.Item[].class)) {
               if (item != null && item.title != null && item.text != null && item.from != null) {
                  this.all.add(item);
               }
            }
         }
      } catch (IOException | JsonParseException | NullPointerException e) {
         Features.setAside(plugin, this.file, e);
      }
   }

   static boolean may(UUID who) {
      Player player = Bukkit.getPlayer(who);
      return player != null && player.hasPermission(PERMISSION);
   }

   long newest() {
      return this.all.isEmpty() ? 0L : this.all.getFirst().time;
   }

   JsonObject list(UUID me) {
      JsonObject out = new JsonObject();
      out.add("news", GSON.toJsonTree(this.all));
      out.addProperty("post", may(me));
      return out;
   }

   /** Returns why it did not work, or null. */
   String post(UUID me, String title, String text) {
      if (!may(me)) {
         return "Only operators can do this.";
      }

      String head = Features.clean(title, TITLE, false);
      if (head.isEmpty()) {
         return "Write something first.";
      }

      News.Item item = new News.Item(Math.max(System.currentTimeMillis(), this.newest() + 1L), this.plugin.store().name(me), head, Features.clean(text, TEXT, true));
      this.all.addFirst(item);
      while (this.all.size() > KEEP) {
         this.all.removeLast();
      }

      this.save();
      JsonObject event = new JsonObject();
      event.addProperty("time", item.time);
      event.addProperty("title", item.title);
      this.plugin.app().phones().forEach(id -> this.plugin.app().tell(id, "news", event));
      return null;
   }

   String delete(UUID me, long time) {
      if (!may(me)) {
         return "Only operators can do this.";
      }

      if (this.all.removeIf(item -> item.time == time)) {
         this.save();
         this.plugin.app().phones().forEach(id -> this.plugin.app().tell(id, "news", new JsonObject()));
      }

      return null;
   }

   private void save() {
      this.plugin.store().write(this.file, GSON.toJson(this.all, new com.google.gson.reflect.TypeToken<List<News.Item>>() {}.getType()));
   }
}
