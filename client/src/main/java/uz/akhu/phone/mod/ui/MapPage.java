package uz.akhu.phone.mod.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The map: the ground around the player, friends who share where they are, the last death, and places from chats. */
final class MapPage {
   private static final int TOP = 134;
   private static final int LOW = 800;
   private static final double MIDDLE = (TOP + LOW) / 2.0;
   /** Pixels of the layout for one block. */
   private static final double[] ZOOMS = new double[]{0.5, 1.0, 2.0, 4.0, 8.0};
   /** How the server writes a place into a chat. */
   private static final Pattern PLACE = Pattern.compile("(.*?)\\s+(?:x (-?\\d{1,8}) z (-?\\d{1,8})|(-?\\d{1,8}) (-?\\d{1,8}) (-?\\d{1,8}))");
   private static final long EVERY = 2500L;
   private final Phone phone;
   private int zoom = 2;
   private boolean follows = true;
   private double cx;
   private double cz;
   private Host.MapPoint place;
   /** Whether the place was chosen here and not in a chat. */
   private boolean chosen;
   /** Whether the death point is chosen. */
   private boolean dead;
   private Phone.Page entered;
   /** Names are above all signs, so that no sign hides a name. */
   private final List<Runnable> labels = new ArrayList<>();
   private int friend = -1;
   private long asked;
   private BufferedImage ground;
   private String groundKey = "";

   MapPage(Phone phone) {
      this.phone = phone;
   }

   static Host.MapPoint read(String place) {
      Matcher m = PLACE.matcher(place);
      if (!m.matches()) {
         return null;
      }

      String world = m.group(1).strip();
      return m.group(2) != null
         ? new Host.MapPoint(world, Integer.parseInt(m.group(2)), Host.MapPoint.NO_HEIGHT, Integer.parseInt(m.group(3)))
         : new Host.MapPoint(world, Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)), Integer.parseInt(m.group(6)));
   }

   void enter() {
      if (this.phone.page == this.entered) {
         // Back from a chat or from choosing one: everything is where it was.
         return;
      }

      this.entered = this.phone.page;
      this.chosen = this.dead = false;
      this.place = read(this.phone.page.arg());
      this.follows = true;
      this.friend = -1;
      this.asked = 0L;
      this.zoom = 2;
      Host.MapView map = this.phone.host.map();
      if (this.place != null) {
         this.show(this.place.x(), this.place.z());
      } else {
         this.cx = map.x();
         this.cz = map.z();
      }
   }

   private void show(double x, double z) {
      this.follows = false;
      this.cx = x;
      this.cz = z;
   }

   void drag(int dx, int dy) {
      this.follows = false;
      this.cx = Math.clamp(this.cx - dx / ZOOMS[this.zoom], -3.0E7, 3.0E7);
      this.cz = Math.clamp(this.cz - dy / ZOOMS[this.zoom], -3.0E7, 3.0E7);
   }

   /** A click that is no drag: on a friend it opens the chat, and anywhere else it chooses a place. */
   void click(int x, int y) {
      Host.MapView map = this.phone.host.map();
      if (map.world().isEmpty() || this.elsewhere(map)) {
         return;
      }

      Host.MapFriend near = null;
      for (Host.MapFriend f : map.friends()) {
         if (this.far(f.x(), f.z(), x, y) <= 24.0 && (near == null || this.far(f.x(), f.z(), x, y) < this.far(near.x(), near.z(), x, y))) {
            near = f;
         }
      }

      Host.MapPoint died = map.death();
      if (near != null) {
         this.phone.host.sound("click");
         this.phone.go("thread", near.id(), "push");
      } else if (this.chosen && this.far(this.place.x(), this.place.z(), x, y) <= 24.0) {
         this.phone.host.sound("click");
         this.forget();
      } else if (died != null && died.world().equals(map.world()) && this.far(died.x(), died.z(), x, y) <= 24.0) {
         this.phone.host.sound("click");
         this.forget();
         this.follows = false;
         this.dead = true;
      } else if (this.phone.host.noServer() != null) {
         this.phone.note(this.phone.host.noServer());
      } else {
         this.phone.host.sound("click");
         this.dead = false;
         this.chosen = true;
         this.follows = false;
         double k = ZOOMS[this.zoom];
         this.place = new Host.MapPoint(
            map.world(), (int)Math.floor(this.cx + (x - 270.0) / k), Host.MapPoint.NO_HEIGHT, (int)Math.floor(this.cz + (y - MIDDLE) / k)
         );
      }
   }

   private double far(double x, double z, int px, int py) {
      return Math.hypot(this.sx(x + 0.5) - px, this.sy(z + 0.5) - py);
   }

   private void forget() {
      this.place = null;
      this.chosen = this.dead = false;
   }

   /** Whether the place of a message is not on the map around the player. */
   private boolean elsewhere(Host.MapView map) {
      return this.place != null && (!this.place.world().equals(map.world()) || !this.phone.host.atHome());
   }

   void zoom(int by) {
      this.zoom = Math.clamp(this.zoom + by, 0, ZOOMS.length - 1);
   }

   /** Whether a press here moves the map. */
   boolean on(int y) {
      return y > TOP && y < LOW;
   }

   private double sx(double x) {
      return 270.0 + (x - this.cx) * ZOOMS[this.zoom];
   }

   private double sy(double z) {
      return MIDDLE + (z - this.cz) * ZOOMS[this.zoom];
   }

   private void ground(Graphics2D g) {
      double k = ZOOMS[this.zoom];
      // One pixel of the picture is a cell of two blocks, or more when that would be smaller than a pixel here.
      int step = k * 2.0 >= 1.0 ? 2 : (int)Math.round(1.0 / k);
      double size = step * k;
      int w = (int)Math.ceil(540.0 / size) + 2;
      int h = (int)Math.ceil((LOW - TOP) / size) + 2;
      int x = Math.floorDiv((int)Math.floor(this.cx - 270.0 / k), step) * step;
      int z = Math.floorDiv((int)Math.floor(this.cz - (LOW - TOP) / 2.0 / k), step) * step;
      String key = x + " " + z + " " + step + " " + w + " " + this.phone.now / 1000L;
      if (!key.equals(this.groundKey)) {
         this.groundKey = key;
         this.ground = this.phone.host.terrain(x, z, step, w, h);
      }

      Ui.asIs(() -> {
         Ui.fill(g, new Rectangle(0, TOP, 540, LOW - TOP), new Color(0x2B3038));
         // The lines are the borders of chunks near by, and of eight chunks from far away.
         double each = k >= 1.0 ? 16.0 : 128.0;
         g.setStroke(new BasicStroke(1.0F));
         g.setColor(new Color(255, 255, 255, 14));
         for (double at = Math.floor(x / each) * each; this.sx(at) < 540.0; at += each) {
            g.draw(new java.awt.geom.Line2D.Double(this.sx(at), TOP, this.sx(at), LOW));
         }

         for (double at = Math.floor(z / each) * each; this.sy(at) < LOW; at += each) {
            g.draw(new java.awt.geom.Line2D.Double(0.0, this.sy(at), 540.0, this.sy(at)));
         }
      });
      if (this.ground != null) {
         Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
         java.awt.geom.AffineTransform at = java.awt.geom.AffineTransform.getTranslateInstance(this.sx(x), this.sy(z));
         at.scale(size, size);
         g.drawImage(this.ground, at, null);
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
      }
   }

   /** An icon in a label says that a click does something. */
   private static void label(Graphics2D g, String text, String icon, double x, double y) {
      double more = icon.isEmpty() ? 0.0 : 21.0;
      double w = Ui.width(text, 1, 16.5) + 20.0 + more;
      double left = Math.clamp(x - w / 2.0, 10.0, 530.0 - w);
      Ui.fill(g, Ui.round(left, y, w, 26.0, 13.0), new Color(20, 20, 24, 205));
      if (!icon.isEmpty()) {
         Icons.draw(g, icon, left + 18.0, y + 13.0, 15.0, Color.WHITE);
      }

      Ui.text(g, text, left + (w + more) / 2.0, y + 18.5, 1, 16.5, Color.WHITE, 1);
   }

   private void sign(Graphics2D g, String icon, Color c, double x, double z, String text) {
      double px = this.sx(x + 0.5);
      double py = this.sy(z + 0.5);
      if (px > -40.0 && px < 580.0 && py > TOP - 40.0 && py < LOW + 60.0) {
         Shape round = Ui.circle(px, py, 18.0);
         Ui.shadow(g, round, 5.0, 0.3);
         Ui.fill(g, round, Color.WHITE);
         Ui.raise(g, Ui.circle(px, py, 15.5), c, 0.6);
         Icons.draw(g, icon, px, py, 20.0, Color.WHITE);
         // A friend has the name below. Everything else has it above, because a friend may stand there.
         double at = icon.equals("person") ? py + 21.0 : (icon.equals("pin") ? py - 47.0 : py - 46.0);
         this.labels.add(() -> label(g, text, icon.equals("person") ? "message" : "", px, at));
      }
   }

   void draw(Graphics2D g) {
      Host.MapView map = this.phone.host.map();
      boolean here = !map.world().isEmpty();
      if (this.phone.now - this.asked > EVERY) {
         this.asked = this.phone.now;
         this.phone.host.loadMap();
      }

      this.phone.wake(500);
      if (this.follows) {
         this.cx = map.x() + 0.5;
         this.cz = map.z() + 0.5;
      }

      boolean other = here && this.elsewhere(map);
      boolean night = Ui.night;
      Ui.night = false;
      try {
         if (here && !other) {
            this.ground(g);
         } else {
            Ui.fill(g, new Rectangle(0, TOP, 540, LOW - TOP), new Color(0x2B3038));
         }

         g.setClip(new Rectangle(0, TOP, 540, LOW - TOP));
         if (!here && this.place == null) {
            Icons.draw(g, "map", 270.0, 410.0, 90.0, new Color(0x596270));
            Ui.text(g, Ui.fit(Words.of("Join a world to see the map."), 1, 22.0, 500.0), 270.0, 500.0, 1, 22.0, Color.WHITE, 1);
         }

         if (here && !other) {
            Host.MapPoint died = map.death();
            if (died != null && died.world().equals(map.world())) {
               this.sign(g, "skull", new Color(0x8E2B3A), died.x(), died.z(), Words.of("You died here"));
            }

            for (Host.MapFriend f : map.friends()) {
               this.sign(g, "person", new Color(0x1F9D55), f.x(), f.z(), Ui.fit(f.name(), 1, 16.5, 160.0));
            }

            double px = this.sx(map.x() + 0.5);
            double py = this.sy(map.z() + 0.5);
            Ui.fill(g, Ui.circle(px, py, 21.0), new Color(10, 122, 255, 60));
            Ui.fill(g, Ui.circle(px, py, 11.0), Color.WHITE);
            Ui.fill(g, Ui.circle(px, py, 8.0), Ui.BLUE);
         }

         if (this.place != null) {
            this.sign(g, "pin", Ui.RED, this.place.x(), this.place.z(), this.place.numbers());
         }

         this.labels.forEach(Runnable::run);
         g.setClip(null);
         this.buttons(g, map, here);
      } finally {
         this.labels.clear();
         Ui.night = night;
      }

      this.card(g, map, here, other);
      this.phone.title(g, "Map", Color.WHITE);
      this.phone.bar(g, Ui.INK);
   }

   private void buttons(Graphics2D g, Host.MapView map, boolean here) {
      Color glass = new Color(20, 20, 24, 175);
      double y = TOP + 40.0;
      this.phone.button(g, "mapin", "plus", 500.0, y, 25.0, glass, Color.WHITE, () -> this.zoom(1));
      this.phone.button(g, "mapout", "minus", 500.0, y + 60.0, 25.0, glass, Color.WHITE, () -> this.zoom(-1));
      y = LOW - 40.0;
      if (here) {
         this.phone.button(g, "mapme", "target", 500.0, y, 25.0, this.follows ? Ui.BLUE : glass, Color.WHITE, () -> {
            this.forget();
            this.follows = true;
         });
         y -= 60.0;
         if (map.death() != null) {
            this.phone.button(g, "mapdeath", "skull", 500.0, y, 25.0, glass, Color.WHITE, () -> {
               Host.MapPoint died = map.death();
               this.forget();
               this.dead = true;
               this.place = died.world().equals(map.world()) ? null : died;
               this.show(died.x() + 0.5, died.z() + 0.5);
            });
            y -= 60.0;
         }

         List<Host.MapFriend> friends = map.friends();
         if (!friends.isEmpty()) {
            this.phone.button(g, "mapfriend", "people", 500.0, y, 25.0, glass, Color.WHITE, () -> {
               this.friend = (this.friend + 1) % friends.size();
               this.forget();
               this.show(friends.get(this.friend).x() + 0.5, friends.get(this.friend).z() + 0.5);
            });
         }
      }
   }

   /** Where this is, and the switch that lets friends see it. */
   private void card(Graphics2D g, Host.MapView map, boolean here, boolean other) {
      Ui.fill(g, new Rectangle(0, LOW, 540, 160), Color.WHITE);
      Ui.asIs(() -> Ui.fill(g, new Rectangle(0, LOW - 12, 540, 12), Ui.down(LOW - 12, new Color(0, 0, 0, 0), LOW, new Color(0, 0, 0, 70))));
      Ui.asIs(() -> Ui.fill(g, new Rectangle(0, TOP, 540, 12), Ui.down(TOP, new Color(0, 0, 0, 80), TOP + 12, new Color(0, 0, 0, 0))));
      Host.MapPoint died = map.death();
      String text;
      if (this.dead && died != null) {
         text = Words.of("Death point") + "  " + died.numbers();
         if (here && died.world().equals(map.world())) {
            text += "  ·  " + Words.of("%s blocks", Math.round(Math.hypot(died.x() - map.x(), died.z() - map.z())));
         }
      } else if (this.place != null) {
         text = Words.of(this.place.world()) + "  " + this.place.numbers();
         if (here && !other) {
            text += "  ·  " + Words.of("%s blocks", Math.round(Math.hypot(this.place.x() - map.x(), this.place.z() - map.z())));
         }
      } else {
         text = here ? Words.of(map.world()) + "  " + map.x() + "  " + map.y() + "  " + map.z() : Words.of("No world");
      }

      boolean picked = this.dead && died != null || this.chosen;
      String line = Ui.fit(text, 1, 20.0, picked ? 436.0 : 500.0);
      Ui.text(g, line, 24.0, LOW + 32.0, 1, 20.0, Ui.INK, 0);
      if (picked) {
         String what = this.dead ? "death" : "spot " + this.place.world() + "  x " + this.place.x() + " z " + this.place.z();
         this.phone.button(g, "mapsend", "send", 499.0, LOW + 25.0, 19.0, Ui.BLUE, Color.WHITE, () -> {
            if (this.phone.host.noServer() != null) {
               this.phone.note(this.phone.host.noServer());
            } else {
               this.phone.go("forward", what, "push");
            }
         });
      } else if (here && !other && this.phone.host.noServer() == null) {
         String hint = Words.of("Click to choose a place");
         if (Ui.width(line, 1, 20.0) + Ui.width(hint, 0, 17.0) < 470.0) {
            Ui.text(g, hint, 516.0, LOW + 32.0, 0, 17.0, Ui.GREY, 2);
         }
      }

      Ui.fill(g, new Rectangle(24, LOW + 48, 516, 1), Ui.LINE);
      boolean on = map.sharing();
      int s = this.phone.hot("mapshare", 0.0, LOW + 50.0, 540.0, 76.0, () -> this.phone.click(() -> {
         if (this.phone.host.noServer() != null) {
            this.phone.note(this.phone.host.noServer());
         } else {
            this.phone.host.shareLocation(!on);
         }
      }));
      if (s > 0) {
         Ui.fill(g, new Rectangle(0, LOW + 50, 540, 76), new Color(0, 0, 0, s == 2 ? 26 : 12));
      }

      Ui.text(g, Ui.fit(Words.of("Friends see where I am"), 1, 22.0, 380.0), 24.0, LOW + 82.0, 1, 22.0, Ui.INK, 0);
      Ui.text(g, Ui.fit(Words.of(on ? "Your friends see you on their map" : "Off: nobody sees you"), 0, 18.0, 380.0), 24.0, LOW + 108.0, 0, 18.0, Ui.GREY, 0);
      Phone.knob(g, on, LOW + 66.0);
   }
}
