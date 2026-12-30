package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The longest lists that players can fill still arrive whole, and everything is there after a restart. */
class LongListsTest {
   private static final UUID OP = new UUID(1L, 1L);
   /** Every one of these letters needs the most bytes there are. */
   private static final List<String> LETTERS = List.of("<", "\u2028", "\uD83D\uDE02", "\"");

   private static String full(String letter, int length) {
      return "x" + letter.repeat(length - 2) + "x";
   }

   private static void fits(JsonObject answer) {
      int bytes = AppChannel.bytes(answer).length;
      assertTrue(bytes < Messenger.MAX_MESSAGE_SIZE, bytes + " bytes");
      assertTrue(bytes < 1048576, bytes + " bytes is more than the phone reads");
   }

   @Test void newsAndReports(@TempDir Path root) throws Exception {
      for (String letter : LETTERS) {
         Path folder = root.resolve(Integer.toHexString(letter.hashCode()));
         PhonePlugin plugin = mock(PhonePlugin.class);
         Store store = new Store(folder, Logger.getAnonymousLogger());
         try (var bukkit = mockStatic(Bukkit.class)) {
            Player op = mock(Player.class);
            when(op.hasPermission(anyString())).thenReturn(true);
            bukkit.when(() -> Bukkit.getPlayer(OP)).thenReturn(op);
            when(plugin.store()).thenReturn(store);
            when(plugin.app()).thenReturn(mock(AppChannel.class));
            when(plugin.zone()).thenReturn(ZoneOffset.UTC);
            when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
            News news = new News(plugin, folder);
            Reports reports = new Reports(plugin, folder);
            JsonObject report = new JsonObject();
            report.addProperty("text", full(letter, 500));
            JsonArray mods = new JsonArray(), errors = new JsonArray();
            for (int i = 0; i < 128; i++) mods.add(full(letter, 120));
            for (int i = 0; i < 10; i++) errors.add(full(letter, 160));
            report.add("mods", mods); report.add("errors", errors);
            for (int i = 0; i < 45; i++) {
               assertNull(news.post(OP, full(letter, 60), full(letter, 500)));
               assertNull(reports.add(new UUID(9L, i), report));
            }

            fits(news.list(OP)); fits(reports.list());
            assertEquals(30, news.list(OP).getAsJsonArray("news").size());
            assertEquals(40, reports.list().getAsJsonArray("reports").size());
            long newest = reports.list().getAsJsonArray("reports").get(0).getAsJsonObject().get("time").getAsLong();
            fits(reports.open(newest));
            store.close();
            Reports again = new Reports(plugin, folder);
            assertEquals(45, again.count(), "every report is there after a restart");
            assertEquals(128, again.open(newest).getAsJsonObject("report").getAsJsonArray("mods").size());
            assertEquals(30, new News(plugin, folder).list(OP).getAsJsonArray("news").size());
         } finally {
            store.close();
         }
      }
   }
}
