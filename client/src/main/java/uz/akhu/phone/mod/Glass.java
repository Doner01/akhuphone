package uz.akhu.phone.mod;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;
import uz.akhu.phone.mod.ui.Case;
import uz.akhu.phone.mod.ui.Phone;

final class Glass {
   private static final int MIPS = 3;
   private static final Glass.Pose OPEN = new Glass.Pose(0.42, 0.52, 0.88, -5.0, 10.0);
   private static final Glass.Pose AWAY = new Glass.Pose(0.42, 1.65, 0.88, -5.0, 25.0);
   private static final Glass.Pose CORNER = new Glass.Pose(0.1, 0.7, 0.5, 14.0, 6.0);
   /** The same on the other side, where it does not cover the chat. */
   private static final Glass.Pose CORNER_RIGHT = new Glass.Pose(1.0 - CORNER.x, CORNER.y, CORNER.size, -CORNER.turn, CORNER.lean);
   /** While the player walks around with the phone open, it moves aside and leaves the view free. */
   private static final Glass.Pose WALK = new Glass.Pose(0.83, 0.52, 0.72, -10.0, 6.0);
   /** An open phone at the side of the screen that the player chose. */
   private static final Glass.Pose RIGHT = new Glass.Pose(0.8, OPEN.y, OPEN.size, -9.0, 8.0);
   private static final Glass.Pose LEFT = RIGHT.mirror();
   private static final Glass.Pose WALK_LEFT = WALK.mirror();
   /** How far the open phone is from the middle: -1 at the left, 1 at the right. */
   private double at;
   private double walkLeft;
   private boolean moves;
   private double speed;
   private double step;
   /** The free room around an open phone, as a part of the screen. */
   private static final double EDGE = 0.015;
   private double aside;
   private boolean walking;
   /** Lying on its side the phone is as high as it was wide, so there is room to make it bigger. */
   private static final double WIDE = 1.2;
   private volatile boolean wide;
   private double rolled;
   private double roll;
   private boolean turned;
   private Glass.Pose turnOf;
   private double[] turn;
   private double rollOf;
   private double rollCos = 1.0;
   private double rollSin;
   /** Draws what the camera sees, also where the game left it transparent. */
   private static final RenderPipeline VIEW = view(RenderPipelines.GUI_OPAQUE_TEXTURED_BACKGROUND);
   private final Film film;
   private final Supplier<TextureSetup> web;
   private final Supplier<Shots.Seen> seen;
   private final Glass.Layer screen = new Glass.Layer("screen");
   private final Glass.Layer front = new Glass.Layer("case");
   private final Glass.Layer side = new Glass.Layer("side");
   private final Glass.Layer banner = new Glass.Layer("banner");
   private final Glass.Layer own = new Glass.Layer("own camera");
   private final Glass.Layer other = new Glass.Layer("other camera");
   private final Glass.Layer mark = new Glass.Layer("mark");
   private final Glass.Layer webcam = new Glass.Layer("webcam preview");
   private String marked = "";
   private volatile List<Phone.Video> videos = List.of();
   private String colour = "";
   private double shown;
   private Glass.Pose rest = AWAY;
   private Glass.Pose now = AWAY;
   private long last;
   private double bannerIn;
   private int w;
   private int h;
   /** Whether the monitor shows more than half of a Full HD picture on the phone. */
   private volatile boolean fine;

   private static RenderPipeline view(RenderPipeline like) {
      RenderPipeline.Builder view = RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("akhuphone", "pipeline/view"))
         .withVertexShader(like.getShaders().get(ShaderType.VERTEX))
         .withFragmentShader(Identifier.fromNamespaceAndPath("akhuphone", "core/view"))
         .withVertexBinding(0, like.getVertexFormatBinding(0))
         .withPrimitiveTopology(like.getPrimitiveTopology())
         .withColorTargetState(like.getColorTargetStates().get(0))
         .withDepthStencilState(Optional.ofNullable(like.getDepthStencilState()))
         .withCull(like.isCull());
      like.getBindGroupLayouts().forEach(view::withBindGroupLayout);
      return view.build();
   }

   Glass(Film film) {
      this(film, () -> null, () -> null);
   }

   Glass(Film film, Supplier<TextureSetup> web, Supplier<Shots.Seen> seen) {
      this.seen = seen;
      this.web = web;
      this.film = film;
      // Getting a picture ready takes some milliseconds. This way the game does not wait for it.
      film.screens(image -> this.own.put(this.fine ? image : half(image), false), image -> this.other.put(image, false));
   }

   /** On a usual monitor the phone is not wider than half of a Full HD picture, so the rest would be sent for nothing. */
   static BufferedImage half(BufferedImage image) {
      int w = image.getWidth();
      int h = image.getHeight();
      if (Math.min(w, h) < 1080) {
         return image;
      }

      BufferedImage small = new BufferedImage(w / 2, h / 2, BufferedImage.TYPE_INT_RGB);
      Layer.half(Pictures.pixels(image), w, h, Pictures.pixels(small), 0, h / 2);
      return small;
   }

   void screen(BufferedImage image, List<Phone.Video> video, String rgb) {
      if (!rgb.equals(this.colour)) {
         this.colour = rgb;

         int c;
         try {
            c = Integer.parseInt(rgb, 16);
         } catch (NumberFormatException var6) {
            c = 14688288;
         }

         this.front.put(Case.front(c), false);
         this.side.put(Case.side(c), false);
      }

      this.screen.put(image, true);
      this.videos = List.copyOf(video);
   }

   void wide(boolean yes) {
      this.wide = yes;
   }

   void moves(boolean there, double speed, boolean walking) {
      this.moves = there;
      this.speed = this.speed + (speed - this.speed) * 0.15;
      this.walking = walking;
   }

   /** Moves an open phone back onto the screen, and makes it smaller where the window is too narrow for it. */
   private Glass.Pose inside(Glass.Pose pose, double t) {
      for (int i = 0; i < 3; i++) {
         double[] edge = this.edges(pose);
         double wide = (edge[2] - edge[0]) / (1.0 - 2.0 * EDGE);
         double high = (edge[3] - edge[1]) / (1.0 - 2.0 * EDGE);
         double much = Math.max(1.0, Math.max(wide, high));
         double x = Math.max(0.0, EDGE - edge[0]) - Math.max(0.0, edge[2] - 1.0 + EDGE);
         double y = Math.max(0.0, EDGE - edge[1]) - Math.max(0.0, edge[3] - 1.0 + EDGE);
         if (much > 1.0) {
            pose = pose.to(new Glass.Pose(0.5, 0.5, pose.size / much, pose.turn, pose.lean), t);
         } else {
            pose = new Glass.Pose(pose.x + x * t, pose.y + y * t, pose.size, pose.turn, pose.lean);
         }
      }

      return pose;
   }

   /** Left, top, right and bottom of the case as parts of the screen. */
   private double[] edges(Glass.Pose pose) {
      Glass.Pose before = this.now;
      this.now = pose;
      double[] edge = new double[]{9.0, 9.0, -9.0, -9.0};
      for (double[] corner : new double[][]{{0.0, 0.0}, {604.0, 0.0}, {0.0, 1024.0}, {604.0, 1024.0}}) {
         for (double depth : new double[]{0.0, 45.0}) {
            double[] at = this.project(corner[0], corner[1], depth);
            edge[0] = Math.min(edge[0], at[0] / this.w);
            edge[1] = Math.min(edge[1], at[1] / this.h);
            edge[2] = Math.max(edge[2], at[0] / this.w);
            edge[3] = Math.max(edge[3], at[1] / this.h);
         }
      }

      this.now = before;
      return edge;
   }

   /** Where the case would be in a window of this size, for tests. */
   double[] place(int w, int h, boolean walks, boolean lies, String place) {
      this.w = w;
      this.h = h;
      this.roll = lies ? -Math.PI / 2.0 : 0.0;
      Glass.Pose pose = open(place, walks ? 1.0 : 0.0);
      return this.edges(this.inside(lies ? new Glass.Pose(pose.x, pose.y, pose.size * WIDE, pose.turn * 0.4, pose.lean * 0.5) : pose, 1.0));
   }

   /** Where the small phone of a call would be in a window of this size, for tests. */
   double[] small(int w, int h, boolean right) {
      this.w = w;
      this.h = h;
      this.roll = 0.0;
      return this.edges(this.inside(right ? CORNER_RIGHT : CORNER, 1.0));
   }

   /** Breathing while standing, and a swing with every step. */
   private Glass.Pose sway(Glass.Pose pose, double seconds, long time) {
      this.step += seconds * 9.0 * Math.min(1.0, this.speed);
      double breath = Math.sin(time / 1.0E9 * 1.3) * 0.0012;
      return new Glass.Pose(
         pose.x + Math.sin(this.step) * 0.007 * this.speed,
         pose.y + breath + Math.abs(Math.cos(this.step)) * 0.011 * this.speed,
         pose.size,
         pose.turn + Math.sin(this.step) * 1.1 * this.speed,
         pose.lean + breath * 300.0
      );
   }

   void banner(BufferedImage image) {
      this.banner.put(image, false);
   }

   /** The next place of an open phone. While walking it is always at a side, so there it only changes the side. */
   static String next(String place, boolean walks) {
      if (walks) {
         return place.equals("left") ? "right" : "left";
      }

      return switch (place) {
         case "right" -> "left";
         case "left" -> "middle";
         default -> "right";
      };
   }

   private static double from(String place) {
      return place.equals("left") ? -1.0 : (place.equals("right") ? 1.0 : 0.0);
   }

   private static Glass.Pose open(String place, double walk) {
      return open(from(place), place.equals("left") ? 1.0 : 0.0, walk);
   }

   private static Glass.Pose open(double at, double walkLeft, double walk) {
      return OPEN.to(at < 0.0 ? LEFT : RIGHT, Math.abs(at)).to(WALK.to(WALK_LEFT, walkLeft), walk);
   }

   void draw(GuiGraphicsExtractor g, boolean open, boolean corner, boolean right, String place) {
      long time = System.nanoTime();
      double step = Math.min(0.1, (time - this.last) / 1.0E9);
      this.last = time;
      this.w = g.guiWidth();
      this.h = g.guiHeight();
      this.fine = net.minecraft.client.Minecraft.getInstance().getWindow().getHeight() > 1250;
      this.shown = Math.clamp(this.shown + (open ? step : -step) / 0.2, 0.0, 1.0);
      Glass.Pose aim = corner ? this.inside(right ? CORNER_RIGHT : CORNER, 1.0) : AWAY;
      this.rest = this.rest.to(aim, Math.min(1.0, step * 12.0));
      double t = 1.0 - (1.0 - this.shown) * (1.0 - this.shown) * (1.0 - this.shown);
      this.aside = Math.clamp(this.aside + (this.walking ? step : -step) / 0.25, 0.0, 1.0);
      double k = this.aside * this.aside * (3.0 - 2.0 * this.aside);
      double pull = open && this.shown > 0.0 ? Math.min(1.0, step * 12.0) : 1.0;
      this.at += (from(place) - this.at) * pull;
      this.walkLeft += ((place.equals("left") ? 1.0 : 0.0) - this.walkLeft) * pull;
      this.now = this.rest.to(open(this.at, this.walkLeft, k), t);
      boolean lies = this.wide && open;
      this.rolled = Math.clamp(this.rolled + (lies ? step : -step) / 0.28, 0.0, 1.0);
      double r = this.rolled * this.rolled * (3.0 - 2.0 * this.rolled);
      this.roll = -Math.PI / 2.0 * r;
      this.now = new Glass.Pose(this.now.x, this.now.y, this.now.size * (1.0 + (WIDE - 1.0) * r), this.now.turn * (1.0 - 0.6 * r), this.now.lean * (1.0 - 0.5 * r));
      if (open) {
         this.now = this.inside(this.now, t);
      }

      if (this.moves && open) {
         this.now = this.sway(this.now, step, time);
      }

      if (open || corner || this.now.y < 1.5) {
         this.phone(g);
      }

      this.banner(g, step);
   }

   private void phone(GuiGraphicsExtractor g) {
      TextureSetup glass = this.screen.view();
      TextureSetup cover = this.front.view();
      TextureSetup back = this.side.view();
      if (glass != null && cover != null && back != null) {
         for (int depth = 45; depth > 0; depth -= 9) {
            this.add(g, RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, back, 0.0, 0.0, 604.0, 1024.0, 0.0, depth, 0.0, 0.0, 1.0, 1.0);
         }

         g.nextStratum();

         for (Phone.Video v : this.videos) {
            if (v.web()) {
               TextureSetup page = this.web.get();
               if (page != null) {
                  // Two lines more at the top and the bottom, so the case does not show through the edge of the hole.
                  this.turned = v.lies();
                  double more = 2.0 / (this.turned ? v.w() : v.h());
                  int x = this.turned ? 2 : 0;
                  int y = 2 - x;
                  this.add(g, RenderPipelines.GUI_TEXTURED, page, 32 + v.x() - x, 32 + v.y() - y, v.w() + 2 * x, v.h() + 2 * y, 0.0, 0.0, 0.0, -more, 1.0, 1.0 + more);
                  this.turned = false;
                  g.nextStratum();
               }

               continue;
            }

            Shots.Seen seen = v.own() ? this.seen.get() : null;
            if (seen != null) {
               this.turned = this.rolled > 0.5;
               double box = this.turned ? (double)v.h() / v.w() : (double)v.w() / v.h();
               double halfX = Math.min(1.0, box / seen.shape()) / seen.zoom() / 2.0;
               double halfY = Math.min(1.0, seen.shape() / box) / seen.zoom() / 2.0;
               this.add(g, VIEW, seen.texture(), 32 + v.x(), 32 + v.y(), v.w(), v.h(), v.r(), 0.0, 0.5 - halfX, 0.5 + halfY, 0.5 + halfX, 0.5 - halfY);
               this.turned = false;
               g.nextStratum();
               continue;
            }

            BufferedImage picture = v.own() ? this.film.own() : this.film.other();
            Glass.Layer layer = v.own() ? this.own : this.other;
            TextureSetup moving = layer.view();
            if (moving != null && picture != null) {
               this.turned = this.rolled > 0.5;
               double box = this.turned ? (double)v.h() / v.w() : (double)v.w() / v.h();
               double is = (double)picture.getWidth() / picture.getHeight();
               double cutX = is > box ? (1.0 - box / is) / 2.0 : 0.0;
               double cutY = is < box ? (1.0 - is / box) / 2.0 : 0.0;
               this.add(g, RenderPipelines.GUI_TEXTURED, moving, 32 + v.x(), 32 + v.y(), v.w(), v.h(), v.r(), 0.0, cutX, cutY, 1.0 - cutX, 1.0 - cutY);
               this.turned = false;
               g.nextStratum();
            }
         }

         this.add(g, RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, glass, 32.0, 32.0, 540.0, 960.0, 0.0, 0.0, 0.0, 0.0, 1.0, 1.0);
         g.nextStratum();
         this.add(g, RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, cover, 0.0, 0.0, 604.0, 1024.0, 0.0, 0.0, 0.0, 0.0, 1.0, 1.0);
         g.nextStratum();
      }
   }

   private void add(
      GuiGraphicsExtractor g,
      RenderPipeline how,
      TextureSetup texture,
      double x,
      double y,
      double bw,
      double bh,
      double r,
      double depth,
      double u0,
      double v0,
      double u1,
      double v1
   ) {
      int columns = 8;
      int round = r > 0.0 ? 8 : 0;
      int middle = 14;
      int rows = middle + 2 * round;
      // Neighbours share their corners, so every point is worked out once.
      float[] points = new float[(rows + 1) * (columns + 1) * 4];
      int at = 0;
      for (int row = 0; row <= rows; row++) {
         double py = line(row, round, middle, r, bh);
         double in = inset(py, r, bh);

         for (int c = 0; c <= columns; c++) {
            double px = in + (double)c / columns * (bw - 2.0 * in);
            double[] s = this.project(x + px, y + py, depth);
            points[at++] = (float)s[0];
            points[at++] = (float)s[1];
            // On a phone that lies on its side the picture still stands upright.
            points[at++] = (float)(u0 + (u1 - u0) * (this.turned ? py / bh : px / bw));
            points[at++] = (float)(v0 + (v1 - v0) * (this.turned ? 1.0 - px / bw : py / bh));
         }
      }

      float[] corners = new float[rows * columns * 16];
      int line = (columns + 1) * 4;
      at = 0;
      for (int row = 0; row < rows; row++) {
         for (int c = 0; c < columns; c++) {
            int one = row * line + c * 4;
            System.arraycopy(points, one, corners, at, 4);
            System.arraycopy(points, one + line, corners, at + 4, 8);
            System.arraycopy(points, one + 4, corners, at + 12, 4);
            at += 16;
         }
      }

      put(g, how, texture, corners, -1);
   }

   private static double line(int row, int round, int middle, double r, double h) {
      if (row < round) {
         return r * row / round;
      } else {
         return row > round + middle ? h - r + r * (row - round - middle) / round : r + (h - 2.0 * r) * (row - round) / middle;
      }
   }

   private static double inset(double y, double r, double h) {
      double d = y < r ? r - y : (y > h - r ? y - h + r : 0.0);
      return d <= 0.0 ? 0.0 : r - Math.sqrt(Math.max(0.0, r * r - d * d));
   }

   private static void put(GuiGraphicsExtractor g, RenderPipeline how, TextureSetup texture, float[] corners, int color) {
      float left = Float.MAX_VALUE;
      float top = Float.MAX_VALUE;
      float right = -Float.MAX_VALUE;
      float bottom = -Float.MAX_VALUE;

      for (int i = 0; i < corners.length; i += 4) {
         left = Math.min(left, corners[i]);
         right = Math.max(right, corners[i]);
         top = Math.min(top, corners[i + 1]);
         bottom = Math.max(bottom, corners[i + 1]);
      }

      int x = (int)Math.floor(left);
      int y = (int)Math.floor(top);
      ((GuiState)g)
         .akhuphone$state()
         .addGuiElement(new Glass.Mesh(how, texture, corners, color, new ScreenRectangle(x, y, (int)Math.ceil(right) - x, (int)Math.ceil(bottom) - y)));
   }

   /** The last three are for the depth. Kept until the phone moves, because a frame asks for it thousands of times. */
   private double[] turn() {
      if (this.now != this.turnOf) {
         double a = Math.toRadians(this.now.turn);
         double b = Math.toRadians(this.now.lean);
         this.turnOf = this.now;
         this.turn = new double[]{
            Math.cos(a), 0.0, Math.sin(a) * Math.sin(b), Math.cos(b), Math.sin(a) * Math.cos(b), -Math.sin(b), -Math.sin(a), Math.cos(a) * Math.sin(b), Math.cos(a) * Math.cos(b)
         };
      }

      return this.turn;
   }

   private double far() {
      return this.h * this.now.size * 2.6;
   }

   double[] project(double px, double py, double depth) {
      double s = this.h * this.now.size / 1024.0;
      double flatX = (px - 302.0) * s;
      double flatY = (py - 512.0) * s;
      if (this.roll != this.rollOf) {
         this.rollOf = this.roll;
         this.rollCos = Math.cos(this.roll);
         this.rollSin = Math.sin(this.roll);
      }

      double x = flatX * this.rollCos - flatY * this.rollSin;
      double y = flatX * this.rollSin + flatY * this.rollCos;
      double[] m = this.turn();
      double d = depth * s;
      double sx = m[0] * x + m[1] * y + m[6] * d;
      double sy = m[2] * x + m[3] * y + m[7] * d;
      double sz = m[4] * x + m[5] * y + m[8] * d;
      double k = this.far() / (this.far() + sz);
      return new double[]{this.now.x * this.w + sx * k, this.now.y * this.h + sy * k};
   }

   private Phone.Video page() {
      for (Phone.Video v : this.videos) {
         if (v.web()) {
            return v;
         }
      }

      return null;
   }

   /** How wide and high the page in the browser is, or null without one. */
   int[] pageSize() {
      Phone.Video v = this.page();
      return v == null ? null : (v.lies() ? new int[]{v.h(), v.w()} : new int[]{v.w(), v.h()});
   }

   /** Where this point is on the page in the browser. The last number is 1 on the page and 0 outside. */
   int[] onPage(double mx, double my) {
      Phone.Video v = this.page();
      if (v == null) {
         return new int[3];
      }

      int[] at = this.point(mx, my);
      int x = at[0] - v.x();
      int y = at[1] - v.y();
      int in = x >= 0 && x < v.w() && y >= 0 && y < v.h() ? 1 : 0;
      return v.lies() ? new int[]{y, v.w() - 1 - x, in} : new int[]{x, y, in};
   }

   int[] point(double mx, double my) {
      double s = this.h * this.now.size / 1024.0;
      double dx = mx - this.now.x * this.w;
      double dy = my - this.now.y * this.h;
      double f = this.far();
      double[] m = this.turn();
      double a = f * m[0] - dx * m[4];
      double b = f * m[1] - dx * m[5];
      double c = f * m[2] - dy * m[4];
      double d = f * m[3] - dy * m[5];
      double det = a * d - b * c;
      double x = (dx * f * d - b * dy * f) / det;
      double y = (a * dy * f - dx * f * c) / det;
      double flatX = x * Math.cos(this.roll) + y * Math.sin(this.roll);
      double flatY = y * Math.cos(this.roll) - x * Math.sin(this.roll);
      return new int[]{(int)Math.round(flatX / s + 302.0 - 32.0), (int)Math.round(flatY / s + 512.0 - 32.0)};
   }

   private void banner(GuiGraphicsExtractor g, double step) {
      TextureSetup texture = this.banner.view();
      this.bannerIn = texture == null ? 0.0 : Math.min(1.0, this.bannerIn + step / 0.2);
      if (texture != null) {
         double[] b = this.bannerBox();
         float x0 = (float)b[0];
         float y0 = (float)b[1];
         float x1 = (float)(b[0] + b[2]);
         float y1 = (float)(b[1] + b[3]);
         g.nextStratum();
         put(
            g,
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            texture,
            new float[]{x0, y0, 0.0F, 0.0F, x0, y1, 0.0F, 1.0F, x1, y1, 1.0F, 1.0F, x1, y0, 1.0F, 0.0F},
            -1
         );
      }
   }

   private double[] bannerBox() {
      double bw = Math.min(this.w * 0.36, this.h * 0.64);
      double bh = bw * 132.0 / 640.0;
      return new double[]{(this.w - bw) / 2.0, this.h * 0.02 - (1.0 - this.bannerIn) * bh * 1.3, bw, bh};
   }

   void marks(GuiGraphicsExtractor g, boolean camera, boolean mic, BufferedImage picture, boolean phone) {
      String text = (camera ? "WEBCAM ON" : "") + (camera && mic ? "   " : "") + (mic ? "MIC ON" : "");
      if (!text.isEmpty()) {
         if (!text.equals(this.marked)) {
            this.marked = text;
            this.mark.put(paint(text, camera), false);
         }

         g.nextStratum();
         float mh = this.h * 0.032F;
         float mw = mh * this.mark.w / this.mark.h;
         // An open phone at the left would be under the signs.
         boolean right = this.shown > 0.0 && this.at < -0.5;
         flat(g, this.mark, right ? this.w * 0.98F - mw : this.w * 0.02F, this.h * 0.395F, mw, mh);
         if (camera && (!phone || !this.videos.stream().anyMatch(Phone.Video::own))) {
            this.webcam.put(picture, false);
            if (picture != null) {
               flat(g, this.webcam, right ? this.w * 0.98F - this.h * 0.09F : this.w * 0.02F, this.h * 0.435F, this.h * 0.09F, this.h * 0.16F);
            }
         }
      }
   }

   private static void flat(GuiGraphicsExtractor g, Glass.Layer layer, float x, float y, float bw, float bh) {
      TextureSetup texture = layer.view();
      if (texture != null) {
         put(
            g,
            RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
            texture,
            new float[]{x, y, 0.0F, 0.0F, x, y + bh, 0.0F, 1.0F, x + bw, y + bh, 1.0F, 1.0F, x + bw, y, 1.0F, 0.0F},
            -1
         );
      }
   }

   private static BufferedImage paint(String text, boolean camera) {
      Font font;
      try (InputStream in = Glass.class.getResourceAsStream("/assets/akhuphone/font/inter-semibold.ttf")) {
         font = Font.createFont(0, in).deriveFont(32.0F);
      } catch (Exception var8) {
         font = new Font("SansSerif", 1, 32);
      }

      int width = (int)font.getStringBounds(text, new FontRenderContext(null, true, true)).getWidth() + 80 & -4;
      BufferedImage image = new BufferedImage(width, 64, 3);
      Graphics2D g = image.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setColor(camera ? new Color(14688288) : new Color(20, 20, 24, 190));
      g.fillRoundRect(0, 0, width, 64, 64, 64);
      g.setColor(camera ? Color.WHITE : new Color(16729402));
      g.fillOval(24, 24, 16, 16);
      g.setColor(Color.WHITE);
      g.setFont(font);
      g.drawString(text, 52, 44);
      g.dispose();
      return image;
   }

   int[] bannerPoint(double mx, double my) {
      double[] b = this.bannerBox();
      return this.bannerIn != 0.0 && !(mx < b[0]) && !(my < b[1]) && !(mx > b[0] + b[2]) && !(my > b[1] + b[3])
         ? new int[]{(int)((mx - b[0]) * 640.0 / b[2]), (int)((my - b[1]) * 132.0 / b[3])}
         : null;
   }

   void close() {
      for (Glass.Layer layer : List.of(this.screen, this.front, this.side, this.banner, this.own, this.other, this.mark, this.webcam)) {
         layer.close();
      }
   }

   static final class Layer {
      private final ReentrantLock lock = new ReentrantLock();
      private final String name;
      ByteBuffer data;
      private int[][] levels;
      private int wide;
      private int w;
      private int h;
      /** The rows that are not on the graphics card yet. */
      int top;
      int end;
      private volatile boolean fresh;
      private volatile BufferedImage last;
      private GpuTexture texture;
      private GpuTextureView view;

      Layer(String name) {
         this.name = name;
      }

      void put(BufferedImage image, boolean again) {
         if (image != this.last || again) {
            this.last = image;
            if (image != null) {
               this.fill(image);
            }
         }
      }

      /** The arrays are kept for the next picture, and a picture that did not change is not sent to the graphics card again. */
      private synchronized void fill(BufferedImage image) {
         int width = image.getWidth();
         int height = image.getHeight();
         int[] from = Pictures.pixels(image);
         int solid = image.getColorModel().hasAlpha() ? 0 : -16777216;
         boolean same = this.levels != null && this.wide == width && this.levels[0].length == width * height;
         if (!same) {
            this.levels = new int[MIPS][];
            for (int l = 0; l < MIPS; l++) {
               this.levels[l] = new int[(width >> l) * (height >> l)];
            }

            this.wide = width;
         }

         // Mostly only a few rows are new, like a blinking line in a text. Only those are made smaller and sent.
         int[] first = this.levels[0];
         int top = height;
         int end = 0;
         for (int y = 0; y < height; y++) {
            int changed = 0;
            for (int i = y * width, to = i + width; i < to; i++) {
               int c = from[i] | solid;
               int now = c & -16711936 | c >> 16 & 0xFF | (c & 0xFF) << 16;
               changed |= now ^ first[i];
               first[i] = now;
            }

            if (changed != 0) {
               top = Math.min(top, y);
               end = y + 1;
            }
         }

         if (!same) {
            top = 0;
            end = height;
         } else if (end == 0) {
            if (this.fresh || this.view != null) {
               return;
            }

            end = height;
            top = 0;
         }

         // A row of the smallest picture stands for four of the big one.
         int each = 1 << MIPS - 1;
         top = top / each * each;
         end = Math.min(height, (end + each - 1) / each * each);
         for (int l = 1; l < MIPS; l++) {
            half(this.levels[l - 1], width >> l - 1, height >> l - 1, this.levels[l], top >> l, rows(end, height, l));
         }

         this.lock.lock();

         try {
            int size = 0;

            for (int[] level : this.levels) {
               size += level.length * 4;
            }

            if (this.data == null || this.data.capacity() != size || this.w != width || this.h != height) {
               this.data = ByteBuffer.allocateDirect(size).order(ByteOrder.LITTLE_ENDIAN);
               top = 0;
               end = height;
            }

            IntBuffer out = this.data.asIntBuffer();
            int at = 0;
            for (int l = 0; l < MIPS; l++) {
               int across = width >> l;
               int start = (top >> l) * across;
               out.put(at + start, this.levels[l], start, rows(end, height, l) * across - start);
               at += this.levels[l].length;
            }

            this.w = width;
            this.h = height;
            this.top = this.fresh ? Math.min(this.top, top) : top;
            this.end = this.fresh ? Math.max(this.end, end) : end;
            this.fresh = true;
         } finally {
            this.lock.unlock();
         }
      }

      /** Where the changed rows end in the picture of this level. */
      private static int rows(int end, int height, int level) {
         return Math.min(height >> level, end + (1 << level) - 1 >> level);
      }

      private static void half(int[] from, int w, int h, int[] to, int top, int end) {
         int toW = w / 2;

         for (int y = top; y < Math.min(h / 2, end); y++) {
            for (int x = 0; x < toW; x++) {
               int at = (y * w + x) * 2;
               int a = from[at];
               int b = from[at + 1];
               int c = from[at + w];
               int d = from[at + w + 1];
               int one = (a & 16711935) + (b & 16711935) + (c & 16711935) + (d & 16711935);
               int two = (a >>> 8 & 16711935) + (b >>> 8 & 16711935) + (c >>> 8 & 16711935) + (d >>> 8 & 16711935);
               to[y * toW + x] = one >>> 2 & 16711935 | (two >>> 2 & 16711935) << 8;
            }
         }

      }

      TextureSetup view() {
         if (this.last == null) {
            return null;
         } else {
            if (this.fresh && this.lock.tryLock()) {
               try {
                  if (this.texture == null || this.texture.getWidth(0) != this.w || this.texture.getHeight(0) != this.h) {
                     this.close();
                     this.texture = RenderSystem.getDevice().createTexture(() -> "AkhuPhone " + this.name, 5, GpuFormat.RGBA8_UNORM, this.w, this.h, 1, 3);
                     this.view = RenderSystem.getDevice().createTextureView(this.texture);
                     this.top = 0;
                     this.end = this.h;
                  }

                  int at = 0;

                  for (int l = 0; l < 3; l++) {
                     int across = this.w >> l;
                     int start = this.top >> l;
                     int many = rows(this.end, this.h, l) - start;
                     if (many > 0) {
                        RenderSystem.getDevice()
                           .createCommandEncoder()
                           .writeToTexture(this.texture, this.data.slice(at + start * across * 4, many * across * 4), l, 0, 0, start, across, many);
                     }

                     at += across * (this.h >> l) * 4;
                  }

                  this.fresh = false;
               } finally {
                  this.lock.unlock();
               }
            }

            return this.view == null ? null : TextureSetup.singleTexture(this.view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true));
         }
      }

      void close() {
         if (this.texture != null) {
            this.view.close();
            this.texture.close();
            this.texture = null;
            this.view = null;
         }
      }
   }

   private record Mesh(RenderPipeline pipeline, TextureSetup textureSetup, float[] corners, int color, ScreenRectangle bounds) implements GuiElementRenderState {
      public void buildVertices(VertexConsumer to) {
         for (int i = 0; i < this.corners.length; i += 4) {
            to.addVertex(this.corners[i], this.corners[i + 1], 0.0F).setUv(this.corners[i + 2], this.corners[i + 3]).setColor(this.color);
         }
      }

      public ScreenRectangle scissorArea() {
         return null;
      }
   }

   private record Pose(double x, double y, double size, double turn, double lean) {
      /** The same place at the other side of the screen. */
      Glass.Pose mirror() {
         return new Glass.Pose(1.0 - this.x, this.y, this.size, -this.turn, this.lean);
      }

      Glass.Pose to(Glass.Pose other, double t) {
         return new Glass.Pose(
            this.x + (other.x - this.x) * t,
            this.y + (other.y - this.y) * t,
            this.size + (other.size - this.size) * t,
            this.turn + (other.turn - this.turn) * t,
            this.lean + (other.lean - this.lean) * t
         );
      }
   }
}
