package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The screens for making a group and for looking after it. */
final class GroupPages {
   /** The one who makes the group is a member too, so 20 altogether. */
   private static final int MOST = 19;
   private final Phone phone;
   private final Set<String> picked = new LinkedHashSet<>();

   GroupPages(Phone phone) {
      this.phone = phone;
   }

   void draw(Graphics2D g, String page) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      switch (page) {
         case "newgroup" -> this.make(g);
         case "group" -> this.info(g);
         default -> this.add(g);
      }
   }

   void reset() {
      this.picked.clear();
   }

   private List<Host.Person> everybody() {
      return this.phone.host.people().stream()
         .sorted(Comparator.<Host.Person, Boolean>comparing(p -> !p.online()).thenComparing(p -> p.name().toLowerCase()))
         .toList();
   }

   private void row(Graphics2D g, Host.Person p, String under, double y, Runnable act) {
      int s = act == null ? 0 : this.phone.hot("member" + p.id(), 0.0, y, 540.0, 80.0, () -> this.phone.click(act));
      if (s > 0) {
         Ui.fill(g, new java.awt.geom.Rectangle2D.Double(0.0, y, 540.0, 80.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Ui.face(g, this.phone.host.head(p.id()), p.name(), 28.0, y + 11.0, 58.0);
      if (p.online()) {
         Phone.online(g, 82.0, y + 65.0, Color.WHITE);
      }

      Ui.text(g, Ui.fit(p.name(), 2, 23.0, 300.0), 106.0, y + 36.0, 2, 23.0, Ui.INK, 0);
      Ui.text(g, Words.of(under), 106.0, y + 62.0, 0, 19.0, Ui.GREY, 0);
      Ui.fill(g, new java.awt.geom.Rectangle2D.Double(106.0, y + 79.0, 434.0, 1.0), Ui.LINE);
   }

   void wide(Graphics2D g, String id, String icon, String label, double y, Color c, Color ink, Runnable act) {
      int s = this.phone.hot(id, 28.0, y, 484.0, 56.0, () -> this.phone.click(act));
      Color now = s > 0 ? Ui.mix(c, Color.BLACK, s == 2 ? 0.2 : 0.08) : c;
      if (s == 2) {
         Ui.sink(g, Ui.round(28.0, y, 484.0, 56.0, 28.0), now);
      } else {
         Ui.raise(g, Ui.round(28.0, y, 484.0, 56.0, 28.0), now, 3.0);
      }

      String name = Ui.fit(Words.of(label), 2, 23.0, 400.0);
      double w = Ui.width(name, 2, 23.0);
      Icons.draw(g, icon, 253.0 - w / 2.0, y + 28.0, 27.0, ink);
      Ui.text(g, name, 275.0 - w / 2.0, y + 36.0, 2, 23.0, ink, 0);
   }

   private void make(Graphics2D g) {
      List<Host.Person> all = this.everybody();
      double y = 210.0 - this.phone.scroll;
      for (Host.Person p : all) {
         if (y > 110.0 && y < 860.0) {
            this.row(g, p, p.online() ? "online" : "offline", y, () -> {
               if (!this.picked.remove(p.id())) {
                  if (this.picked.size() < MOST) {
                     this.picked.add(p.id());
                  } else {
                     this.phone.note("A group has " + (MOST + 1) + " members at most.");
                  }
               }
            });
            boolean in = this.picked.contains(p.id());
            if (!in) {
               Ui.sink(g, Ui.circle(490.0, y + 40.0, 15.0), Ui.SOFT);
            } else {
               Ui.raise(g, Ui.circle(490.0, y + 40.0, 15.0), Ui.BLUE, 1.6);
               Icons.draw(g, "check", 490.0, y + 40.0, 18.0, Color.WHITE);
            }
         }

         y += 80.0;
      }

      if (all.isEmpty()) {
         String why = this.phone.host.noExtras();
         this.phone.empty(g, "people", "Nobody here yet", why == null ? "Other players appear here." : why);
      }

      this.phone.lines(g, all.size() * 80 + 20, 206.0, 846.0);
      this.phone.title(g, "New group", Color.WHITE);
      Ui.fill(g, new Rectangle(0, 134, 540, 70), Color.WHITE);
      this.phone.hot("field", 28.0, 138.0, 484.0, 52.0, () -> {
      });
      Ui.sink(g, Ui.round(28.0, 138.0, 484.0, 52.0, 26.0), new Color(15658738));
      Phone.Field f = this.phone.field();
      String name = f.s.toString();
      Ui.text(g, name.isEmpty() ? Words.of("Name of the group") : name, 52.0, 172.0, 0, 23.0, name.isEmpty() ? new Color(7829375) : Ui.INK, 0);
      if (this.phone.blink()) {
         Ui.fill(g, new java.awt.geom.Rectangle2D.Double(52.0 + Ui.width(name.substring(0, f.caret), 0, 23.0), 152.0, 2.0, 24.0), Ui.BLUE);
      }

      Ui.fill(g, new Rectangle(0, 846, 540, 114), Color.WHITE);
      boolean ready = !name.isBlank() && !this.picked.isEmpty();
      String label = this.picked.isEmpty() ? "Choose players" : Words.of("Make group with %s", this.picked.size());
      this.wide(g, "make", ready ? "check" : "people", label, 858.0, ready ? Ui.BLUE : Ui.SOFT, ready ? Color.WHITE : Ui.GREY, () -> {
         if (ready) {
            this.phone.host.newGroup(name.strip(), List.copyOf(this.picked), id -> {
               f.s.setLength(0);
               f.caret = 0;
               this.picked.clear();
               this.phone.made(id);
            });
         } else {
            this.phone.note(name.isBlank() ? "Give the group a name." : "Choose at least one player.");
         }
      });
      this.phone.bar(g, Ui.INK);
   }

   private void info(Graphics2D g) {
      String id = this.phone.page.arg();
      Host.Group group = this.phone.host.group(id);
      if (group == null) {
         String why = this.phone.host.noExtras();
         Ui.text(g, Words.of(why == null ? "Loading…" : why), 270.0, 500.0, 0, 22.0, Ui.GREY, 1);
         this.phone.title(g, "Group", Color.WHITE);
         this.phone.foot(g, Color.WHITE);
         return;
      }

      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      long here = group.members().stream().filter(Host.Person::online).count();
      double y = this.phone.profiles.top(g, id, group.name(), Words.of("Members: %s", group.members().size()) + " · " + here + " " + Words.of("online"), false);
      FriendPages.card(g, y, group.members().size() * 80 + 68.0);
      this.phone.profiles.row(g, "addpeople", "plus", Ui.BLUE, "Add players", Ui.BLUE, y, true, () -> this.phone.go("addto", id, "push"));
      y += 68.0;
      for (Host.Person p : group.members()) {
         if (y > 20.0 && y < 960.0) {
            Ui.face(g, this.phone.host.head(p.id()), p.name(), 40.0, y + 13.0, 54.0);
            if (p.online()) {
               Phone.online(g, 90.0, y + 62.0, Ui.CARD);
            }

            Ui.text(g, Ui.fit(p.name(), 2, 22.0, 310.0), 112.0, y + 36.0, 2, 22.0, Ui.INK, 0);
            Ui.text(g, Words.of(p.id().equals(group.owner()) ? "owner" : (p.online() ? "online" : "offline")), 112.0, y + 61.0, 0, 18.5, Ui.GREY, 0);
            if (!p.id().equals(group.members().getLast().id())) {
               Ui.fill(g, new java.awt.geom.Rectangle2D.Double(112.0, y + 79.0, 404.0, 1.0), Ui.LINE);
            }

            if (group.mine() && !p.id().equals(group.owner())) {
               boolean sure = this.phone.sure.equals(p.id());
               this.phone.button(g, "out" + p.id(), "close", 482.0, y + 40.0, 20.0, sure ? Ui.RED : Ui.SOFT, sure ? Color.WHITE : Ui.GREY, () -> {
                  if (sure) {
                     this.phone.sure = "";
                     this.phone.host.groupRemove(id, p.id());
                  } else {
                     this.phone.sure = p.id();
                     this.phone.note(Words.of("Click again to remove %s.", p.name()));
                  }
               });
            }
         }

         y += 80.0;
      }

      y += 20.0;
      FriendPages.card(g, y, 68.0);
      this.phone.profiles.sure(g, "leave", "back", "Leave group", y, false, () -> this.phone.host.groupLeave(id));
      y += 88.0;
      this.phone.lines(g, y + this.phone.scroll + 60.0 - 134.0, 134.0, 960.0);
      this.phone.profiles.bars(g);
   }

   private void add(Graphics2D g) {
      String id = this.phone.page.arg();
      Host.Group group = this.phone.host.group(id);
      Set<String> in = new LinkedHashSet<>();
      if (group != null) {
         group.members().forEach(p -> in.add(p.id()));
      }

      List<Host.Person> all = this.everybody().stream().filter(p -> !in.contains(p.id())).toList();
      double y = 142.0 - this.phone.scroll;
      for (Host.Person p : all) {
         if (y > 40.0 && y < 960.0) {
            this.row(g, p, p.online() ? "online" : "offline", y, () -> {
               this.phone.host.groupAdd(id, p.id());
               this.phone.back();
            });
            Icons.draw(g, "plus", 490.0, y + 40.0, 24.0, Ui.BLUE);
         }

         y += 80.0;
      }

      if (all.isEmpty()) {
         this.phone.empty(g, "people", "Everybody is in", "There is nobody left to add.");
      }

      this.phone.lines(g, all.size() * 80 + 60, 134.0, 960.0);
      this.phone.title(g, "Add players", Color.WHITE);
      this.phone.foot(g, Color.WHITE);
   }
}
