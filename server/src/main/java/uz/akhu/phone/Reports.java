package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Problems that players report. Each is a file in the folder "reports", and operators read them on their phones. */
final class Reports {
   static final String PERMISSION = "akhuphone.reports";
   static final int TEXT = 500;
   private static final int KEEP = 300;
   private static final int LISTED = 40;
   /** More than the longest report that can be written, with a full list of mods. */
   private static final long BIGGEST = 200000L;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private final PhonePlugin plugin;
   private final Path folder;
   private final List<Reports.Item> all = new ArrayList<>();
   private final Map<UUID, Limit> limits = new HashMap<>();

   record Item(long time, String from, String text, String mod, String minecraft, List<String> mods, List<String> errors) {
   }

   Reports(PhonePlugin plugin, Path folder) {
      this.plugin = plugin;
      this.folder = folder.resolve("reports");
      if (Files.isDirectory(this.folder)) {
         try (Stream<Path> files = Files.list(this.folder)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
               try {
                  Reports.Item item = Files.size(file) > BIGGEST ? null : GSON.fromJson(Files.readString(file), Reports.Item.class);
                  if (item != null && item.from != null && item.text != null) {
                     this.all.add(item);
                  }
               } catch (IOException | JsonParseException e) {
                  plugin.getLogger().warning("Skipped a damaged report: " + file.getFileName());
               }
            }
         } catch (IOException e) {
            plugin.getLogger().warning("The reports cannot be read: " + e);
         }
      }

      this.all.sort(Comparator.comparingLong(Reports.Item::time).reversed());
   }

   static boolean may(UUID who) {
      Player player = Bukkit.getPlayer(who);
      return player != null && player.hasPermission(PERMISSION);
   }

   int count() {
      return this.all.size();
   }

   private static List<String> few(JsonObject from, String key, int most, int length) {
      List<String> out = new ArrayList<>();
      if (from.has(key) && from.get(key) instanceof JsonArray all) {
         for (JsonElement one : all) {
            if (out.size() < most) {
               out.add(Features.clean(one.getAsString(), length, false));
            }
         }
      }

      return out;
   }

   private static String word(JsonObject from, String key) {
      return from.has(key) ? Features.clean(from.get(key).getAsString(), 40, false) : "";
   }

   /** Returns why it did not work, or null. */
   String add(UUID me, JsonObject what) {
      String text = Features.clean(what.get("text").getAsString(), TEXT, true);
      if (text.isEmpty()) {
         return "Write something first.";
      } else if (this.all.size() >= KEEP) {
         return "There are too many reports already.";
      }

      // Read everything before counting it, so that nothing half understood is saved.
      long time = Math.max(System.currentTimeMillis(), this.all.isEmpty() ? 0L : this.all.getFirst().time + 1L);
      Reports.Item item = new Reports.Item(
         time, this.plugin.store().name(me), text, word(what, "mod"), word(what, "minecraft"), few(what, "mods", 128, 120), few(what, "errors", 10, 160)
      );
      if (!this.limits.computeIfAbsent(me, id -> new Limit(3.0, 1.0 / 600.0)).take()) {
         return "You sent a few reports already. Wait a little.";
      }

      this.all.addFirst(item);
      this.plugin.store().write(this.file(item), GSON.toJson(item));
      this.plugin.app().phones().stream().filter(Reports::may).forEach(id -> this.plugin.app().tell(id, "reports", this.counted()));
      return null;
   }

   private JsonObject counted() {
      JsonObject out = new JsonObject();
      out.addProperty("count", this.count());
      return out;
   }

   private Path file(Reports.Item item) {
      String when = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS").withZone(this.plugin.zone()).format(Instant.ofEpochMilli(item.time));
      return this.folder.resolve(when + "_" + item.from.replaceAll("[^A-Za-z0-9_]", "") + ".json");
   }

   /** The newest reports without the lists of mods. */
   JsonObject list() {
      JsonObject out = this.counted();
      out.add(
         "reports",
         GSON.toJsonTree(this.all.stream().limit(LISTED).map(i -> new Reports.Item(i.time, i.from, i.text, i.mod, i.minecraft, null, null)).toList())
      );
      return out;
   }

   JsonObject open(long time) {
      Reports.Item item = this.all.stream().filter(i -> i.time == time).findFirst().orElse(null);
      if (item == null) {
         return AppChannel.error("This report is gone.");
      } else {
         JsonObject out = new JsonObject();
         out.add("report", GSON.toJsonTree(item));
         return out;
      }
   }

   void delete(long time) {
      this.all.stream().filter(i -> i.time == time).findFirst().ifPresent(item -> {
         this.all.remove(item);
         this.plugin.store().erase(this.file(item));
      });
   }
}
