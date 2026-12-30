package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MapLocationsTest {
   @Test void onlyMutualUnblockedOptedInFriendsMayReadLocation() {
      UUID a = UUID.randomUUID(), b = UUID.randomUUID();
      assertTrue(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(),Set.of(),false));
      assertFalse(MapLocations.allowed(a,b,Set.of(),Set.of(a),Set.of(),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(),Set.of(),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(b),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(),Set.of(a),true));
   }

   @Test void sharingStartsOffPersistsAndRevocationTakesEffectImmediately(@TempDir Path folder) throws Exception {
      UUID a = UUID.randomUUID(), b = UUID.randomUUID();
      PhonePlugin plugin = mock(PhonePlugin.class);
      World world = mock(World.class);
      Player ann = mock(Player.class), bob = mock(Player.class);
      when(ann.getUniqueId()).thenReturn(a);
      when(bob.getUniqueId()).thenReturn(b);
      when(ann.getWorld()).thenReturn(world);
      when(bob.getWorld()).thenReturn(world);
      when(bob.getLocation()).thenReturn(new Location(world, 12, 80, 34));
      when(plugin.ready(bob)).thenReturn(true);
      when(plugin.visible(b)).thenReturn(true);
      Store store = new Store(folder.resolve("store"), Logger.getAnonymousLogger());
      try (var bukkit = mockStatic(Bukkit.class)) {
         when(plugin.store()).thenReturn(store);
         store.person(a).friends.add(b);
         store.person(b).friends.add(a);
         bukkit.when(() -> Bukkit.getPlayer(b)).thenReturn(bob);
         bukkit.when(() -> Bukkit.getPlayer(a)).thenReturn(ann);
         MapLocations map = new MapLocations(plugin, folder);
         assertFalse(map.view(bob, new JsonObject()).get("sharing").getAsBoolean());
         assertTrue(map.view(ann, new JsonObject()).getAsJsonArray("friends").isEmpty());
         JsonObject yes = new JsonObject();
         yes.addProperty("share", true);
         map.view(bob, yes);
         map = new MapLocations(plugin, folder);
         assertEquals(1, map.view(ann, new JsonObject()).getAsJsonArray("friends").size());
         store.person(b).friends.clear();
         assertTrue(map.view(ann, new JsonObject()).getAsJsonArray("friends").isEmpty());
         JsonObject no = new JsonObject();
         no.addProperty("share", false);
         map.view(bob, no);
         assertFalse(new MapLocations(plugin, folder).view(bob, new JsonObject()).get("sharing").getAsBoolean());
      } finally {
         store.close();
      }
   }

   @Test void failedOptInDoesNotEnableSharing(@TempDir Path folder) throws Exception {
      PhonePlugin plugin = mock(PhonePlugin.class);
      Player player = mock(Player.class);
      UUID id = UUID.randomUUID();
      when(player.getUniqueId()).thenReturn(id);
      Store store = new Store(folder.resolve("store"), Logger.getAnonymousLogger());
      try {
         when(plugin.store()).thenReturn(store);
         MapLocations map = new MapLocations(plugin, folder);
         Files.createDirectory(folder.resolve("location-sharing.tmp"));
         JsonObject yes = new JsonObject();
         yes.addProperty("share", true);
         assertThrows(java.io.IOException.class, () -> map.view(player, yes));
         assertFalse(map.view(player, new JsonObject()).get("sharing").getAsBoolean());
      } finally {
         store.close();
      }
   }
}
