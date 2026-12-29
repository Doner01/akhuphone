package uz.akhu.phone;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** A group chat that players made. The chat of the whole server is not one of these. */
final class Group {
   final UUID id;
   String name;
   UUID owner;
   /** Members and when they joined, in milliseconds. A member sees only what was written since. */
   final Map<UUID, Long> members = new LinkedHashMap<>();

   Group(UUID id, String name, UUID owner) {
      this.id = id;
      this.name = name;
      this.owner = owner;
   }
}
