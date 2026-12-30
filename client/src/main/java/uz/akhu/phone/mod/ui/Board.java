package uz.akhu.phone.mod.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/** What the server says to everybody, and what players tell the owner of the server about problems. */
final class Board {
   private static final int LETTERS = 500;
   private static final int TITLE = 60;
   private final Phone phone;

   Board(Phone phone) {
      this.phone = phone;
   }

   void draw(Graphics2D g, String page) {
      Ui.fill(g, new Rectangle(0, 0, 540, 960), Ui.PAPER);
      switch (page) {
         case "news" -> this.news(g);
         case "newspost" -> this.post(g);
         case "report" -> this.report(g);
         case "reportview" -> this.preview(g);
         case "reports" -> this.reports(g);
         default -> this.one(g);
      }
   }

   void enter(String page) {
      switch (page) {
         case "news" -> this.phone.host.loadNews();
         case "reports" -> this.phone.host.loadReports();
         case "reportopen" -> this.phone.host.openReport(Long.parseLong(this.phone.page.arg()));
         default -> {
         }
      }
   }

   /** News this player has not looked at yet. */
   int unread() {
      long seen;
      try {
         seen = Long.parseLong(this.phone.host.get("newsseen", "0"));
      } catch (NumberFormatException e) {
         seen = 0L;
      }

      long last = seen;
      return (int)this.phone.host.news().news().stream().filter(n -> n.time() > last).count();
   }

   private void news(Graphics2D g) {
      Host.News all = this.phone.host.news();
      String no = this.phone.host.noServer();
      if (!all.news().isEmpty() && this.unread() > 0) {
         this.phone.host.set("newsseen", String.valueOf(all.news().getFirst().time()));
      }

      double top = 150.0 - this.phone.scroll;
      double y = top;
      for (Host.NewsItem n : all.news()) {
         List<int[]> head = Ui.wrap(n.title(), 2, 24.0, all.post() ? 390.0 : 440.0);
         List<int[]> rows = n.text().isEmpty() ? List.of() : Ui.wrap(n.text(), 0, 21.0, 440.0);
         double h = 30.0 + head.size() * 30.0 + rows.size() * 27.0 + 40.0;
         if (y + h > 120.0 && y < 960.0) {
            FriendPages.card(g, y, h);
            for (int i = 0; i < head.size(); i++) {
               Ui.text(g, n.title().substring(head.get(i)[0], head.get(i)[1]).strip(), 48.0, y + 42.0 + i * 30.0, 2, 24.0, Ui.INK, 0);
            }

            for (int i = 0; i < rows.size(); i++) {
               Ui.text(g, n.text().substring(rows.get(i)[0], rows.get(i)[1]).stripTrailing(), 48.0, y + 42.0 + head.size() * 30.0 + i * 27.0, 0, 21.0, Ui.INK, 0);
            }

            Ui.text(g, Ui.fit(n.from(), 1, 17.5, 260.0), 48.0, y + h - 18.0, 1, 17.5, Ui.GREY, 0);
            Ui.text(g, this.phone.ago(n.time()), 492.0, y + h - 18.0, 0, 17.5, Ui.GREY, 2);
            if (all.post()) {
               boolean sure = this.phone.sure.equals("news" + n.time());
               this.phone.button(g, "delnews" + n.time(), "trash", 480.0, y + 34.0, 19.0, sure ? Ui.RED : Ui.SOFT, sure ? Color.WHITE : Ui.GREY, () -> {
                  if (sure) {
                     this.phone.sure = "";
                     this.phone.host.deleteNews(n.time());
                  } else {
                     this.phone.sure = "news" + n.time();
                     this.phone.note("Click again to delete this.");
                  }
               });
            }
         }

         y += h + 14.0;
      }

      if (all.news().isEmpty()) {
         this.phone.empty(g, "news", "No news yet", no == null ? "What the server has to say appears here." : no);
      }

      this.phone.lines(g, y - top + 76.0, 134.0, 960.0);
      this.phone.title(g, "Server news", Ui.PAPER);
      if (all.post()) {
         this.phone.button(g, "newspost", "write", 490.0, 100.0, 27.0, new Color(15660287), Ui.BLUE, () -> this.phone.go("newspost", "", "push"));
      }

      this.phone.foot(g, Ui.PAPER);
   }

   /** A round button with a word under it at the bottom of a page. Grey while it cannot do anything. */
   private void round(Graphics2D g, String id, String icon, String label, double cx, Color c, Color ink, Runnable act) {
      this.phone.button(g, id, icon, cx, 848.0, 33.0, c, ink, act);
      Ui.text(g, Ui.fit(Words.of(label), 1, 18.0, 236.0), cx, 904.0, 1, 18.0, Ui.GREY, 1);
   }

   private static final Color OFF = new Color(12171712);

   private void count(Graphics2D g, String text, int most) {
      int n = Phone.letters(text);
      if (n > most * 4 / 5) {
         Ui.text(g, n + "/" + most, 496.0, 776.0, 1, 17.0, n >= most ? Ui.RED : Ui.GREY, 2);
      }
   }

   private void post(Graphics2D g) {
      FriendPages.card(g, 150.0, 640.0);
      this.phone.editor(g, "Title, and the news below it", 160.0, 19, 48.0, 444.0, true);
      String s = this.phone.field().s.toString().strip();
      String[] part = s.split("\n", 2);
      String title = part[0].strip();
      String text = part.length > 1 ? part[1].strip() : "";
      this.count(g, text, LETTERS);
      this.round(g, "donews", "send", "Show to everybody", 270.0, s.isEmpty() ? OFF : Ui.BLUE, Color.WHITE, () -> {
         if (s.isEmpty()) {
            this.phone.note("Write something first.");
            return;
         }

         if (Phone.letters(title) > TITLE) {
            this.phone.note(Words.of("The first line is the title. %s letters at most.", TITLE));
         } else if (Phone.letters(text) > LETTERS) {
            this.phone.note(Words.of("Too long. %s letters at most.", LETTERS));
         } else {
            this.phone.host.postNews(title, text, () -> this.done("newspost", "The news is out."));
         }
      });
      this.phone.title(g, "Write news", Ui.PAPER);
      this.phone.foot(g, Ui.PAPER);
   }

   /** It worked: the text is not needed any more. */
   private void done(String page, String note) {
      this.phone.forget(page);
      this.phone.note(note);
      this.phone.leaveTo(page);
   }

   private void report(Graphics2D g) {
      FriendPages.card(g, 150.0, 640.0);
      this.phone.editor(g, "What went wrong?", 160.0, 19, 48.0, 444.0, false);
      this.count(g, this.phone.field().s.toString(), LETTERS);
      boolean ready = !this.phone.field().s.toString().isBlank();
      this.round(g, "reportnext", "next", "Next", 270.0, ready ? Ui.BLUE : OFF, Color.WHITE, () -> {
         if (ready) {
            this.phone.go("reportview", "", "push");
         } else {
            this.phone.note("Write something first.");
         }
      });
      this.phone.title(g, "Report a problem", Ui.PAPER);
      int waiting = this.phone.host.reportCount();
      if (waiting >= 0) {
         this.phone.button(g, "reports", "list", 490.0, 100.0, 27.0, new Color(15660287), Ui.BLUE, () -> this.phone.go("reports", "", "push"));
         if (waiting > 0) {
            this.phone.badge(g, 508.0, 78.0, waiting);
         }
      }

      this.phone.foot(g, Ui.PAPER);
   }

   private double paper(Graphics2D g, String text, double top) {
      List<int[]> rows = Ui.wrap(text, 0, 19.0, 444.0);
      double h = rows.size() * 25.0 + 32.0;
      FriendPages.card(g, top, h);
      for (int i = 0; i < rows.size(); i++) {
         double y = top + 34.0 + i * 25.0;
         if (y > 120.0 && y < 980.0) {
            Ui.text(g, text.substring(rows.get(i)[0], rows.get(i)[1]).stripTrailing(), 48.0, y, 0, 19.0, Ui.INK, 0);
         }
      }

      return h;
   }

   private void preview(Graphics2D g) {
      String text = this.phone.field("report").s.toString();
      double top = 150.0 - this.phone.scroll;
      List<int[]> why = Ui.wrap(Words.of("Only this is sent. Operators of the server can read it."), 0, 19.0, 470.0);
      for (int i = 0; i < why.size(); i++) {
         Ui.text(g, Words.of("Only this is sent. Operators of the server can read it.").substring(why.get(i)[0], why.get(i)[1]).strip(), 38.0, top + 20.0 + i * 25.0, 0, 19.0, Ui.GREY, 0);
      }

      double head = why.size() * 25.0 + 14.0;
      double h = this.paper(g, this.phone.host.reportPreview(text), top + head);
      this.phone.lines(g, head + h + 40.0, 134.0, 820.0);
      Ui.fill(g, new Rectangle(0, 806, 540, 154), Ui.PAPER);
      Ui.fill(g, new Rectangle(0, 806, 540, 1), Ui.LINE);
      boolean ready = this.phone.host.noServer() == null;
      this.round(g, "copyreport", "copy", "Copy", 190.0, Ui.SOFT, Ui.INK, () -> this.phone.host.copyReport(text));
      this.round(g, "sendreport", "send", "Send", 350.0, ready ? Ui.BLUE : OFF, Color.WHITE, () -> {
         if (ready) {
            this.phone.host.sendReport(text, () -> this.done("report", "Thank you. The report is sent."));
         } else {
            this.phone.note(this.phone.host.noServer());
         }
      });
      this.phone.title(g, "Check the report", Ui.PAPER);
      this.phone.bar(g, Ui.INK);
   }

   private void reports(Graphics2D g) {
      List<Host.Report> all = this.phone.host.reports();
      double y = 150.0 - this.phone.scroll;
      for (Host.Report r : all) {
         if (y > 30.0 && y < 960.0) {
            int s = this.phone.hot("report" + r.time(), 20.0, y, 500.0, 92.0, () -> this.phone.click(() -> this.phone.go("reportopen", String.valueOf(r.time()), "push")));
            Ui.raise(g, Ui.round(20.0, y, 500.0, 92.0, 22.0), s > 0 ? Ui.SOFT : Ui.CARD, 3.0);
            Ui.text(g, Ui.fit(r.from(), 2, 21.0, 320.0), 42.0, y + 38.0, 2, 21.0, Ui.INK, 0);
            Ui.text(g, this.phone.ago(r.time()), 498.0, y + 38.0, 0, 18.0, Ui.GREY, 2);
            Ui.text(g, Ui.fit(r.text(), 0, 19.5, 455.0), 42.0, y + 68.0, 0, 19.5, Ui.GREY, 0);
         }

         y += 104.0;
      }

      if (all.isEmpty()) {
         this.phone.empty(g, "check", "No reports", "Problems that players report appear here.");
      }

      this.phone.lines(g, all.size() * 104 + 76, 134.0, 960.0);
      this.phone.title(g, "Reports", Ui.PAPER);
      this.phone.foot(g, Ui.PAPER);
   }

   private void one(Graphics2D g) {
      String time = this.phone.page.arg();
      Host.Report r = this.phone.host.reports().stream().filter(x -> String.valueOf(x.time()).equals(time)).findFirst().orElse(null);
      double top = 150.0 - this.phone.scroll;
      double h = 0.0;
      if (r != null) {
         Ui.text(g, Ui.fit(r.from(), 2, 21.0, 300.0), 38.0, top + 22.0, 2, 21.0, Ui.INK, 0);
         Ui.text(g, Phone.format("d MMMM, HH:mm", r.time()), 502.0, top + 22.0, 0, 18.0, Ui.GREY, 2);
         h = 40.0 + this.paper(g, Host.Report.words(r), top + 40.0);
      } else {
         Ui.text(g, Words.of("Loading…"), 270.0, 500.0, 0, 22.0, Ui.GREY, 1);
      }

      this.phone.lines(g, h + 90.0, 134.0, 960.0);
      this.phone.title(g, "Report", Ui.PAPER);
      if (r != null) {
         boolean sure = this.phone.sure.equals("report");
         this.phone.button(g, "delreport", "trash", 490.0, 100.0, 27.0, sure ? Ui.RED : Ui.SOFT, sure ? Color.WHITE : Ui.RED, () -> {
            if (sure) {
               this.phone.sure = "";
               this.phone.host.deleteReport(r.time());
               this.phone.back();
            } else {
               this.phone.sure = "report";
               this.phone.note("Click again to delete this.");
            }
         });
      }

      this.phone.foot(g, Ui.PAPER);
   }
}
