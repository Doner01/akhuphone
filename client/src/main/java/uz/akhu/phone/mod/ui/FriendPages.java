package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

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

   /** The coloured top with the face, the name and a line under it. Returns where the page goes on. */
   double top(Graphics2D g, String id, String name, String under, boolean online) {
      double y = -this.phone.scroll;
      float hue = Math.floorMod(name.hashCode() * 31, 360) / 360.0F;
      Ui.asIs(() -> {
         g.setPaint(new java.awt.GradientPaint(0.0F, (float)y, Color.getHSBColor(hue, 0.55F, 0.78F), 540.0F, (float)y + 250.0F, Color.getHSBColor(hue + 0.09F, 0.68F, 0.52F)));
         g.fill(new java.awt.geom.Rectangle2D.Double(0.0, y - 300.0, 540.0, 530.0));
         g.setPaint(new Color(255, 255, 255, 20));
         g.fill(Ui.circle(470.0, y + 60.0, 120.0));
         g.fill(Ui.circle(60.0, y + 215.0, 90.0));
      });
      Ui.fill(g, Ui.round(0.0, y + 204.0, 540.0, 1200.0, 34.0), Ui.PAPER);
      Ui.fill(g, Ui.circle(270.0, y + 204.0, 80.0), Ui.PAPER);
      Ui.face(g, this.phone.host.head(id), name, 198.0, y + 132.0, 144.0);
      if (online) {
         Ui.fill(g, Ui.circle(324.0, y + 256.0, 17.0), Ui.PAPER);
         Ui.asIs(() -> Ui.fill(g, Ui.circle(324.0, y + 256.0, 11.5), Ui.GREEN));
      }

      Ui.text(g, Ui.fit(name, 2, 34.0, 470.0), 270.0, y + 330.0, 2, 34.0, Ui.INK, 1);
      Ui.text(g, Ui.fit(under, 0, 20.0, 470.0), 270.0, y + 362.0, 0, 20.0, Ui.GREY, 1);
      return y + 388.0;
   }

   /** Only the signs and the way back stay when the page moves. */
   void bars(Graphics2D g) {
      if (this.phone.scroll > 90.0) {
         Ui.fill(g, new Rectangle(0, 0, 540, 134), Ui.PAPER);
         this.phone.hangs(g, 134);
         this.phone.status(g, Ui.INK);
         this.phone.button(g, "back", "back", 42.0, 98.0, 24.0, Ui.SOFT, Ui.BLUE, () -> this.phone.back());
      } else {
         this.phone.status(g, Color.WHITE);
         this.phone.button(g, "back", "back", 42.0, 98.0, 24.0, new Color(0, 0, 0, 60), Color.WHITE, () -> this.phone.back());
      }

      this.phone.foot(g, Ui.PAPER);
   }

   private void tile(Graphics2D g, String id, String icon, String label, double x, double y, boolean on, Runnable act) {
      int s = this.phone.hot(id, x, y, 156.0, 92.0, () -> this.phone.click(act));
      if (s == 2) {
         Ui.sink(g, Ui.round(x, y, 156.0, 92.0, 24.0), Ui.CARD);
      } else {
         Ui.raise(g, Ui.round(x, y, 156.0, 92.0, 24.0), Ui.CARD, 3.0);
      }

      if (s > 0) {
         Ui.fill(g, Ui.round(x, y, 156.0, 92.0, 24.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Icons.draw(g, icon, x + 78.0, y + 34.0, 32.0, on ? Ui.BLUE : new Color(11053232));
      Ui.text(g, Ui.fit(Words.of(label), 1, 19.0, 140.0), x + 78.0, y + 75.0, 1, 19.0, on ? Ui.BLUE : Ui.GREY, 1);
   }

   /** One line in a card: a coloured sign, a text, and something to do. */
   void row(Graphics2D g, String id, String icon, Color c, String label, Color ink, double y, boolean line, Runnable act) {
      int s = act == null ? 0 : this.phone.hot(id, 24.0, y, 492.0, 68.0, () -> this.phone.click(act));
      if (s > 0) {
         Ui.fill(g, Ui.round(28.0, y + 4.0, 484.0, 60.0, 20.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Ui.asIs(() -> Ui.raise(g, Ui.round(42.0, y + 15.0, 38.0, 38.0, 11.0), c, 1.6));
      Icons.draw(g, icon, 61.0, y + 34.0, 24.0, Color.WHITE);
      Ui.text(g, Ui.fit(Words.of(label), 1, 22.0, 390.0), 98.0, y + 42.0, 1, 22.0, ink, 0);
      if (line) {
         Ui.fill(g, new java.awt.geom.Rectangle2D.Double(98.0, y + 67.0, 418.0, 1.0), Ui.LINE);
      }
   }

   static void card(Graphics2D g, double y, double h) {
      Ui.raise(g, Ui.round(24.0, y, 492.0, h, 26.0), Ui.CARD, 3.0);
   }

   void profile(Graphics2D g) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      String id = this.phone.page.arg();
      String[] who = this.phone.who(id);
      Host.Friends all = this.phone.host.friends();
      boolean online = !who[1].isEmpty();
      boolean friend = Host.Friends.has(all.friends(), id);
      boolean blocked = Host.Friends.has(all.blocked(), id);
      String state = Words.of(online ? "online" : "offline") + (friend ? " · " + Words.of("friend") : (blocked ? " · " + Words.of("blocked") : ""));
      double y = this.top(g, id, who[0], state, online);
      this.tile(g, "profilechat", "message", "Message", 24.0, y, true, () -> this.phone.go("thread", id, "push"));
      this.tile(g, "profilecall", "phone", "Call", 192.0, y, online, () -> this.phone.dial(id, false));
      this.tile(g, "profilevideo", "video", "Video", 360.0, y, online, () -> this.phone.dial(id, true));
      y += 112.0;
      List<Host.Line> lines = this.phone.host.lines(id);
      List<Host.Line> seen = lines == null ? List.of() : lines.reversed().stream().filter(l -> l.kind().equals("v") || l.kind().equals("p") && l.text().length() == 32).limit(4L).toList();
      if (!seen.isEmpty()) {
         card(g, y, 158.0);
         Ui.text(g, Words.of("Photos"), 44.0, y + 31.0, 1, 19.0, Ui.GREY, 0);
         for (int i = 0; i < seen.size(); i++) {
            Host.Line l = seen.get(i);
            double x = 40.0 + i * 117.0;
            double at = y + 44.0;
            boolean clip = l.kind().equals("v");
            java.awt.image.BufferedImage p = this.phone.small(l.text(), 220, 200);
            int s = this.phone.hot("seen" + i, x, at, 108.0, 98.0, () -> this.phone.click(() -> this.phone.go(clip ? "clip" : "photo", l.text(), "zoom")));
            if (p == null) {
               Ui.fill(g, Ui.round(x, at, 108.0, 98.0, 16.0), Ui.SOFT);
            } else {
               Ui.picture(g, p, x, at, 108.0, 98.0, 16.0);
            }

            if (clip) {
               Ui.asIs(() -> Ui.fill(g, Ui.circle(x + 54.0, at + 49.0, 19.0), new Color(0, 0, 0, 130)));
               Icons.draw(g, "play", x + 55.0, at + 49.0, 21.0, Color.WHITE);
            }

            if (s > 0) {
               Ui.fill(g, Ui.round(x, at, 108.0, 98.0, 16.0), new Color(255, 255, 255, 60));
            }
         }

         y += 178.0;
      }

      if (friend && !blocked) {
         card(g, y, 68.0);
         this.row(g, "profilechess", "games", Ui.BLUE, ChessWords.t("Chess"), Ui.BLUE, y, false, () -> this.phone.go("chess", id, "push"));
         y += 88.0;
      }

      boolean asks = !blocked && Host.Friends.has(all.requests(), id);
      card(g, y, asks ? 272.0 : 204.0);
      if (blocked) {
         this.row(g, "unblock", "check", Ui.BLUE, "Unblock", Ui.BLUE, y, true, () -> this.phone.host.block(id, false));
      } else if (friend) {
         this.sure(g, "unfriend", "person", "Remove friend", y, true, () -> this.phone.host.friend(id, "no"));
      } else if (asks) {
         this.row(g, "accept", "check", Ui.GREEN, "Accept friend request", Ui.INK, y, true, () -> this.phone.host.friend(id, "yes"));
         y += 68.0;
         this.row(g, "refuse", "close", new Color(9211028), "Decline", Ui.INK, y, true, () -> this.phone.host.friend(id, "no"));
      } else if (Host.Friends.has(all.sent(), id)) {
         this.row(g, "takeback", "clock", new Color(9211028), "Request sent. Click to take it back", Ui.GREY, y, true, () -> this.phone.host.friend(id, "no"));
      } else {
         this.row(g, "befriend", "plus", Ui.BLUE, "Add friend", Ui.BLUE, y, true, () -> this.phone.host.friend(id, "ask"));
      }

      boolean pin = List.of(this.phone.host.get("pinned", "").split(",")).contains(id);
      this.row(g, "pinchat", "star", new Color(16757504), pin ? "Pinned to the top" : "Pin to the top", Ui.INK, y + 68.0, true, () -> this.phone.pin(id));
      if (pin) {
         Icons.draw(g, "check", 484.0, y + 102.0, 25.0, Ui.BLUE);
      }

      this.row(g, "ringtone", "music", new Color(0xA259D9), "Ringing tone", Ui.INK, y + 136.0, false, () -> this.phone.go("ringtone", id, "push"));
      double named = Ui.width(Words.of("Ringing tone"), 1, 22.0);
      Ui.text(g, Ui.fit(Tones.chosen(this.phone.host, id), 0, 19.0, 372.0 - named), 484.0, y + 178.0, 0, 19.0, Ui.GREY, 2);
      y += 224.0;
      if (!blocked) {
         card(g, y, 68.0);
         this.sure(g, "block", "close", "Block", y, false, () -> this.phone.host.block(id, true));
         y += 88.0;
      }

      this.phone.lines(g, y + this.phone.scroll + 60.0 - 134.0, 134.0, 960.0);
      this.bars(g);
   }

   /** Something that cannot be undone needs a second click. */
   void sure(Graphics2D g, String id, String icon, String label, double y, boolean line, Runnable act) {
      boolean sure = this.phone.sure.equals(id);
      if (sure) {
         Ui.asIs(() -> Ui.fill(g, Ui.round(24.0, y, 492.0, 68.0, 26.0), Ui.RED));
      }

      this.row(g, id, icon, sure ? new Color(255, 255, 255, 70) : Ui.RED, sure ? "Really?" : label, sure ? Color.WHITE : Ui.RED, y, line && !sure, () -> {
         if (sure) {
            this.phone.sure = "";
            act.run();
         } else {
            this.phone.sure = id;
         }
      });
   }
}
