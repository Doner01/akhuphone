package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What a chat can do besides sending: answer, react, forward and search. */
final class Talk {
   static final String[] REACTIONS = new String[]{"\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDC4D"};
   private static final double QUOTE = 50.0;
   private static final double LABEL = 22.0;
   private static final double CHIPS = 24.0;
   static final double BAR = 52.0;
   private final Phone phone;
   /** The message whose menu is open, or 0. */
   private long menu;
   private final Map<String, Host.Line> answers = new HashMap<>();
   private long wanted;
   private long until;
   private long lit;
   private long litAt = -10000L;

   Talk(Phone phone) {
      this.phone = phone;
   }

   void leave() {
      this.menu = 0L;
   }

   private boolean works() {
      return this.phone.host.features21();
   }

   // ---- around a message

   double above(Host.Line x) {
      return (x.forwarded() ? LABEL : 0.0) + (x.replyTo() == 0L ? 0.0 : QUOTE);
   }

   double below(Host.Line x) {
      return x.reactions().isEmpty() ? 0.0 : CHIPS;
   }

   /** The mark of a forwarded message and the message this one answers. Returns where the message itself starts. */
   double head(Graphics2D g, Host.Line x, int i, double y) {
      if (x.forwarded()) {
         Ui.text(g, Words.of("Forwarded message"), x.mine() ? 507.0 : 34.0, y + 16.0, 0, 16.0, Ui.GREY, x.mine() ? 2 : 0);
         y += LABEL;
      }

      if (x.replyTo() != 0L) {
         String from = x.replyFrom() == null ? "" : Ui.fit(x.replyFrom(), 2, 16.5, 300.0);
         String text = Ui.fit(x.replyText() == null ? Words.of("Deleted message") : Words.last(x.replyText()), 0, 17.5, 300.0);
         double w = Math.max(Ui.width(from, 2, 16.5), Ui.width(text, 0, 17.5)) + 40.0;
         double left = x.mine() ? 519.0 - w : 22.0;
         int s = this.phone.hot("quote" + i, left, y, w, QUOTE - 4.0, () -> this.phone.click(() -> this.find(x.replyTo())));
         Ui.fill(g, Ui.round(left, y, w, QUOTE - 5.0, 12.0), s > 0 ? new Color(14342880) : Ui.SOFT);
         Ui.fill(g, Ui.round(left + 10.0, y + 8.0, 4.0, QUOTE - 21.0, 2.0), Ui.BLUE);
         Ui.text(g, from, left + 22.0, y + (from.isEmpty() ? 0.0 : 19.0), 2, 16.5, Ui.BLUE, 0);
         Ui.text(g, text, left + 22.0, y + (from.isEmpty() ? 29.0 : 38.0), 0, 17.5, Ui.GREY, 0);
         y += QUOTE;
      }

      return y;
   }

   /** The reactions, half over the lower edge of a message that ends at y. */
   void foot(Graphics2D g, Host.Line x, int i, double y) {
      if (x.reactions().isEmpty()) {
         return;
      }

      double all = 0.0;
      List<Map.Entry<String, Integer>> chips = new ArrayList<>(x.reactions().entrySet());
      for (Map.Entry<String, Integer> e : chips) {
         all += chip(e) + 5.0;
      }

      double left = x.mine() ? 512.0 - all : 32.0;
      for (int k = 0; k < chips.size(); k++) {
         Map.Entry<String, Integer> e = chips.get(k);
         double w = chip(e);
         boolean own = e.getKey().equals(x.reacted());
         int s = this.phone.hot("react" + i + "-" + k, left, y - 7.0, w, 29.0, () -> this.phone.click(() -> this.react(x, e.getKey())));
         Ui.raise(g, Ui.round(left, y - 7.0, w, 29.0, 14.5), own ? (Ui.night ? new Color(0x1D4570) : new Color(0xD6E8FF)) : (s > 0 ? new Color(14342880) : new Color(0xF4F4F7)), 2.2);
         Ui.text(g, e.getKey(), left + 5.0, y + 13.5, 0, 17.0, Ui.INK, 0);
         if (e.getValue() > 1) {
            Ui.text(g, String.valueOf(e.getValue()), left + w - 9.0, y + 14.0, 1, 16.5, own ? Ui.BLUE : Ui.GREY, 2);
         }

         left += w + 5.0;
      }
   }

   private static double chip(Map.Entry<String, Integer> e) {
      return e.getValue() > 1 ? 39.0 + Ui.width(String.valueOf(e.getValue()), 1, 16.5) : 32.0;
   }

   /** A button next to a message the mouse is on. */
   void more(Graphics2D g, Host.Line x, int i, double cx, double cy) {
      this.phone.button(g, "more" + i, "more", cx, cy, 17.0, Ui.SOFT, Ui.GREY, () -> this.open(x));
   }

   void open(Host.Line x) {
      this.menu = x.time();
      this.phone.sure = "";
   }

   private void react(Host.Line x, String emoji) {
      if (this.works()) {
         this.phone.host.react(this.phone.page.arg(), x.time(), emoji);
      }

      this.menu = 0L;
   }

   // ---- the menu of a message

   void menu(Graphics2D g, List<Host.Line> lines) {
      Host.Line x = this.menu == 0L || lines == null ? null : lines.stream().filter(l -> l.time() == this.menu).findFirst().orElse(null);
      if (x == null) {
         this.menu = 0L;
         return;
      }

      boolean delete = x.mine() && this.phone.host.noExtras() == null;
      double h = 128.0 + (delete ? 3 : 2) * 66.0;
      double y = 934.0 - h;
      this.phone.hot("menuclose", 0.0, 0.0, 540.0, 960.0, () -> this.menu = 0L);
      Ui.asIs(() -> Ui.fill(g, new Rectangle(0, 0, 540, 960), new Color(0, 0, 0, 110)));
      this.phone.hot("menu", 20.0, y, 500.0, h, null);
      Ui.raise(g, Ui.round(20.0, y, 500.0, h, 34.0), Ui.CARD, 6.0);
      Ui.text(g, Ui.fit(x.from() + ": " + Words.last(Phone.words(x)), 0, 18.0, 440.0), 270.0, y + 30.0, 0, 18.0, Ui.GREY, 1);
      for (int k = 0; k < REACTIONS.length; k++) {
         String emoji = REACTIONS[k];
         double cx = 270.0 + (k - 1) * 120.0;
         boolean own = emoji.equals(x.reacted());
         int s = this.phone.hot("addreact" + k, cx - 50.0, y + 44.0, 100.0, 68.0, () -> this.phone.click(() -> this.react(x, emoji)));
         Ui.raise(g, Ui.round(cx - 50.0, y + 46.0, 100.0, 64.0, 32.0), own ? (Ui.night ? new Color(0x1D4570) : new Color(0xD6E8FF)) : (s > 0 ? new Color(14342880) : Ui.SOFT), 2.4);
         double size = s == 1 ? 40.0 : 36.0;
         Ui.text(g, emoji, cx, y + 78.0 + size * 0.36, 0, size, Ui.INK, 1);
      }

      double at = y + 118.0;
      this.row(g, "reply", "reply", "Reply", Ui.INK, at, true, () -> {
         this.answers.put(this.phone.page.arg(), x);
         this.menu = 0L;
         this.phone.write();
      });
      at += 66.0;
      this.row(g, "forward", "forward", "Forward", Ui.INK, at, delete, () -> {
         this.menu = 0L;
         this.phone.go("forward", x.time() + " " + this.phone.page.arg(), "push");
      });
      if (delete) {
         at += 66.0;
         boolean sure = this.phone.sure.equals("line" + x.time());
         this.row(g, "delete", "trash", sure ? "Really?" : "Delete for everybody", Ui.RED, at, false, () -> {
            if (sure) {
               this.phone.sure = "";
               this.menu = 0L;
               this.phone.host.deleteLine(this.phone.page.arg(), x.time());
            } else {
               this.phone.sure = "line" + x.time();
            }
         });
      }
   }

   private void row(Graphics2D g, String id, String icon, String label, Color ink, double y, boolean line, Runnable act) {
      int s = this.phone.hot(id, 20.0, y, 500.0, 66.0, () -> this.phone.click(act));
      if (s > 0) {
         Ui.fill(g, Ui.round(28.0, y + 3.0, 484.0, 60.0, 22.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Icons.draw(g, icon, 62.0, y + 33.0, 27.0, ink);
      Ui.text(g, Ui.fit(Words.of(label), 1, 23.0, 390.0), 98.0, y + 41.0, 1, 23.0, ink, 0);
      if (line) {
         Ui.fill(g, new Rectangle2D.Double(98.0, y + 65.0, 400.0, 1.0), Ui.LINE);
      }
   }

   // ---- answering

   double bar(String chat) {
      return this.answers.containsKey(chat) ? BAR : 0.0;
   }

   /** What is being answered, over the field for the text. */
   void answering(Graphics2D g, String chat, double y) {
      Host.Line x = this.answers.get(chat);
      if (x != null) {
         Ui.fill(g, Ui.round(20.0, y + 13.0, 4.0, 34.0, 2.0), Ui.BLUE);
         Ui.text(g, Ui.fit(Words.of("Reply to %s", x.from()), 2, 17.0, 420.0), 34.0, y + 27.0, 2, 17.0, Ui.BLUE, 0);
         Ui.text(g, Ui.fit(Words.last(Phone.words(x)), 0, 17.5, 420.0), 34.0, y + 47.0, 0, 17.5, Ui.GREY, 0);
         this.phone.button(g, "noreply", "close", 504.0, y + 30.0, 15.0, Ui.SOFT, Ui.GREY, () -> this.answers.remove(chat));
      }
   }

   void send(String chat, String text) {
      Host.Line x = this.answers.remove(chat);
      if (x != null && this.works()) {
         this.phone.host.reply(chat, x.time(), text);
      } else {
         this.phone.host.send(chat, text);
      }
   }

   // ---- finding a message in the chat

   void find(long time) {
      this.wanted = time;
      this.until = this.phone.now + 20000L;
   }

   /** Moves the chat to the wanted message, once it is loaded. Returns how far to scroll, or -1. */
   double seek(String chat, List<Host.Line> lines, double[] size, double room) {
      if (this.wanted == 0L || lines.isEmpty()) {
         return -1.0;
      }

      if (lines.getFirst().time() > this.wanted && !this.phone.host.complete(chat) && this.phone.now < this.until) {
         this.phone.host.older(chat);
         this.phone.wake(60);
         return -1.0;
      }

      double after = 0.0;
      for (int i = size.length - 1; i >= 0; i--) {
         if (lines.get(i).time() == this.wanted) {
            this.lit = this.wanted;
            this.litAt = this.phone.now;
            this.wanted = 0L;
            return Math.max(0.0, after + size[i] / 2.0 - room / 2.0);
         }

         after += size[i];
      }

      this.wanted = 0L;
      this.phone.note("This message is gone.");
      return -1.0;
   }

   boolean seeking() {
      return this.wanted != 0L;
   }

   /** Shows for a moment which message was looked for. */
   void light(Graphics2D g, Host.Line x, double y, double h) {
      long age = this.phone.now - this.litAt;
      if (x.time() == this.lit && age >= 0L && age < 2200L) {
         Ui.asIs(() -> Ui.fill(g, new Rectangle2D.Double(0.0, y - 4.0, 540.0, h + 8.0), new Color(10, 122, 255, (int)(46.0 * Math.min(1.0, (2200L - age) / 700.0)))));
         this.phone.wake(33);
      }
   }

   // ---- pages

   /** Where it stands, no matter if the letters are big or small, or -1. A small copy of the text can have another length. */
   static int at(String text, String find) {
      for (int i = 0; i + find.length() <= text.length(); i++) {
         if (text.regionMatches(true, i, find, 0, find.length())) {
            return i;
         }
      }

      return -1;
   }

   static boolean has(String text, String find) {
      return at(text, find) >= 0;
   }

   void search(Graphics2D g) {
      String chat = this.phone.page.arg();
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      String find = this.phone.field().s.toString().strip();
      List<Host.Line> lines = this.phone.host.lines(chat);
      List<Host.Line> found = find.isEmpty() || lines == null ? List.of() : lines.reversed().stream()
         .filter(l -> (l.kind().equals("t") || l.kind().equals("l")) && has(l.text(), find)).toList();
      boolean more = !find.isEmpty() && (lines == null || !this.phone.host.complete(chat));
      if (more) {
         if (lines != null) {
            this.phone.host.older(chat);
         }

         this.phone.wake(150);
      }

      double y = 206.0 - this.phone.scroll;
      for (Host.Line l : found) {
         if (y > 110.0 && y < 960.0) {
            int s = this.phone.hot("found" + l.time(), 0.0, y, 540.0, 84.0, () -> this.phone.click(() -> {
               this.phone.back();
               this.find(l.time());
            }));
            if (s > 0) {
               Ui.fill(g, new Rectangle2D.Double(0.0, y, 540.0, 84.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
            }

            String when = this.phone.ago(l.time());
            Ui.text(g, when, 512.0, y + 33.0, 0, 18.0, Ui.GREY, 2);
            Ui.text(g, Ui.fit(l.from(), 2, 20.0, 330.0), 28.0, y + 33.0, 2, 20.0, Ui.INK, 0);
            this.snippet(g, l.text(), find, 28.0, y + 62.0, 484.0);
            Ui.fill(g, new Rectangle2D.Double(28.0, y + 83.0, 512.0, 1.0), Ui.LINE);
         }

         y += 84.0;
      }

      if (find.isEmpty()) {
         this.phone.empty(g, "search", "Search in this chat", "Write a word or a part of it.");
      } else if (more) {
         Ui.text(g, Words.of("Looking through older messages…"), 270.0, y + 40.0, 0, 20.0, Ui.GREY, 1);
      } else if (found.isEmpty()) {
         this.phone.empty(g, "search", "Nothing found", "Try another word.");
      }

      this.phone.lines(g, found.size() * 84 + 130, 202.0, 960.0);
      this.phone.title(g, "Search", Color.WHITE);
      this.phone.finder(g);
      this.phone.bar(g, Ui.INK);
   }

   /** One line of a message around what was looked for. */
   private void snippet(Graphics2D g, String text, String find, double x, double y, double room) {
      int at = Math.max(0, at(text, find));
      int end = Math.min(text.length(), at + find.length());
      int from = 0;
      String before = text.substring(0, at);
      while (Ui.width(before, 0, 20.0) > room * 0.4 && from < at) {
         from = Ui.after(text, from);
         before = "…" + text.substring(from, Math.max(from, at));
      }

      String hit = Ui.fit(text.substring(at, end), 2, 20.0, room * 0.5);
      Ui.text(g, before, x, y, 0, 20.0, Ui.GREY, 0);
      x += Ui.width(before, 0, 20.0);
      Ui.text(g, hit, x, y, 2, 20.0, Ui.BLUE, 0);
      double w = Ui.width(hit, 2, 20.0);
      double left = room - Ui.width(before, 0, 20.0) - w;
      if (left > 20.0) {
         Ui.text(g, Ui.fit(text.substring(end), 0, 20.0, left), x + w, y, 0, 20.0, Ui.GREY, 0);
      }
   }

   void forward(Graphics2D g) {
      String[] what = this.phone.page.arg().split(" ", 2);
      // The same list also takes a place from the map.
      Host.MapPoint spot = what[0].equals("spot") ? MapPage.read(what[1]) : null;
      boolean death = what[0].equals("death");
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Color.WHITE);
      String find = this.phone.field().s.toString().strip();
      record To(String id, String name, String under, boolean online) {
      }

      List<To> all = new ArrayList<>();
      Set<String> there = new HashSet<>();
      for (Host.Chat c : this.phone.host.chats()) {
         there.add(c.id());
         all.add(new To(c.id(), c.name(), c.group() || c.id().equals(Phone.EVERYBODY) ? "Group" : (c.online() ? "online" : "offline"), c.online()));
      }

      this.phone.host.people().stream().filter(p -> there.add(p.id())).sorted(Comparator.comparing(p -> !p.online()))
         .forEach(p -> all.add(new To(p.id(), p.name(), p.online() ? "online" : "offline", p.online())));
      all.removeIf(t -> !has(t.name, find));
      double y = 206.0 - this.phone.scroll;
      for (To t : all) {
         if (y > 110.0 && y < 960.0) {
            int s = this.phone.hot("to" + t.id, 0.0, y, 540.0, 80.0, () -> this.phone.click(() -> {
               if (death) {
                  this.phone.host.sendDeath(t.id);
               } else if (spot != null) {
                  this.phone.host.sendSpot(t.id, spot);
               } else {
                  this.phone.host.forward(what[1], Long.parseLong(what[0]), t.id);
               }

               this.phone.host.sound("send");
               this.phone.back();
            }));
            if (s > 0) {
               Ui.fill(g, new Rectangle2D.Double(0.0, y, 540.0, 80.0), new Color(0, 0, 0, s == 2 ? 26 : 12));
            }

            Ui.face(g, this.phone.host.head(t.id), t.name, 28.0, y + 11.0, 58.0);
            if (t.online) {
               Phone.online(g, 82.0, y + 65.0, Color.WHITE);
            }

            Ui.text(g, Ui.fit(t.name, 2, 23.0, 340.0), 106.0, y + 36.0, 2, 23.0, Ui.INK, 0);
            Ui.text(g, Words.of(t.under), 106.0, y + 62.0, 0, 19.0, Ui.GREY, 0);
            Icons.draw(g, "send", 492.0, y + 40.0, 25.0, s > 0 ? Ui.BLUE : new Color(12171712));
            Ui.fill(g, new Rectangle2D.Double(106.0, y + 79.0, 434.0, 1.0), Ui.LINE);
         }

         y += 80.0;
      }

      if (all.isEmpty()) {
         this.phone.empty(g, "people", "Nobody found", "Try another name.");
      }

      this.phone.lines(g, all.size() * 80 + 60, 202.0, 960.0);
      this.phone.title(g, death || spot != null ? "Send to" : "Forward to", Color.WHITE);
      this.phone.finder(g);
      this.phone.bar(g, Ui.INK);
   }
}
