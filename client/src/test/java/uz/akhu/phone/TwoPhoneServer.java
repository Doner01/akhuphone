package uz.akhu.phone;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import io.papermc.paper.registry.RegistryAccess;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiConsumer;
import java.util.logging.Logger;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicesManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Assertions;
import org.mockito.MockedStatic;

/**
 * Only the Paper host is replaced. AppChannel, Calls, Friends, Groups, Store,
 * VoiceChannel, Relay and PhonePlugin's messaging/privacy methods are real.
 * A queue models Paper's main thread: phone executor and HTTP threads never run Bukkit code.
 */
public final class TwoPhoneServer implements AutoCloseable {
   public static final String APP = "akhuphone:app", PHOTO = "akhuphone:photo",
      VIDEO = "akhuphone:video", VOICE = "akhuphone:voice", TOKEN = "akhuphone:token";
   private final PhonePlugin plugin = mock(PhonePlugin.class, CALLS_REAL_METHODS);
   private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
   private final MockedStatic<RegistryAccess> registries = mockStatic(RegistryAccess.class);
   private final Queue<Runnable> main = new ConcurrentLinkedQueue<>();
   private final Map<UUID, Player> players = new LinkedHashMap<>();
   private final Map<UUID, BiConsumer<String, byte[]>> receivers = new HashMap<>();
   private final List<String> errors = new ArrayList<>();
   private final Map<UUID, Integer> hellos = new HashMap<>();
   private final Map<UUID, Integer> tokens = new HashMap<>();
   private final World world = mock(World.class);
   private volatile boolean together;
   private final Set<UUID> operators = new HashSet<>();
   private final Map<UUID, Location> deaths = new HashMap<>();
   private final HttpServer http;
   private final Store store;
   private final AppChannel channel;
   private final Calls calls;
   private final VoiceChannel voice;
   private final Relay relay;

   public TwoPhoneServer(Path folder) throws Exception {
      // Paper's Sound constants need a registry even though no real sound hardware is used.
      RegistryAccess access = mock(RegistryAccess.class, invocation -> {
         if (!invocation.getMethod().getName().equals("getRegistry")) return null;
         return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{org.bukkit.Registry.class},
            (proxy, method, args) -> {
               if (method.getName().equals("get") || method.getName().equals("getOrThrow")) {
                  return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Sound.class},
                     (sound, operation, values) -> operation.getName().equals("toString") ? "test sound" : null);
               }
               if (method.getName().equals("iterator")) return Collections.emptyIterator();
               return null;
            });
      });
      registries.when(RegistryAccess::registryAccess).thenReturn(access);
      Server host = mock(Server.class, RETURNS_DEEP_STUBS);
      doReturn(host).when(plugin).getServer();
      doReturn(folder.toFile()).when(plugin).getDataFolder();
      doReturn(Logger.getAnonymousLogger()).when(plugin).getLogger();
      doReturn(true).when(plugin).isEnabled();
      doAnswer(c -> c.getArgument(0) != null && players.containsValue(c.getArgument(0))).when(plugin).ready(any());
      doAnswer(c -> players.containsKey(c.getArgument(0))).when(plugin).visible(any());
      doReturn(true).when(plugin).worldSounds();
      doNothing().when(plugin).refresh(any());
      doAnswer(c -> { main.add(c.getArgument(0)); return null; }).when(plugin).main(any());
      Phone phone = mock(Phone.class);
      doReturn(phone).when(plugin).phone(any(Player.class));
      doReturn(phone).when(plugin).phone(any(UUID.class));
      BukkitScheduler scheduler = mock(BukkitScheduler.class);
      // Relay HTTP threads are not covered by Mockito's thread-local static mock.
      // Give those threads the same fake host, without starting a Paper server.
      when(host.getScheduler()).thenReturn(scheduler);
      Field hostField = Bukkit.class.getDeclaredField("server");
      hostField.setAccessible(true); hostField.set(null, host);
      bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
      bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(c -> List.copyOf(players.values()));
      when(scheduler.runTaskLater(any(), any(Runnable.class), anyLong())).thenAnswer(c -> {
         main.add(c.getArgument(1)); return null;
      });
      when(scheduler.callSyncMethod(any(), any())).thenAnswer(c -> {
         Callable<?> work = c.getArgument(1);
         CompletableFuture<Object> result = new CompletableFuture<>();
         main.add(() -> {
            try { result.complete(work.call()); } catch (Throwable e) { result.completeExceptionally(e); }
         });
         return result;
      });
      http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
      ServicesManager services = mock(ServicesManager.class);
      when(services.load(HttpServer.class)).thenReturn(http);
      bukkit.when(Bukkit::getServicesManager).thenReturn(services);
      doReturn(folder.toFile()).when(plugin).getDataFolder();
      store = new Store(folder, Logger.getAnonymousLogger());
      channel = new AppChannel(plugin);
      calls = new Calls(plugin);
      voice = new VoiceChannel(plugin);
      set("store", store); set("app", channel); set("calls", calls); set("voice", voice);
      set("friends", new Friends(plugin)); set("groups", new Groups(plugin));
      doReturn(java.time.ZoneId.of("Asia/Tashkent")).when(plugin).zone();
      set("locations", new MapLocations(plugin, folder)); set("features", new Features(plugin, folder));
      relay = new Relay(plugin);
      set("relay", relay);
      http.start();
   }

   private void set(String name, Object value) throws Exception {
      Field f = PhonePlugin.class.getDeclaredField(name);
      f.setAccessible(true); f.set(plugin, value);
   }

   public URI address() { return URI.create("http://localhost:" + http.getAddress().getPort() + "/phone/"); }

   public void join(UUID id, String name, BiConsumer<String, byte[]> receiver) {
      Player player = mock(Player.class);
      when(player.hasPermission(anyString())).thenAnswer(c -> operators.contains(id));
      World own = mock(World.class);
      when(own.getEnvironment()).thenReturn(World.Environment.NORMAL);
      when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
      when(player.getUniqueId()).thenReturn(id);
      when(player.getName()).thenReturn(name);
      when(player.getWorld()).thenAnswer(c -> together ? world : own);
      when(player.getLocation()).thenAnswer(c -> new Location(world, 12.5, 64, -3));
      when(player.getLastDeathLocation()).thenAnswer(c -> deaths.get(id));
      when(player.isOnline()).thenAnswer(c -> players.containsKey(id));
      when(player.canSee(any(Player.class))).thenReturn(true);
      when(player.getListeningPluginChannels()).thenReturn(Set.of(APP, PHOTO, VIDEO, VOICE, TOKEN, "akhuphone:state"));
      doAnswer(c -> {
         String kind = c.getArgument(1);
         byte[] data = c.getArgument(2);
         Assertions.assertTrue(data.length <= 32766, "Paper plugin message limit");
         if (kind.equals(APP)) {
            JsonObject json = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
            if (json.has("error")) errors.add(json.get("error").getAsString());
            if (old) {
               json = asOld(json);
               if (json == null) return null;
               data = json.toString().getBytes(StandardCharsets.UTF_8);
            }
         }
         receivers.get(id).accept(kind, data.clone());
         return null;
      }).when(player).sendPluginMessage(any(), anyString(), any());
      players.put(id, player); receivers.put(id, receiver);
      store.person(id).name = name;
      bukkit.when(() -> Bukkit.getPlayer(id)).thenAnswer(c -> players.get(id));
      OfflinePlayer offline = mock(OfflinePlayer.class);
      bukkit.when(() -> Bukkit.getOfflinePlayer(id)).thenReturn(offline);
      channel.tick();
   }

   private static final Set<String> OLD_ORDERS = Set.of("hello", "chats", "people", "open", "seen", "typing", "where", "hold", "friends", "friend", "block",
      "privacy", "delete", "calls", "group-new", "group", "group-add", "group-remove", "send", "photo", "get", "quiet", "call", "answer", "hangup", "mute",
      "camera", "noise");
   private static final Set<String> OLD_EVENTS = Set.of("call", "online", "message", "read", "friends", "deleted", "gone", "noise", "typing", "hold", "note", "open");
   private static final Set<String> OLD_LINE = Set.of("time", "from", "mine", "kind", "text");
   private boolean old;
   private final List<String> unknown = new ArrayList<>();

   /** From now on phones meet the orders and answers of the 2.0.0 plugin. */
   public void old() { old = true; }
   /** Orders that the 2.0.0 plugin does not know. */
   public List<String> unknown() { return List.copyOf(unknown); }

   private static JsonObject asOld(JsonObject json) {
      if (json.has("event") && !OLD_EVENTS.contains(json.get("event").getAsString())) return null;
      if (json.has("version")) {
         json.addProperty("version", 6);
         json.keySet().retainAll(Set.of("n", "me", "name", "quiet", "seen", "version", "holds"));
      }
      if (json.has("line")) json.getAsJsonObject("line").keySet().retainAll(OLD_LINE);
      if (json.has("lines")) json.getAsJsonArray("lines").forEach(line -> line.getAsJsonObject().keySet().retainAll(OLD_LINE));
      return json;
   }

   /** Models a network delivery, preserving the order sent by each mod. */
   public void send(UUID from, String kind, byte[] bytes) {
      byte[] data = bytes.clone();
      main.add(() -> {
         Player player = players.get(from);
         if (player == null) return;
         if (kind.equals(TOKEN)) {
            relay.onPluginMessageReceived(kind, player, data);
            tokens.merge(from, 1, Integer::sum);
         }
         else if (kind.equals(VOICE)) voice.onPluginMessageReceived(kind, player, data);
         else {
            if (kind.equals(APP)) {
               JsonObject json = JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
               if ("people".equals(json.get("do").getAsString())) hellos.merge(from, 1, Integer::sum);
               if (old && !OLD_ORDERS.contains(json.get("do").getAsString())) {
                  unknown.add(json.get("do").getAsString());
                  JsonObject no = new JsonObject();
                  no.addProperty("error", "This needs a newer server.");
                  no.add("n", json.get("n"));
                  receivers.get(from).accept(APP, no.toString().getBytes(StandardCharsets.UTF_8));
                  return;
               }
            }
            channel.onPluginMessageReceived(kind, player, data);
         }
      });
   }

   public void step() {
      // Work queued during this step runs on the next tick, as on Paper.
      int count = main.size();
      for (int i = 0; i < count; i++) {
         Runnable work = main.poll(); if (work != null) work.run();
      }
      calls.tick(); channel.tick(); voice.tick(); relay.tick();
   }

   public int hellos(UUID id) { return hellos.getOrDefault(id, 0); }
   public int tokens(UUID id) { return tokens.getOrDefault(id, 0); }
   public List<String> errors() { return List.copyOf(errors); }
   public int unread(UUID who, UUID chat) { return store.unread(who, chat); }
   public int messages(UUID who, UUID chat) { return store.chat(who, chat).size(); }
   public boolean hearing(UUID who) { return calls.hearing.containsKey(who); }
   public void leave(UUID id) {
      calls.end(id, "Call ended");
      channel.quit(id); voice.quit(id); relay.quit(id); players.remove(id);
   }
   /** Players stand far from each other until they are put into one world. */
   public void together() { together = true; }
   public void died(UUID id, int x, int y, int z) { deaths.put(id, new Location(world, x, y, z)); }
   public void operator(UUID id) { operators.add(id); }
   /** Writes many messages at once, as a long chat has them. */
   public void fill(UUID from, UUID to, int count) {
      for (int i = 0; i < count; i++) store.add(to, from, 't', "line " + i);
   }
   public void legacy(UUID id) {
      send(id, APP, "{\"do\":\"hello\",\"n\":-1,\"v\":1}".getBytes(StandardCharsets.UTF_8));
   }
   @Override public void close() {
      relay.stop(); http.stop(0); store.close(); registries.close(); bukkit.close();
      try {
         Field f = Bukkit.class.getDeclaredField("server");
         f.setAccessible(true); f.set(null, null);
      } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
      // The mocks keep each other, both phones and all their pictures in memory for ever otherwise.
      framework().clearInlineMocks();
   }
}
