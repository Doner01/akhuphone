package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Logger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class LeadersTest {
   @TempDir Path folder;
   PhonePlugin plugin;
   Store store;
   Leaders leaders;
   UUID me = new UUID(1, 1);
   @BeforeEach void start() throws Exception {
      plugin = mock(PhonePlugin.class);
      when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
      store = new Store(folder.resolve("legacy"), Logger.getAnonymousLogger());
      when(plugin.store()).thenReturn(store);
      store.person(me).name = "Ann";
      leaders = new Leaders(plugin, folder);
   }
   @AfterEach void close() { store.close(); }
   JsonObject put(String game, String number) {
      return leaders.request(me, JsonParser.parseString("{\"game\":\"" + game + "\",\"score\":" + number + "}").getAsJsonObject(), true);
   }
   long own(String game) { return leaders.list(me, game).getAsJsonObject("own").get("score").getAsLong(); }
   @Test void bestOnlyAndMinesRunInTheOtherDirection() {
      put("snake", "9"); put("snake", "8"); assertEquals(9, own("snake"));
      put("snake", "12"); assertEquals(12, own("snake"));
      put("mines", "50"); put("mines", "60"); assertEquals(50, own("mines"));
      put("mines", "40"); assertEquals(40, own("mines"));
   }
   @Test void refusesUnknownChessAndNonWholeOrOutOfRangeValues() {
      for (String invalid : new String[]{"0", "-1", "1.5", "\"3\"", "true", "null", "1e3", "99999999999999999999"}) {
         assertTrue(put("snake", invalid).has("error"), invalid);
      }
      assertTrue(put("hacked", "1").has("error"));
      assertTrue(put("chess", "1").has("error"));
      for (var limit : Leaders.LIMITS.entrySet()) {
         assertFalse(put(limit.getKey(), String.valueOf(limit.getValue())).has("error"), limit.toString());
         assertTrue(put(limit.getKey(), String.valueOf(limit.getValue() + 1)).has("error"));
      }
   }
   @Test void restartPreservesSavedNamesAndDoesNotTouchLegacyFiles() throws Exception {
      Path old = folder.resolve("legacy/untouched"); Files.writeString(old, "old chats and photos");
      put("snake", "10"); put("mines", "50");
      leaders = new Leaders(plugin, folder);
      assertEquals(10, own("snake")); assertEquals(50, own("mines"));
      assertEquals("Ann", leaders.list(me, "snake").getAsJsonObject("own").get("name").getAsString());
      assertEquals("old chats and photos", Files.readString(old));
      assertFalse(Files.list(folder).anyMatch(p -> p.toString().endsWith(".tmp")));
   }
   @Test void damagedAndOversizedFilesAreSetAsideWithoutPartialRecords() throws Exception {
      put("snake", "10");
      Files.writeString(folder.resolve("leaders.json"), "{not json");
      leaders = new Leaders(plugin, folder);
      assertTrue(Files.exists(folder.resolve("leaders.json.bad")));
      assertTrue(leaders.list(me, "snake").getAsJsonArray("leaders").isEmpty());
      Files.write(folder.resolve("leaders.json"), new byte[Leaders.MAX_BYTES + 1]);
      leaders = new Leaders(plugin, folder);
      assertFalse(Files.exists(folder.resolve("leaders.json")));
   }
   @Test void tiesKeepFirstAchievementAndOwnPlaceOutsideTenIsIncluded() throws Exception {
      for (int i = 2; i <= 13; i++) leaders.best(new UUID(i, i), "Player" + i, "snake", 20);
      leaders.best(me, "Ann", "snake", 19);
      JsonObject list = leaders.list(me, "snake");
      assertEquals(10, list.getAsJsonArray("leaders").size());
      assertEquals(new UUID(2, 2).toString(), list.getAsJsonArray("leaders").get(0).getAsJsonObject().get("id").getAsString());
      assertEquals(13, list.getAsJsonObject("own").get("place").getAsInt());
      put("snake", "20"); put("snake", "20");
      assertEquals(13, leaders.list(me, "snake").getAsJsonObject("own").get("place").getAsInt());
      leaders = new Leaders(plugin, folder);
      assertEquals(13, leaders.list(me, "snake").getAsJsonObject("own").get("place").getAsInt());
   }
   @Test void chessOutcomeIsIdempotentAcrossRestartAndNewGameAddsOne() throws Exception {
      String pair = me + "_" + new UUID(2, 2), game = UUID.randomUUID().toString();
      leaders.win(pair, game, me); leaders.win(pair, game, me); assertEquals(1, own("chess"));
      leaders = new Leaders(plugin, folder); leaders.win(pair, game, me); assertEquals(1, own("chess"));
      leaders.win(pair, UUID.randomUUID().toString(), me); assertEquals(2, own("chess"));
   }
}
