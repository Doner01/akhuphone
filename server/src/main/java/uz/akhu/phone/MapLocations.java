package uz.akhu.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Opt-in location sharing, filtered on every read rather than cached after friendship changes. */
final class MapLocations {
   private final PhonePlugin plugin;
   private final Path file;
   private final Set<UUID> sharing = new HashSet<>();

   MapLocations(PhonePlugin plugin, Path folder) {
      this.plugin = plugin;
      this.file = folder.resolve("location-sharing.txt");
      try {
         if (Files.exists(this.file) && Files.size(this.file) <= 1_000_000) {
            for (String line : Files.readAllLines(this.file).stream().limit(20000).toList()) {
               try { this.sharing.add(UUID.fromString(line)); }
               catch (IllegalArgumentException ignored) { }
            }
         }
      } catch (IOException e) {
         // Nobody is shown then. That must not stop the chats.
         this.sharing.clear();
         plugin.getLogger().warning("Nobody shares a location, because location-sharing.txt cannot be read: " + e);
      }
   }

   JsonObject view(Player reader, JsonObject request) throws IOException {
      UUID id = reader.getUniqueId();
      if (request.has("share")) {
         if (!request.get("share").isJsonPrimitive() || !request.getAsJsonPrimitive("share").isBoolean())
            throw new IllegalArgumentException("Invalid location setting.");
         boolean on = request.get("share").getAsBoolean();
         if (on && this.sharing.size() >= 20000 && !this.sharing.contains(id))
            throw new IllegalArgumentException("Location sharing is full.");
         boolean changed = on ? this.sharing.add(id) : this.sharing.remove(id);
         if (changed) {
            try { this.save(); }
            catch (IOException e) {
               if (on) this.sharing.remove(id); else this.sharing.add(id);
               throw e;
            }
         }
      }
      JsonObject result = new JsonObject();
      result.addProperty("sharing", this.sharing.contains(id));
      JsonArray friends = new JsonArray();
      Store store = this.plugin.store();
      for (UUID friend : store.person(id).friends.stream().limit(500).toList()) {
         Player player = Bukkit.getPlayer(friend);
         if (!allowed(id, friend, store.person(id).friends, store.person(friend).friends,
            store.person(id).blocked, store.person(friend).blocked, this.sharing.contains(friend))) continue;
         if (player == null || !this.plugin.ready(player) || !this.plugin.visible(friend)
            || !reader.getWorld().equals(player.getWorld())) continue;
         JsonObject point = new JsonObject();
         point.addProperty("id", friend.toString());
         point.addProperty("name", store.name(friend));
         point.addProperty("x", player.getLocation().getBlockX());
         point.addProperty("z", player.getLocation().getBlockZ());
         friends.add(point);
      }
      result.add("friends", friends);
      return result;
   }

   static boolean allowed(UUID reader, UUID other, Set<UUID> mine, Set<UUID> theirs,
      Set<UUID> myBlocks, Set<UUID> theirBlocks, boolean on) {
      return on && !reader.equals(other) && mine.contains(other) && theirs.contains(reader)
         && !myBlocks.contains(other) && !theirBlocks.contains(reader);
   }

   private void save() throws IOException {
      Files.createDirectories(this.file.getParent());
      Path temporary = this.file.resolveSibling("location-sharing.tmp");
      Files.write(temporary, this.sharing.stream().map(UUID::toString).sorted().toList());
      try { Files.move(temporary, this.file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
      catch (java.nio.file.AtomicMoveNotSupportedException e) {
         Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
      }
   }
}
