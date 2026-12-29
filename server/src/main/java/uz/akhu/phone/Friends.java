package uz.akhu.phone;

import java.util.UUID;

/** Friend requests, friends and blocking. Methods return the reason why something did not work, or null. */
final class Friends {
   static final int MOST = 200;
   static final int WAITING = 50;
   private final PhonePlugin plugin;

   Friends(PhonePlugin plugin) {
      this.plugin = plugin;
   }

   private Store.Person person(UUID id) {
      return this.plugin.store().person(id);
   }

   private String name(UUID id) {
      return this.plugin.store().name(id);
   }

   private void save(UUID... all) {
      for (UUID id : all) {
         this.plugin.store().save(id);
      }
   }

   String ask(UUID me, UUID who) {
      if (me.equals(who) || !this.plugin.store().knows(who)) {
         return "This player is not known.";
      } else if (this.person(me).friends.contains(who)) {
         return this.name(who) + " is your friend already.";
      } else if (this.plugin.blockade(me, who) != null) {
         return this.plugin.blockade(me, who);
      } else if (this.person(me).asked.contains(who)) {
         return this.accept(me, who);
      } else if (this.person(who).asked.contains(me)) {
         return "You asked " + this.name(who) + " already.";
      } else if (this.person(who).asked.size() >= WAITING) {
         return this.name(who) + " has too many friend requests.";
      } else {
         this.person(who).asked.add(me);
         this.save(who);
         this.plugin.app().friends(who, me, "ask");
         return null;
      }
   }

   String accept(UUID me, UUID who) {
      if (!this.person(me).asked.contains(who)) {
         return "This request is gone.";
      } else if (this.person(me).friends.size() >= MOST || this.person(who).friends.size() >= MOST) {
         return "A player has " + MOST + " friends at most.";
      } else {
         this.person(me).asked.remove(who);
         this.person(who).asked.remove(me);
         this.person(me).friends.add(who);
         this.person(who).friends.add(me);
         this.save(me, who);
         this.plugin.app().friends(who, me, "yes");
         return null;
      }
   }

   /** Declines a request, takes an own request back, or ends a friendship. The other one is not told. */
   void remove(UUID me, UUID who) {
      boolean mine = this.person(me).asked.remove(who) | this.person(me).friends.remove(who);
      boolean theirs = this.person(who).asked.remove(me) | this.person(who).friends.remove(me);
      if (mine) {
         this.save(me);
      }

      if (theirs) {
         this.save(who);
      }

      if (mine || theirs) {
         this.plugin.app().friends(who, me, "gone");
      }
   }

   /** Returns whether something changed. */
   boolean block(UUID me, UUID who, boolean yes) {
      if (yes ? !this.person(me).blocked.add(who) : !this.person(me).blocked.remove(who)) {
         return false;
      } else {
         if (yes) {
            this.remove(me, who);
            Calls.Call call = this.plugin.calls().of(me);
            if (call != null && call.other(me).id.equals(who)) {
               this.plugin.calls().end(me, "Call ended");
            }
         }

         this.save(me);
         return true;
      }
   }
}
