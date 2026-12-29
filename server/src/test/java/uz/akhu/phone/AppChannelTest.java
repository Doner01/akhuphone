package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

/** Talks to the plugin in the words of the mod. */
class AppChannelTest {
   private final UUID ann = new UUID(1L, 1L);
   private final UUID bob = new UUID(2L, 2L);
   private final PhonePlugin plugin = mock(PhonePlugin.class, CALLS_REAL_METHODS);
   private final Map<UUID, List<JsonObject>> got = new HashMap<>();
   private final Map<UUID, Player> players = new HashMap<>();
   private MockedStatic<Bukkit> bukkit;
   private Store store;
   private AppChannel app;

   private static void set(Class<?> type, Object on, String name, Object value) throws Exception {
      Field field = type.getDeclaredField(name);
      field.setAccessible(true);
      field.set(on, value);
   }

   @BeforeEach
   void start(@TempDir Path folder) throws Exception {
      this.store = new Store(folder, Logger.getAnonymousLogger());
      this.bukkit = mockStatic(Bukkit.class);
      doReturn(mock(Server.class, RETURNS_DEEP_STUBS)).when(this.plugin).getServer();
      doReturn(true).when(this.plugin).ready(any());
      doReturn(true).when(this.plugin).visible(any());
      Phone phone = mock(Phone.class);
      doReturn(phone).when(this.plugin).phone(any(Player.class));
      doReturn(phone).when(this.plugin).phone(any(UUID.class));
      this.app = new AppChannel(this.plugin);
      set(PhonePlugin.class, this.plugin, "store", this.store);
      set(PhonePlugin.class, this.plugin, "app", this.app);
      set(PhonePlugin.class, this.plugin, "groups", new Groups(this.plugin));
      set(PhonePlugin.class, this.plugin, "calls", new Calls(this.plugin));
      this.join(this.ann, "Ann");
      this.join(this.bob, "Bob");
      this.bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.copyOf(this.players.values()));
      this.app.tick();
      this.got.values().forEach(List::clear);
   }

   private void join(UUID id, String name) {
      Player player = mock(Player.class);
      World world = mock(World.class);
      when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
      when(player.getUniqueId()).thenReturn(id);
      when(player.getName()).thenReturn(name);
      when(player.getLocation()).thenReturn(new Location(world, 10.5, 64.0, -3.5));
      when(player.getListeningPluginChannels()).thenReturn(Set.of("akhuphone:app"));
      this.got.put(id, new ArrayList<>());
      doAnswer(call -> this.got.get(id).add(JsonParser.parseString(new String(call.<byte[]>getArgument(2), StandardCharsets.UTF_8)).getAsJsonObject()))
         .when(player)
         .sendPluginMessage(any(), anyString(), any());
      this.store.person(id).name = name;
      this.players.put(id, player);
      this.bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
   }

   @AfterEach
   void stop() {
      this.bukkit.close();
      this.store.close();
   }

   private JsonObject ask(UUID who, String json) {
      this.app.onPluginMessageReceived("akhuphone:app", this.players.get(who), ("{\"n\":7," + json.replace('\'', '"') + "}").getBytes(StandardCharsets.UTF_8));
      return this.got.get(who).stream().filter(o -> o.has("n")).reduce((a, b) -> b).orElseThrow();
   }

   private JsonObject event(UUID who, String name) {
      return this.got.get(who).stream().filter(o -> o.has("event") && o.get("event").getAsString().equals(name)).reduce((a, b) -> b).orElse(null);
   }

   @Test
   void typingReadingAndDeletingReachTheOtherOne() {
      this.ask(this.ann, "'do':'typing','chat':'" + this.bob + "'");
      assertEquals(this.ann.toString(), this.event(this.bob, "typing").get("chat").getAsString());
      assertFalse(this.ask(this.ann, "'do':'send','to':'" + this.bob + "','text':'hello'").has("error"));
      assertEquals("hello", this.event(this.bob, "message").getAsJsonObject("line").get("text").getAsString());
      this.ask(this.bob, "'do':'seen','chat':'" + this.ann + "'");
      long time = this.event(this.ann, "read").get("time").getAsLong();
      assertEquals(time, this.ask(this.ann, "'do':'open','chat':'" + this.bob + "'").get("read").getAsLong());
      assertTrue(this.ask(this.bob, "'do':'delete','chat':'" + this.ann + "','time':" + time).has("error"));
      assertFalse(this.ask(this.ann, "'do':'delete','chat':'" + this.bob + "','time':" + time).has("error"));
      assertEquals(this.ann.toString(), this.event(this.bob, "deleted").get("chat").getAsString());
      assertEquals(this.bob.toString(), this.event(this.ann, "deleted").get("chat").getAsString());
   }

   @Test
   void groupFromStartToEnd() {
      JsonObject made = this.ask(this.ann, "'do':'group-new','name':'Castle','members':['" + this.bob + "']");
      String group = made.get("chat").getAsString();
      assertEquals("Castle", this.event(this.bob, "message").get("name").getAsString());
      assertFalse(this.ask(this.bob, "'do':'send','to':'" + group + "','text':'hi all'").has("error"));
      assertEquals(group, this.event(this.ann, "message").get("chat").getAsString());
      JsonObject info = this.ask(this.bob, "'do':'group','chat':'" + group + "'");
      assertEquals(2, info.getAsJsonArray("members").size());
      assertFalse(info.get("mine").getAsBoolean());
      assertTrue(this.ask(this.bob, "'do':'group-remove','chat':'" + group + "','who':'" + this.ann + "'").has("error"));
      assertFalse(this.ask(this.ann, "'do':'group-remove','chat':'" + group + "','who':'" + this.bob + "'").has("error"));
      assertEquals(group, this.event(this.bob, "gone").get("chat").getAsString());
      assertTrue(this.ask(this.bob, "'do':'open','chat':'" + group + "'").has("error"));
   }

   @Test
   void placeComesFromTheServer() {
      assertFalse(this.ask(this.ann, "'do':'where','to':'" + this.bob + "','text':'fake'").has("error"));
      JsonObject line = this.event(this.bob, "message").getAsJsonObject("line");
      assertEquals("l", line.get("kind").getAsString());
      assertEquals("Nether 10 64 -4", line.get("text").getAsString().replaceAll(" +", " "));
   }

   @Test
   void nonsenseIsRefused() {
      for (String json : List.of("'do':'group-new'", "'do':'group','chat':'" + this.bob + "'", "'do':'delete'", "'do':'typing','chat':'x'", "'do':'group-add','chat':'" + this.bob + "','who':'" + this.ann + "'")) {
         assertTrue(this.ask(this.ann, json).has("error"), json);
      }
   }

   @Test
   void blockedPlayersSeeNoTyping() {
      this.store.person(this.bob).blocked.add(this.ann);
      this.ask(this.ann, "'do':'typing','chat':'" + this.bob + "'");
      assertNull(this.event(this.bob, "typing"));
      assertTrue(this.ask(this.ann, "'do':'where','to':'" + this.bob + "'").has("error"));
   }
}
