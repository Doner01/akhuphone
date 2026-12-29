package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** The profile of a player, and the friend requests at the top of People. */
final class FriendPages {
   static final int ROW = 90;
   private final Phone phone;

   FriendPages(Phone phone) {
      this.phone = phone;
   }

   void request(Graphics2D g, Host.Person p, double y) {
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, y, 540.0, ROW), new Color(15660287));
      Ui.face(g, this.phone.host.head(p.id()), p.name(), 28.0, y + 13.0, 64.0);
      Ui.text(g, Ui.fit(p.name(), 2, 24.0, 250.0), 112.0, y + 41.0, 2, 24.0, Ui.INK, 0);
      Ui.text(g, Ui.fit(Words.of("wants to be your friend"), 0, 19.0, 270.0), 112.0, y + 69.0, 0, 19.0, Ui.GREY, 0);
      this.phone.button(g, "yes" + p.id(), "check", 426.0, y + 45.0, 25.0, Ui.GREEN, Color.WHITE, () -> this.phone.host.friend(p.id(), "yes"));
      this.phone.button(g, "no" + p.id(), "close", 488.0, y + 45.0, 25.0, Ui.SOFT, Ui.GREY, () -> this.phone.host.friend(p.id(), "no"));
   }

   private void round(Graphics2D g, String id, String icon, String label, double x, boolean on, Runnable act) {
      this.phone.button(g, id, icon, x, 420.0, 36.0, on ? new Color(15660287) : Ui.SOFT, on ? Ui.BLUE : Ui.GREY, act);
      Ui.text(g, Ui.fit(Words.of(label), 0, 18.5, 140.0), x, 482.0, 0, 18.5, Ui.GREY, 1);
   }

   void profile(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      String id = this.phone.page.arg();
      String[] who = this.phone.who(id);
      Host.Friends all = this.phone.host.friends();
      boolean online = !who[1].isEmpty();
      boolean friend = Host.Friends.has(all.friends(), id);
      boolean blocked = Host.Friends.has(all.blocked(), id);
      Ui.face(g, this.phone.host.head(id), who[0], 200.0, 150.0, 140.0);
      if (online) {
         Phone.online(g, 322.0, 272.0, Color.WHITE);
      }

      Ui.text(g, Ui.fit(who[0], 2, 32.0, 460.0), 270.0, 332.0, 2, 32.0, Ui.INK, 1);
      String state = Words.of(online ? "online" : "offline") + (friend ? " · " + Words.of("friend") : (blocked ? " · " + Words.of("blocked") : ""));
      Ui.text(g, state, 270.0, 362.0, 0, 20.0, Ui.GREY, 1);
      this.round(g, "profilechat", "message", "Message", 130.0, true, () -> this.phone.go("thread", id, "push"));
      this.round(g, "profilecall", "phone", "Call", 270.0, online, () -> this.phone.dial(id, false));
      this.round(g, "profilevideo", "video", "Video", 410.0, online, () -> this.phone.dial(id, true));

      if (!blocked) {
         if (friend) {
            this.sure(g, "unfriend", "Remove friend", 540.0, () -> this.phone.host.friend(id, "no"));
         } else if (Host.Friends.has(all.requests(), id)) {
            this.phone.groups.wide(g, "accept", "Accept friend request", 540.0, Ui.BLUE, Color.WHITE, () -> this.phone.host.friend(id, "yes"));
            this.phone.groups.wide(g, "refuse", "Decline", 606.0, Ui.SOFT, Ui.INK, () -> this.phone.host.friend(id, "no"));
         } else if (Host.Friends.has(all.sent(), id)) {
            this.phone.groups.wide(g, "takeback", "Request sent. Click to take it back", 540.0, Ui.SOFT, Ui.GREY, () -> this.phone.host.friend(id, "no"));
         } else {
            this.phone.groups.wide(g, "befriend", "Add friend", 540.0, Ui.BLUE, Color.WHITE, () -> this.phone.host.friend(id, "ask"));
         }
      }

      if (blocked) {
         this.phone.groups.wide(g, "unblock", "Unblock", 540.0, new Color(15660287), Ui.BLUE, () -> this.phone.host.block(id, false));
      } else {
         this.sure(g, "block", "Block", 690.0, () -> this.phone.host.block(id, true));
      }

      this.phone.title(g, "Profile", Color.WHITE);
      this.phone.foot(g, Color.WHITE);
   }

   private void sure(Graphics2D g, String id, String label, double y, Runnable act) {
      boolean sure = this.phone.sure.equals(id);
      this.phone.groups.wide(g, id, sure ? "Really?" : label, y, sure ? Ui.RED : new Color(16773099), sure ? Color.WHITE : Ui.RED, () -> {
         if (sure) {
            this.phone.sure = "";
            act.run();
         } else {
            this.phone.sure = id;
         }
      });
   }
}
