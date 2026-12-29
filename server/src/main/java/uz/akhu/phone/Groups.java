package uz.akhu.phone;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Making and changing group chats. Every method that can fail returns the reason in words, or null when it worked. */
final class Groups {
   static final int MEMBERS = 20;
   static final int OWNED = 10;
   static final int NAME = 24;
   private final PhonePlugin plugin;

   Groups(PhonePlugin plugin) {
      this.plugin = plugin;
   }

   private Store store() {
      return this.plugin.store();
   }

   static String clean(String name) {
      String text = name.replaceAll("[[\\p{Cc}\\p{Cf}§]&&[^\\x{200D}]]", " ").strip();
      return text.codePointCount(0, text.length()) > NAME ? text.substring(0, text.offsetByCodePoints(0, NAME)).strip() : text;
   }

   /** Why this group cannot be made, or null. */
   String problem(UUID me, String name, Set<UUID> others) {
      if (clean(name).isEmpty()) {
         return "The group needs a name.";
      } else if (others.isEmpty()) {
         return "Choose at least one player.";
      } else if (others.size() >= MEMBERS) {
         return "A group has " + MEMBERS + " members at most.";
      } else if (this.store().groupsOf(me).stream().filter(group -> group.owner.equals(me)).count() >= OWNED) {
         return "You have " + OWNED + " groups already.";
      } else {
         return others.stream().map(id -> this.cannotJoin(me, id)).filter(why -> why != null).findFirst().orElse(null);
      }
   }

   private String cannotJoin(UUID me, UUID who) {
      return !this.store().knows(who) || who.equals(me) ? "This player is not known." : this.plugin.refusal(me, who);
   }

   UUID create(UUID me, String name, Set<UUID> others) {
      Group group = new Group(UUID.randomUUID(), clean(name), me);
      long now = System.currentTimeMillis();
      group.members.put(me, now);
      new LinkedHashSet<>(others).forEach(id -> group.members.put(id, now));
      this.store().put(group);
      this.tell(group, me, this.store().name(me) + " made the group");
      return group.id;
   }

   String add(UUID me, UUID id, UUID who) {
      Group group = this.store().group(id);
      if (group == null || !group.members.containsKey(me)) {
         return "You are not in this group.";
      } else if (group.members.containsKey(who)) {
         return this.store().name(who) + " is in the group already.";
      } else if (group.members.size() >= MEMBERS) {
         return "A group has " + MEMBERS + " members at most.";
      } else {
         String why = this.cannotJoin(me, who);
         if (why == null) {
            group.members.put(who, System.currentTimeMillis());
            this.store().put(group);
            this.tell(group, me, this.store().name(me) + " added " + this.store().name(who));
         }

         return why;
      }
   }

   /** Leaves the group, or puts somebody else out of it, which only the owner can. */
   String remove(UUID me, UUID id, UUID who) {
      Group group = this.store().group(id);
      if (group == null || !group.members.containsKey(me) || !group.members.containsKey(who)) {
         return "You are not in this group.";
      } else if (!me.equals(who) && !group.owner.equals(me)) {
         return "Only the owner of the group can do that.";
      } else {
         group.members.remove(who);
         if (group.members.isEmpty()) {
            this.store().drop(group);
         } else {
            if (group.owner.equals(who)) {
               group.owner = group.members.keySet().iterator().next();
            }

            this.store().put(group);
            this.tell(group, me, this.store().name(who) + (me.equals(who) ? " left" : " was removed"));
         }

         this.plugin.app().gone(who, id);
         return null;
      }
   }

   private void tell(Group group, UUID by, String text) {
      Store.Message line = this.store().add(group.id, by, 's', text);
      for (UUID member : List.copyOf(group.members.keySet())) {
         Player player = Bukkit.getPlayer(member);
         if (player != null && this.plugin.ready(player)) {
            this.plugin.app().message(player, group.id, line);
         }
      }
   }
}
