package uz.akhu.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * What came with 2.1: answers, reactions and forwarding, news, reports and the map. Phones on the server and phones
 * elsewhere ask the same questions, so AppChannel and Relay both come here.
 */
final class Features {
   /** 6 is the plugin 2.0.0. A phone shows the new things from 7 on. */
   static final int VERSION = 7;
   /** The most lines a phone gets at once. */
   static final int PAGE = 200;
   static final Set<String> REACTIONS = Set.of("\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDC4D");
   private static final Set<String> AWAY = Set.of("reply", "react", "forward");
   private static final Set<String> WRITING = Set.of("reply", "react", "forward", "spot", "news-post", "news-delete", "report", "report-delete");
   /** The game has nothing behind this. */
   private static final int FAR = 30000000;
   private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
   private final PhonePlugin plugin;
   private final News news;
   private final Reports reports;

   Features(PhonePlugin plugin, Path folder) {
      this.plugin = plugin;
      this.news = new News(plugin, folder);
      this.reports = new Reports(plugin, folder);
   }

   /** Keeps a file nobody can read under another name, so that nothing is lost when a new one is written. */
   static void setAside(PhonePlugin plugin, Path file, Exception why) {
      plugin.getLogger().severe("Damaged, kept as " + file.getFileName() + ".bad: " + why.getMessage());
      try {
         Files.move(file, file.resolveSibling(file.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         plugin.getLogger().severe("Could not keep it: " + e);
      }
   }

   /** A text without signs that nobody sees, and not too long. */
   static String clean(String text, int most, boolean rows) {
      String out = text.replace("\r\n", "\n").replace('\r', '\n');
      out = (rows ? out.replaceAll("[[\\p{Cc}\\p{Cf}\u00A7]&&[^\\x{200D}\\n]]", " ").replaceAll("\\n{3,}", "\n\n") : out.replaceAll("[[\\p{Cc}\\p{Cf}\u00A7]&&[^\\x{200D}]]", " ")).strip();
      return out.codePointCount(0, out.length()) > most ? out.substring(0, out.offsetByCodePoints(0, most)) : out;
   }

   void hello(Player who, JsonObject answer) {
      answer.addProperty("newsTime", this.news.newest());
      if (Reports.may(who.getUniqueId())) {
         answer.addProperty("reports", this.reports.count());
      }
   }

   /** The answer, or null when this is not a question for here. */
   JsonObject serve(UUID me, String what, JsonObject ask, boolean away) {
      if (away && !AWAY.contains(what)) {
         return null;
      } else if (!away && WRITING.contains(what) && this.plugin.phone(me).tooFast()) {
         return AppChannel.error("Slow down a little.");
      }

      String wrong = null;
      switch (what) {
         case "reply" -> wrong = this.reply(me, ask);
         case "react" -> wrong = this.react(me, ask);
         case "forward" -> wrong = this.forward(me, ask);
         case "spot" -> wrong = this.spot(me, ask);
         case "map" -> {
            try {
               Player player = Bukkit.getPlayer(me);
               return player == null ? AppChannel.error("The phone did not understand that.") : this.plugin.locations().view(player, ask);
            } catch (IOException e) {
               this.plugin.getLogger().severe("Could not save who shares a location: " + e);
               wrong = "This could not be saved.";
            }
         }
         case "news" -> {
            return this.news.list(me);
         }
         case "news-post" -> wrong = this.news.post(me, ask.get("title").getAsString(), ask.get("text").getAsString());
         case "news-delete" -> wrong = this.news.delete(me, ask.get("time").getAsLong());
         case "report" -> wrong = this.reports.add(me, ask);
         case "reports", "report-open", "report-delete" -> {
            if (!Reports.may(me)) {
               wrong = "Only operators can do this.";
            } else if (what.equals("report-open")) {
               return this.reports.open(ask.get("time").getAsLong());
            } else {
               if (what.equals("report-delete")) {
                  this.reports.delete(ask.get("time").getAsLong());
               }

               return this.reports.list();
            }
         }
         default -> {
            return null;
         }
      }

      return wrong == null ? new JsonObject() : AppChannel.error(wrong);
   }

   private UUID chat(UUID me, JsonObject ask, String key) {
      UUID chat = UUID.fromString(ask.get(key).getAsString());
      return chat.equals(me) || !this.plugin.store().reaches(me, chat) ? null : chat;
   }

   private Store.Message find(UUID me, UUID chat, long time) {
      return this.plugin.store().chat(me, chat).stream().filter(line -> line.time() == time).findFirst().orElse(null);
   }

   private String reply(UUID me, JsonObject ask) {
      UUID chat = this.chat(me, ask, "chat");
      if (chat == null) {
         return "This player is not known.";
      }

      long time = ask.get("time").getAsLong();
      Store.Message to = this.find(me, chat, time);
      // When the other message has gone in the meantime, the answer still has to arrive.
      boolean there = to != null && to.kind() != 's' && to.kind() != 'c';
      return this.plugin.send(me, this.plugin.store().name(me), chat, 't', ask.get("text").getAsString(), there ? time : 0L, false);
   }

   private String forward(UUID me, JsonObject ask) {
      UUID from = this.chat(me, ask, "chat");
      UUID to = this.chat(me, ask, "to");
      if (from == null || to == null) {
         return "This player is not known.";
      }

      Store.Message line = this.find(me, from, ask.get("time").getAsLong());
      if (line == null || line.kind() == 's' || line.kind() == 'c' || Store.file(line.kind()) && !Store.jpeg(line.text())) {
         return "This message is gone.";
      } else {
         return this.plugin.send(me, this.plugin.store().name(me), to, line.kind(), line.text(), 0L, true);
      }
   }

   /** A place somebody chose on the map, or where they died last. It becomes the same message as "where I am". */
   private String spot(UUID me, JsonObject ask) {
      UUID chat = this.chat(me, ask, "to");
      Player player = Bukkit.getPlayer(me);
      if (chat == null || player == null) {
         return "This player is not known.";
      }

      String place;
      if (ask.has("death")) {
         // Only the server's own knowledge counts here.
         Location died = player.getLastDeathLocation();
         if (died == null || died.getWorld() == null) {
            return "There is no death point.";
         }

         place = AppChannel.place(died);
      } else {
         String x = ask.get("x").getAsString();
         String z = ask.get("z").getAsString();
         World world = player.getWorld();
         if (!x.matches("-?\\d{1,8}") || !z.matches("-?\\d{1,8}") || Math.abs(Integer.parseInt(x)) > FAR || Math.abs(Integer.parseInt(z)) > FAR) {
            return "The phone did not understand that.";
         } else if (!ask.get("world").getAsString().equals(onPhones(world))) {
            return "You are in another world now.";
         }

         // Nobody knows how high this is, so the message does not say it.
         place = AppChannel.world(world) + "  x " + Integer.parseInt(x) + " z " + Integer.parseInt(z);
      }

      return this.plugin.send(me, player.getName(), chat, 'l', place, 0L, false);
   }

   /** A phone knows only these three names. */
   private static String onPhones(World world) {
      return switch (world.getEnvironment()) {
         case NETHER -> "Nether";
         case THE_END -> "The End";
         default -> "Overworld";
      };
   }

   private String react(UUID me, JsonObject ask) {
      UUID chat = this.chat(me, ask, "chat");
      String emoji = ask.get("emoji").getAsString();
      if (chat == null || !REACTIONS.contains(emoji)) {
         return "The phone did not understand that.";
      } else if (this.plugin.refusal(me, chat) != null) {
         return this.plugin.refusal(me, chat);
      }

      long time = ask.get("time").getAsLong();
      Store.Message line = this.find(me, chat, time);
      if (line == null || line.kind() == 's' || line.kind() == 'c') {
         return "This message is gone.";
      }

      this.plugin.store().react(me, chat, time, emoji);
      Group group = this.plugin.store().group(chat);
      boolean all = chat.equals(Store.ALL);
      for (UUID id : this.plugin.app().phones()) {
         if (all || id.equals(me) || (group == null ? id.equals(chat) : group.members.containsKey(id))) {
            UUID seen = all || group != null || id.equals(me) ? chat : me;
            if (this.find(id, seen, time) != null) {
               JsonObject event = new JsonObject();
               event.addProperty("chat", seen.toString());
               event.add("line", GSON.toJsonTree(this.line(id, seen, line)));
               this.plugin.app().tell(id, "changed", event);
            }
         }
      }

      return null;
   }

   Relay.Line line(UUID me, UUID chat, Store.Message line) {
      return this.lines(me, chat, List.of(line), true).getFirst();
   }

   /** How messages look for this reader. Without files, photos and recordings are only named. */
   List<Relay.Line> lines(UUID me, UUID chat, List<Store.Message> some, boolean files) {
      Store store = this.plugin.store();
      List<Store.Message> all = null;
      List<Relay.Line> out = new ArrayList<>();
      for (Store.Message m : some) {
         Store.Extra extra = store.extra(me, chat, m.time());
         Long replyTo = null;
         String replyFrom = null;
         String replyText = null;
         Map<String, Integer> reactions = null;
         if (extra != null && extra.replyTo != 0L) {
            // Only what this reader may see: a new member of a group does not get older messages through an answer.
            all = all == null ? store.chat(me, chat) : all;
            Store.Message to = at(all, extra.replyTo);
            replyTo = extra.replyTo;
            replyFrom = to == null ? null : store.name(to.from());
            replyText = to == null ? null : Relay.last(to);
         }

         if (extra != null && !extra.reactions.isEmpty()) {
            reactions = new LinkedHashMap<>();
            for (String emoji : extra.reactions.values()) {
               reactions.merge(emoji, 1, Integer::sum);
            }
         }

         out.add(new Relay.Line(
            m.time(), store.name(m.from()), m.from().equals(me), String.valueOf(m.kind()), !files && Store.file(m.kind()) ? "" : m.text(),
            replyTo, replyFrom, replyText, reactions, extra == null ? null : extra.reactions.get(me), extra != null && extra.forwarded ? true : null
         ));
      }

      return out;
   }

   /** Messages are in the order of their times. */
   private static Store.Message at(List<Store.Message> all, long time) {
      int low = 0;
      int high = all.size() - 1;
      while (low <= high) {
         int middle = low + high >>> 1;
         long is = all.get(middle).time();
         if (is == time) {
            return all.get(middle);
         } else if (is < time) {
            low = middle + 1;
         } else {
            high = middle - 1;
         }
      }

      return null;
   }

   /** The newest of these lines that fit into so many bytes. */
   static JsonArray fitting(List<Relay.Line> lines, int bytes) {
      List<JsonElement> good = new ArrayList<>();
      for (int i = lines.size() - 1; i >= 0; i--) {
         JsonElement one = GSON.toJsonTree(lines.get(i));
         bytes -= GSON.toJson(one).getBytes(StandardCharsets.UTF_8).length + 1;
         if (bytes < 0 && !good.isEmpty()) {
            break;
         }

         good.addFirst(one);
      }

      JsonArray out = new JsonArray();
      good.forEach(out::add);
      return out;
   }
}
