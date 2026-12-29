package uz.akhu.phone;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

final class Phone {
   private static final String[] APPS = new String[]{"messages", "calls", "camera", "gallery", "contacts", "settings"};
   private static final String[] LABELS = new String[]{"CHATS", "CALLS", "CAM", "PICS", "USERS", "SETUP"};
   private static final int WHITE = 16777215;
   private static final int GREY = 10132134;
   private static final int DARK = 1447452;
   private static final int LIGHT = 3026490;
   private static final int BLUE = 3438838;
   private static final int GREEN = 3192917;
   private static final int RED = 15220783;
   private static final int LINES = 6;
   private final PhonePlugin plugin;
   private final Store store;
   private final UUID me;
   private final Canvas c = new Canvas();
   private final Deque<Phone.Screen> back = new ArrayDeque<>();
   private volatile Phone.Screen screen = Phone.Screen.HOME;
   private volatile boolean active;
   private volatile boolean dirty = true;
   private volatile UUID interrupted;
   private volatile long interruptedUntil;
   private int row;
   private int button;
   private int scroll;
   private Phone.Pick pick = Phone.Pick.CHAT;
   private UUID partner = Store.ALL;
   private List<UUID> people = List.of();
   private List<String> album = List.of();
   private String sending = "";
   private boolean selfie;
   private volatile int[] live;
   private volatile boolean filming;
   private int shooting;
   private int flash;
   private Input last;
   private int held;
   private int age;
   private int clicked;
   private int calm;
   private int shot = -100;
   private String minute = "";
   private double tokens = 8.0;
   byte[] frame = new byte[16384];
   boolean greeted;

   Phone(PhonePlugin var1, UUID var2) {
      this.plugin = var1;
      this.store = var1.store();
      this.me = var2;
   }

   private Player player() {
      return Bukkit.getPlayer(this.me);
   }

   void dirty() {
      this.dirty = true;
   }

   boolean tooFast() {
      if (this.tokens < 1.0) {
         return true;
      } else {
         this.tokens--;
         return false;
      }
   }

   boolean active() {
      return this.active;
   }

   UUID writingTo() {
      return this.active && this.screen == Phone.Screen.THREAD ? this.partner : null;
   }

   UUID lineTo() {
      UUID var1 = this.writingTo();
      if (var1 == null && System.currentTimeMillis() < this.interruptedUntil) {
         var1 = this.interrupted;
      }

      this.interruptedUntil = 0L;
      return var1;
   }

   private void interrupt() {
      UUID var1 = this.writingTo();
      if (var1 != null) {
         this.interrupted = var1;
         this.interruptedUntil = System.currentTimeMillis() + 30000L;
      }
   }

   void forceClose() {
      this.interrupt();
      this.close();
   }

   private static boolean steady(Player var0) {
      return !var0.isFlying() && !var0.isGliding() && !var0.isInsideVehicle() && !var0.isInWater() && !var0.isInLava() && !var0.isClimbing();
   }

   void open() {
      Player var1 = this.player();
      if (!this.active && !var1.isDead()) {
         if (steady(var1) && var1.isOnGround()) {
            this.active = true;
            this.dirty = true;
            var1.getPersistentDataContainer().set(this.plugin.speedTag, PersistentDataType.FLOAT, var1.getWalkSpeed());
            var1.setWalkSpeed(0.0F);
            AttributeInstance var2 = var1.getAttribute(Attribute.JUMP_STRENGTH);
            var2.removeModifier(this.plugin.speedTag);
            var2.addTransientModifier(new AttributeModifier(this.plugin.speedTag, -1.0, Operation.MULTIPLY_SCALAR_1));
            this.last = var1.getCurrentInput();
            if (this.plugin.calls().of(this.me) != null) {
               this.callScreen();
               this.calm = 0;
            } else if (this.screen == Phone.Screen.THREAD) {
               this.store.seen(this.me, this.partner);
            }

            if (this.store.partners(this.me).stream().allMatch(var1x -> this.store.chat(this.me, var1x).isEmpty())) {
               var1.sendActionBar(PhonePlugin.mm("<yellow>W A S D</yellow> move   <yellow>Space</yellow> choose   <yellow>Shift</yellow> back"));
            }

            this.click(1.4F);
         } else {
            var1.sendActionBar(PhonePlugin.mm("<gray>Stand on the ground to use the phone"));
         }
      }
   }

   void close() {
      if (this.active) {
         this.active = false;
         this.live = null;
         Player var1 = this.player();
         if (var1 != null) {
            walk(this.plugin, var1);
         }

         this.dirty = true;
      }
   }

   static void walk(PhonePlugin var0, Player var1) {
      Float var2 = (Float)var1.getPersistentDataContainer().get(var0.speedTag, PersistentDataType.FLOAT);
      if (var2 != null) {
         var1.setWalkSpeed(var2);
         var1.getPersistentDataContainer().remove(var0.speedTag);
      }

      var1.getAttribute(Attribute.JUMP_STRENGTH).removeModifier(var0.speedTag);
   }

   private void click(float var1) {
      if (!this.store.person(this.me).quiet) {
         this.player().playSound(this.player().getLocation(), Sound.UI_BUTTON_CLICK, 0.25F, var1);
      }
   }

   private void go(Phone.Screen var1) {
      this.back.push(this.screen);
      this.show(var1);
   }

   private void show(Phone.Screen var1) {
      this.screen = var1;
      this.row = 0;
      this.button = 0;
      this.scroll = 0;
      this.live = null;
      this.shooting = 0;
      if (var1 == Phone.Screen.THREAD && this.active) {
         this.store.seen(this.me, this.partner);
      }

      this.dirty = true;
   }

   void callScreen() {
      if (this.screen != Phone.Screen.CALL) {
         this.interrupt();
         this.go(Phone.Screen.CALL);
      }

      this.button = 0;
      this.calm(15);
   }

   void calm(int var1) {
      this.calm = this.age + var1;
      this.dirty = true;
   }

   void answered() {
      this.button = 3;
      this.calm(8);
   }

   void callEnded() {
      this.calm(8);
      this.back.remove(Phone.Screen.CALL);
      if (this.screen == Phone.Screen.CALL) {
         this.show(this.back.isEmpty() ? Phone.Screen.HOME : this.back.pop());
      }

      this.dirty = true;
   }

   void chatWith(UUID var1) {
      this.partner = var1;
      this.go(Phone.Screen.THREAD);
   }

   boolean arrived(UUID var1) {
      this.dirty = true;
      if (var1.equals(this.writingTo()) && this.plugin.held(this.player()) != null) {
         this.scroll = 0;
         this.store.seen(this.me, var1);
         return true;
      } else {
         return false;
      }
   }

   void keys(Input var1) {
      if (this.active) {
         Input var2 = this.last;
         this.last = var1;
         this.held = 0;
         if (!var1.isJump() || var2 != null && var2.isJump()) {
            if (!var1.isSneak() || var2 != null && var2.isSneak()) {
               if (var2 == null
                  || var1.isForward() != var2.isForward()
                  || var1.isBackward() != var2.isBackward()
                  || var1.isLeft() != var2.isLeft()
                  || var1.isRight() != var2.isRight()) {
                  this.move(var1);
               }
            } else {
               this.click(0.9F);
               this.back();
            }
         } else {
            this.select();
         }
      }
   }

   private void move(Input var1) {
      int var2 = (var1.isRight() ? 1 : 0) - (var1.isLeft() ? 1 : 0);
      int var3 = (var1.isBackward() ? 1 : 0) - (var1.isForward() ? 1 : 0);
      if (var2 != 0 || var3 != 0) {
         this.click(1.8F);
         this.move(var2, var3);
         this.dirty = true;
      }
   }

   void click() {
      if (this.age - this.clicked > 5) {
         this.clicked = this.age;
         if (this.active) {
            this.select();
         } else {
            this.open();
         }
      }
   }

   private void back() {
      if (this.screen == Phone.Screen.HOME && this.back.isEmpty()) {
         this.interruptedUntil = 0L;
         this.close();
      } else {
         this.show(this.back.isEmpty() ? Phone.Screen.HOME : this.back.pop());
      }
   }

   private static int step(int var0, int var1, int var2) {
      return var2 == 0 ? 0 : Math.floorMod(var0 + var1, var2);
   }

   private void move(int var1, int var2) {
      switch (this.screen) {
         case HOME:
            this.row = step(this.row, var1 + var2 * 3, 6);
            break;
         case CHATS:
            this.row = step(this.row, var2, this.chats().size() + 1);
            break;
         case PEOPLE:
            this.row = step(this.row, var2, this.people.size());
            this.button = step(this.button, var1, 2);
            break;
         case THREAD:
            this.button = step(this.button, var1, this.threadButtons().size());
            this.scroll = Math.max(0, this.scroll - var2 * 14);
            break;
         case CALL:
            this.button = step(this.button, var1, this.callButtons().size());
            break;
         case CAMERA:
            this.button = step(this.button, var1, 3);
            break;
         case PHOTOS:
            this.row = step(this.row, var1 + var2 * 3, this.store.person(this.me).photos.size());
            break;
         case PHOTO:
            this.button = step(this.button, var1, this.photoButtons().size());
            this.row = step(this.row, var2, this.album.size());
            break;
         case SETTINGS:
            this.row = step(this.row, var2, 3);
            break;
         case WALLPAPER:
            this.row = step(this.row, var1 + var2, Art.WALLPAPERS.length);
      }
   }

   private void select() {
      if (this.age >= this.calm) {
         Player var1 = this.player();
         Store.Person var2 = this.store.person(this.me);
         this.click(1.4F);
         this.dirty = true;
         switch (this.screen) {
            case HOME:
               switch (this.row) {
                  case 0:
                     this.go(Phone.Screen.CHATS);
                     return;
                  case 1:
                     if (this.plugin.calls().of(this.me) != null) {
                        this.go(Phone.Screen.CALL);
                     } else {
                        this.people(Phone.Pick.CALL);
                     }

                     return;
                  case 2:
                     this.go(Phone.Screen.CAMERA);
                     return;
                  case 3:
                     this.go(Phone.Screen.PHOTOS);
                     return;
                  case 4:
                     this.people(Phone.Pick.CHAT);
                     return;
                  default:
                     this.go(Phone.Screen.SETTINGS);
                     return;
               }
            case CHATS:
               List var7 = this.chats();
               if (this.row >= var7.size()) {
                  this.people(Phone.Pick.CHAT);
               } else {
                  this.chatWith((UUID)var7.get(this.row));
               }
               break;
            case PEOPLE:
               if (this.row < this.people.size()) {
                  UUID var6 = this.people.get(this.row);
                  if (this.pick == Phone.Pick.CALL) {
                     this.plugin.calls().start(var1, var6, this.button == 1);
                  } else {
                     if (this.pick == Phone.Pick.SEND) {
                        this.plugin.send(var1, var6, 'p', this.sending);
                     }

                     this.show(Phone.Screen.HOME);
                     this.back.clear();
                     this.back.push(Phone.Screen.HOME);
                     this.partner = var6;
                     this.show(Phone.Screen.THREAD);
                  }
               }
               break;
            case THREAD:
               String var5 = this.threadButtons().get(this.button);
               switch (var5) {
                  case "send":
                     this.plugin.ask(var1, this.partner);
                     return;
                  case "photo":
                     this.go(Phone.Screen.PHOTOS);
                     return;
                  case "plus":
                     this.album = this.store
                        .chat(this.me, this.partner)
                        .stream()
                        .filter(var0 -> var0.kind() == 'p')
                        .map(Store.Message::text)
                        .distinct()
                        .toList();
                     if (this.album.isEmpty()) {
                        this.plugin.say(var1, "No photos in this chat.");
                     } else {
                        this.go(Phone.Screen.PHOTO);
                        this.row = this.album.size() - 1;
                     }

                     return;
                  case "call":
                     this.plugin.calls().start(var1, this.partner, false);
                     return;
                  default:
                     this.plugin.calls().start(var1, this.partner, true);
                     return;
               }
            case CALL:
               this.callButton();
               break;
            case CAMERA:
               if (this.button == 0) {
                  if (this.age - this.shot > 30) {
                     this.shot = this.age;
                     this.shooting = 1;
                  }
               } else if (this.button == 1) {
                  this.selfie = !this.selfie;
               } else {
                  this.go(Phone.Screen.PHOTOS);
               }
               break;
            case PHOTOS:
               if (this.row < var2.photos.size()) {
                  int var3 = this.row;
                  if (this.back.peek() == Phone.Screen.THREAD) {
                     this.plugin.send(var1, this.partner, 'p', var2.photos.get(var3));
                     this.back();
                  } else {
                     this.album = var2.photos;
                     this.go(Phone.Screen.PHOTO);
                     this.row = var3;
                  }
               }
               break;
            case PHOTO:
               this.photoButton(var2);
               break;
            case SETTINGS:
               if (this.row == 0) {
                  this.go(Phone.Screen.WALLPAPER);
                  this.row = Math.floorMod(var2.wallpaper, Art.WALLPAPERS.length);
               } else if (this.row == 1) {
                  var2.quiet = !var2.quiet;
                  this.store.save(this.me);
               } else {
                  this.store.partners(this.me).forEach(var1x -> this.store.seen(this.me, var1x));
               }
               break;
            case WALLPAPER:
               var2.wallpaper = this.row;
               var2.picture = "";
               this.store.save(this.me);
               this.back.clear();
               this.show(Phone.Screen.HOME);
         }
      }
   }

   private void people(Phone.Pick var1) {
      this.pick = var1;
      ArrayList var2 = new ArrayList();
      if (var1 != Phone.Pick.CALL) {
         var2.add(Store.ALL);
      }

      for (UUID var4 : this.store.everybody()) {
         Player var5 = Bukkit.getPlayer(var4);
         if (!var4.equals(this.me) && var5 != null && this.player().canSee(var5)) {
            var2.add(var4);
         }
      }

      if (var1 != Phone.Pick.CALL) {
         this.store.everybody().stream().filter(var2x -> !var2x.equals(this.me) && !var2.contains(var2x)).forEach(var2::add);
      }

      this.people = var2;
      this.go(Phone.Screen.PEOPLE);
   }

   private List<UUID> chats() {
      return this.store.partners(this.me);
   }

   private List<String> threadButtons() {
      return this.partner.equals(Store.ALL) ? List.of("send", "photo", "plus") : List.of("send", "photo", "plus", "call", "camera");
   }

   private List<String> photoButtons() {
      return this.album == this.store.person(this.me).photos ? List.of("send", "wall", "trash") : List.of("plus", "send", "wall");
   }

   private List<String> callButtons() {
      Calls.Call var1 = this.plugin.calls().of(this.me);
      if (var1 == null) {
         return List.of("hangup");
      } else if (!var1.on()) {
         return var1.called.id.equals(this.me) ? List.of("accept", "hangup") : List.of("hangup");
      } else {
         Calls.Side var2 = var1.mine(this.me);
         return List.of(var2.muted ? "micoff" : "mic", var2.camera ? "camera" : "camoff", "flip", "hangup");
      }
   }

   private void callButton() {
      Calls.Call var1 = this.plugin.calls().of(this.me);
      if (var1 == null) {
         this.back();
      } else {
         Calls.Side var2 = var1.mine(this.me);
         String var3 = this.callButtons().get(Math.min(this.button, this.callButtons().size() - 1));
         switch (var3) {
            case "accept":
               this.plugin.calls().answer(this.player());
               break;
            case "hangup":
               this.plugin.calls().end(this.me, var1.on() ? "Call ended" : (var1.called.id.equals(this.me) ? "Declined" : "Cancelled"));
               break;
            case "flip":
               var2.selfie = !var2.selfie;
               break;
            case "mic":
            case "micoff":
               this.plugin.calls().mute(var1, var2);
               break;
            default:
               var2.camera = !var2.camera;
         }
      }
   }

   private void photoButton(Store.Person var1) {
      if (this.row >= this.album.size()) {
         this.back();
      } else {
         String var2 = this.album.get(this.row);
         String var3 = this.photoButtons().get(this.button);
         switch (var3) {
            case "send":
               this.sending = var2;
               this.people(Phone.Pick.SEND);
               break;
            case "wall":
               String var5 = var1.picture;
               var1.picture = var2;
               this.store.save(this.me);
               this.store.forget(var5);
               this.plugin.say(this.player(), "New wallpaper.");
               break;
            case "plus":
               if (this.keep(var1, var2)) {
                  this.plugin.say(this.player(), "Saved in your photos.");
               }
               break;
            default:
               var1.photos.remove(this.row);
               this.store.save(this.me);
               this.store.forget(var2);
               if (var1.photos.isEmpty()) {
                  this.back();
               } else {
                  this.row = Math.min(this.row, var1.photos.size() - 1);
               }
         }
      }
   }

   private boolean keep(Store.Person var1, String var2) {
      if (var1.photos.contains(var2)) {
         return true;
      } else if (var1.photos.size() >= 24) {
         this.plugin.say(this.player(), "Your phone is full: 24 photos. Delete one first.");
         return false;
      } else {
         var1.photos.add(var2);
         this.store.save(this.me);
         return true;
      }
   }

   void tick(Player var1, boolean var2) {
      this.age++;
      this.tokens = Math.min(8.0, this.tokens + 0.025);
      if (this.active) {
         if (!var2 || !steady(var1) || var1.isDead()) {
            this.forceClose();
         } else if (this.last != null
            && ++this.held > 9
            && this.held % 3 == 0
            && (this.last.isForward() || this.last.isBackward() || this.last.isLeft() || this.last.isRight())) {
            this.move(this.last);
         }
      }

      if (var2) {
         if (this.active && this.screen == Phone.Screen.CAMERA) {
            this.film(var1);
         }

         if (this.flash > 0) {
            this.flash--;
            this.dirty = true;
         }

         if (this.age % 20 == 0 && !this.clock().equals(this.minute)) {
            this.dirty = true;
         }

         if (this.dirty) {
            this.dirty = false;
            this.draw();
            this.frame = this.c.toMap();
            var1.sendMap(this.plugin.map(this.me));
         }
      }
   }

   private void film(Player var1) {
      if (this.shooting > 0) {
         Camera.View var2 = this.plugin.camera().aim(var1, this.selfie);
         if (this.plugin.camera().ready(var2) || ++this.shooting > 40) {
            this.shooting = 0;
            this.flash = 4;
            var1.playSound(var1.getLocation(), Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8F, 1.8F);
            this.plugin.draw(() -> {
               int[] var3x = this.plugin.camera().render(var2, 72, 122, true);
               this.plugin.main(() -> {
                  Store.Person var3xx = this.store.person(this.me);
                  if (var3xx.photos.size() < 24) {
                     this.keep(var3xx, this.store.photo(var3x));
                  } else if (var1.isOnline()) {
                     this.plugin.say(var1, "Your phone is full: 24 photos. Delete one first.");
                  }
               });
            });
         }
      } else if (this.age % 2 == 0 && !this.filming) {
         this.filming = true;
         Camera.View var3 = this.plugin.camera().aim(var1, this.selfie);
         this.plugin.draw(() -> {
            try {
               int[] var2x = this.plugin.camera().render(var3, 72, 122, false);
               if (!Arrays.equals(var2x, this.live)) {
                  this.live = var2x;
                  this.dirty = true;
               }
            } finally {
               this.filming = false;
            }
         });
      }
   }

   private String clock() {
      return ZonedDateTime.now(this.plugin.zone()).format(DateTimeFormatter.ofPattern("HH:mm"));
   }

   private void draw() {
      this.minute = this.clock();
      Calls.Call var1 = this.plugin.calls().of(this.me);
      if ((this.active || var1 == null) && (this.screen != Phone.Screen.CALL || var1 == null)) {
         if (!this.active) {
            this.drawLock();
         } else {
            switch (this.screen) {
               case CHATS:
                  this.drawChats();
                  break;
               case PEOPLE:
                  this.drawPeople();
                  break;
               case THREAD:
                  this.drawThread();
                  break;
               case CALL:
               default:
                  this.drawHome();
                  break;
               case CAMERA:
                  this.drawCamera();
                  break;
               case PHOTOS:
                  this.drawPhotos();
                  break;
               case PHOTO:
                  this.drawPhoto();
                  break;
               case SETTINGS:
                  this.drawSettings();
                  break;
               case WALLPAPER:
                  this.drawWallpaper();
            }
         }
      } else {
         this.drawCall(var1);
      }

      if (var1 != null && var1.on() && this.active && this.screen != Phone.Screen.CALL) {
         this.c.rect(0, 0, 72, 8, 3192917);
         this.c.smallCentered(0, 72, 2, "CALL " + var1.time(), 16777215);
      }

      if (this.active) {
         this.c.shade(24, 119, 24, 1, 16777215, 170);
      }
   }

   private void status() {
      this.c.small(3, 2, this.minute, 16777215);
      if (this.store.person(this.me).quiet) {
         this.c.small(44, 2, "Z", 16777215);
      }

      for (int var1 = 0; var1 < 4; var1++) {
         this.c.rect(50 + var1 * 2, 6 - var1, 1, var1 + 1, 16777215);
      }

      this.c.rect(60, 2, 8, 5, 16777215);
      this.c.rect(61, 3, 6, 3, 3192917);
      this.c.rect(68, 3, 1, 3, 16777215);
   }

   private void back(int var1) {
      Store.Person var2 = this.store.person(this.me);
      int[] var3 = var2.picture.isEmpty() ? null : this.store.photo(var2.picture);
      this.c.image(var3 == null ? this.plugin.wallpaper(var2.wallpaper) : var3, 72, 122, 0, 0);
      this.c.shade(0, 0, 72, 122, 0, var1);
   }

   private void bigClock(int var1) {
      this.c.big((72 - Canvas.width(this.minute) * 2) / 2 + 1, var1 + 1, this.minute, 2105384);
      this.c.big((72 - Canvas.width(this.minute) * 2) / 2, var1, this.minute, 16777215);
      String var2 = ZonedDateTime.now(this.plugin.zone()).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH));
      this.c.smallCentered(1, 72, var1 + 20, var2, 2105384);
      this.c.smallCentered(0, 72, var1 + 19, var2, 16777215);
   }

   private void drawLock() {
      this.back(30);
      this.status();
      this.bigClock(18);
      int var1 = this.store.unread(this.me);
      if (var1 > 0) {
         this.c.shade(4, 62, 64, 20, 0, 150);
         Art.icon(this.c, "messages", 6, 64);
         this.c.small(25, 66, var1 + " NEW", 16777215);
         this.c.small(25, 74, var1 == 1 ? "MESSAGE" : "MESSAGES", 10132134);
      }

      this.c.smallCentered(1, 72, 111, "RIGHT CLICK", 2105384);
      this.c.smallCentered(0, 72, 110, "RIGHT CLICK", 16777215);
   }

   private void drawHome() {
      this.back(30);
      this.status();
      this.bigClock(14);
      int var1 = this.store.unread(this.me);

      for (int var2 = 0; var2 < 6; var2++) {
         int var3 = 4 + var2 % 3 * 24;
         int var4 = 52 + var2 / 3 * 29;
         if (var2 == this.row) {
            this.c.round(var3 - 2, var4 - 2, 20, 20, 16777215);
         }

         Art.icon(this.c, APPS[var2], var3, var4);
         this.c.smallCentered(var3 - 3, 24, var4 + 20, LABELS[var2], 1052692);
         this.c.smallCentered(var3 - 4, 24, var4 + 19, LABELS[var2], var2 == this.row ? 16769658 : 16777215);
         if (var2 == 0 && var1 > 0) {
            String var5 = var1 > 9 ? "9+" : var1 + "";
            this.c.round(var3 + 10, var4 - 3, Canvas.smallWidth(var5) + 4, 9, 15220783);
            this.c.small(var3 + 12, var4 - 1, var5, 16777215);
         }
      }
   }

   private void title(String var1) {
      this.c.clear(1447452);
      this.status();
      this.c.rect(0, 9, 72, 9, 3026490);
      this.c.smallCentered(0, 72, 11, var1, 16777215);
   }

   private void face(UUID var1, int var2, int var3, int var4) {
      if (var1.equals(Store.ALL)) {
         this.c.round(var2, var3, 8 * var4, 8 * var4, 8010976);
         this.c.small(var2 + 4 * var4 - 1, var3 + 4 * var4 - 2, "A", 16777215);
      } else {
         Player var5 = Bukkit.getPlayer(var1);
         Skins.face(this.c, var5 == null ? this.plugin.skins().of(var1) : this.plugin.skins().of(var5), var2, var3, var4);
      }
   }

   private static String cut(String var0, int var1) {
      String var2 = Canvas.plain(var0);
      return var2.length() <= var1 ? var2 : var2.substring(0, var1 - 1) + ".";
   }

   private int top(int var1) {
      return Math.clamp((long)(this.row - 3), 0, Math.max(0, var1 - 6));
   }

   private void line(int var1, int var2, UUID var3, String var4, String var5, int var6) {
      int var7 = 20 + (var1 - var2) * 16;
      if (var7 >= 20 && var1 - var2 < 6) {
         if (var1 == this.row) {
            this.c.round(1, var7, 70, 15, 3816012);
         }

         if (var3 != null) {
            this.face(var3, 4, var7 + 3, 1);
            if (!var3.equals(Store.ALL)) {
               Player var8 = Bukkit.getPlayer(var3);
               this.c.rect(10, var7 + 9, 3, 3, var8 != null && this.player().canSee(var8) ? 3924080 : 6316144);
            }
         } else {
            Art.glyph(this.c, "plus", 4, var7 + 3, 3192917);
         }

         this.c.small(16, var5.isEmpty() ? var7 + 5 : var7 + 2, cut(var4, 12), 16777215);
         this.c.small(16, var7 + 9, cut(var5, 13), 10132134);
         if (var6 > 0) {
            this.c.round(62, var7 + 2, 7, 7, 15220783);
            this.c.small(64, var7 + 3, var6 > 9 ? "+" : var6 + "", 16777215);
         }
      }
   }

   private void drawChats() {
      this.title("CHATS");
      List var1 = this.chats();
      int var2 = this.top(var1.size() + 1);

      for (int var3 = 0; var3 < var1.size(); var3++) {
         List var4 = this.store.chat(this.me, (UUID)var1.get(var3));
         Store.Message var5 = var4.isEmpty() ? null : (Store.Message)var4.getLast();
         String var6 = var5 == null ? "GROUP CHAT" : (var5.from().equals(this.me) ? "ME:" : "") + (var5.kind() == 'p' ? "PHOTO" : var5.text());
         this.line(var3, var2, (UUID)var1.get(var3), this.store.name((UUID)var1.get(var3)), var6, this.store.unread(this.me, (UUID)var1.get(var3)));
      }

      this.line(var1.size(), var2, null, "NEW CHAT", "", 0);
   }

   private void drawPeople() {
      this.title(this.pick == Phone.Pick.CALL ? "CALL" : (this.pick == Phone.Pick.SEND ? "SEND TO" : "PEOPLE"));
      if (this.people.isEmpty()) {
         this.c.smallCentered(0, 72, 50, "NOBODY ELSE", 10132134);
         this.c.smallCentered(0, 72, 58, "IS ONLINE", 10132134);
      }

      int var1 = this.top(this.people.size() + (this.pick == Phone.Pick.CALL ? 1 : 0));

      for (int var2 = 0; var2 < this.people.size(); var2++) {
         this.line(var2, var1, this.people.get(var2), this.store.name(this.people.get(var2)), "", 0);
      }

      if (this.pick == Phone.Pick.CALL) {
         this.c.rect(0, 102, 72, 20, 3026490);

         for (int var3 = 0; var3 < 2; var3++) {
            this.c.round(3 + var3 * 34, 104, 32, 13, var3 == this.button ? 3192917 : 4868696);
            Art.glyph(this.c, var3 == 0 ? "call" : "camera", 4 + var3 * 34, 106, 16777215);
            this.c.small(14 + var3 * 34, 108, var3 == 0 ? "VOICE" : "VIDEO", 16777215);
         }
      }
   }

   private static List<String> wrap(String var0, int var1) {
      ArrayList var2 = new ArrayList();
      String var3 = "";
      String[] var4 = Canvas.plain(var0).split(" ");
      int var5 = var4.length;

      for (int var6 = 0; var6 < var5; var6++) {
         String var7;
         for (var7 = var4[var6]; var7.length() > var1; var7 = var7.substring(var1)) {
            if (!var3.isEmpty()) {
               var2.add(var3);
               var3 = "";
            }

            var2.add(var7.substring(0, var1));
         }

         if (var3.isEmpty()) {
            var3 = var7;
         } else if (var3.length() + 1 + var7.length() <= var1) {
            var3 = var3 + " " + var7;
         } else {
            var2.add(var3);
            var3 = var7;
         }
      }

      if (!var3.isEmpty() || var2.isEmpty()) {
         var2.add(var3);
      }

      return var2;
   }

   private void drawThread() {
      this.c.clear(1447452);
      List<Store.Message> var1 = this.store.chat(this.me, this.partner);
      int var2 = 0;

      for (Store.Message var4 : var1) {
         var2 += this.height(var4);
      }

      this.scroll = Math.clamp((long)this.scroll, 0, Math.max(0, var2 - 74));
      int var7 = 98 + this.scroll;

      for (int var8 = var1.size() - 1; var8 >= 0 && var7 > 20; var8--) {
         Store.Message var5 = (Store.Message)var1.get(var8);
         var7 -= this.height(var5);
         if (var7 < 100) {
            this.bubble(var5, var7);
         }
      }

      if (var1.isEmpty()) {
         this.c.smallCentered(0, 72, 50, "SAY HELLO", 10132134);
      }

      this.c.rect(0, 0, 72, 20, 3026490);
      this.status();
      this.face(this.partner, 3, 10, 1);
      this.c.small(14, 11, cut(this.store.name(this.partner), 13), 16777215);
      this.c.rect(0, 98, 72, 24, 3026490);
      String var10 = this.threadButtons().get(this.button);

      String var9 = switch (var10) {
         case "send" -> "WRITE (OR T)";
         case "photo" -> "SEND PHOTO";
         case "plus" -> "SEE PHOTOS";
         case "call" -> "CALL";
         default -> "VIDEO CALL";
      };
      this.c.smallCentered(0, 72, 99, var9, 16769658);
      this.buttons(this.threadButtons(), 106);
   }

   private int height(Store.Message var1) {
      int var2 = this.partner.equals(Store.ALL) && !var1.from().equals(this.me) ? 7 : 0;

      return var2 + switch (var1.kind()) {
         case 'c' -> 9;
         case 'p' -> 67;
         default -> wrap(var1.text(), 13).size() * 7 + 5;
      };
   }

   private void bubble(Store.Message var1, int var2) {
      boolean var3 = var1.from().equals(this.me);
      if (var1.kind() == 'c') {
         this.c.smallCentered(0, 72, var2 + 1, cut(var1.text(), 17), var1.text().startsWith("Missed") ? 16743018 : 10132134);
      } else {
         if (this.partner.equals(Store.ALL) && !var3) {
            this.c.small(4, var2 + 1, cut(this.store.name(var1.from()), 16), 13081599);
            var2 += 7;
         }

         if (var1.kind() == 'p') {
            int var8 = var3 ? 31 : 3;
            this.c.round(var8, var2, 38, 65, var3 ? 3438838 : 3026490);
            int[] var9 = this.store.photo(var1.text());
            if (var9 == null) {
               this.c.small(var8 + 4, var2 + 30, "NO PHOTO", 10132134);
            } else {
               this.small(var9, var8 + 1, var2 + 1, 36, 61);
            }
         } else {
            List<String> var4 = wrap(var1.text(), 13);
            int var5 = var4.stream().mapToInt(Canvas::smallWidth).max().orElse(0) + 6;
            int var6 = var3 ? 70 - var5 : 2;
            this.c.round(var6, var2, var5, var4.size() * 7 + 3, var3 ? 3438838 : 4210766);

            for (int var7 = 0; var7 < var4.size(); var7++) {
               this.c.small(var6 + 3, var2 + 2 + var7 * 7, (String)var4.get(var7), 16777215);
            }
         }
      }
   }

   private void small(int[] var1, int var2, int var3, int var4, int var5) {
      for (int var6 = 0; var6 < var5; var6++) {
         for (int var7 = 0; var7 < var4; var7++) {
            this.c.set(var2 + var7, var3 + var6, var1[var6 * 122 / var5 * 72 + var7 * 72 / var4]);
         }
      }
   }

   private void buttons(List<String> var1, int var2) {
      int var3 = 72 / var1.size();

      for (int var4 = 0; var4 < var1.size(); var4++) {
         int var5 = var3 * var4 + (var3 - 13) / 2;
         String var6 = (String)var1.get(var4);
         int var7 = !var6.equals("hangup") && !var6.equals("trash")
            ? (var6.equals("accept") ? 3192917 : (var6.endsWith("off") ? 9079444 : (var4 == this.button ? 3438838 : 5263454)))
            : 15220783;
         if (var4 == this.button) {
            this.c.round(var5 - 1, var2 - 1, 15, 15, 16777215);
         }

         this.c.round(var5, var2, 13, 13, var7);
         Art.glyph(this.c, var6, var5 + 2, var2 + 2, 16777215);
      }
   }

   private void drawCall(Calls.Call var1) {
      Calls.Side var2 = var1.mine(this.me);
      Calls.Side var3 = var1.other(this.me);
      String var4 = cut(this.store.name(var3.id), 16);
      int[] var5 = var1.on() ? var3.picture : null;
      if (var5 != null) {
         this.c.image(var5, 72, 122, 0, 0);
         this.c.shade(0, 0, 72, 24, 0, 90);
      } else {
         for (int var6 = 0; var6 < 122; var6++) {
            this.c.rect(0, var6, 72, 1, Canvas.mix(3811946, 789528, var6 * 255 / 122));
         }

         this.c.round(18, 34, 36, 36, 16777215);
         this.face(var3.id, 20, 36, 4);
      }

      this.status();
      this.c.smallCentered(0, var5 != null && var2.picture != null ? 50 : 72, 10, var4, 16777215);
      String var8 = var1.on() ? var1.time() : (var1.caller.id.equals(this.me) ? "CALLING..." : (var1.caller.camera ? "VIDEO CALL" : "CALLS YOU"));
      this.c.smallCentered(0, var5 != null && var2.picture != null ? 50 : 72, 17, var8, var1.on() ? 13684952 : 8188064);
      int[] var7 = var2.picture;
      if (var1.on() && var7 != null) {
         this.c.rect(51, 9, 20, 34, 16777215);
         this.small(var7, 52, 10, 18, 32);
      }

      if (var1.on() && (!this.plugin.voice(this.me) || !this.plugin.voice(var3.id))) {
         this.c.smallCentered(0, 72, 84, this.plugin.voice(this.me) ? "HE HAS NO" : "YOU HAVE NO", 16756800);
         this.c.smallCentered(0, 72, 91, "PHONE MOD", 16756800);
      }

      if (this.active) {
         this.button = Math.min(this.button, this.callButtons().size() - 1);
         this.buttons(this.callButtons(), 103);
      } else {
         this.c.shade(0, 108, 72, 9, 0, 120);
         this.c.smallCentered(0, 72, 110, "RIGHT CLICK", 16777215);
      }
   }

   private void drawCamera() {
      int[] var1 = this.live;
      if (var1 == null) {
         this.c.clear(0);
         this.c.smallCentered(0, 72, 55, "CAMERA...", 10132134);
      } else {
         this.c.image(var1, 72, 122, 0, 0);
      }

      this.c.shade(0, 100, 72, 22, 0, 130);
      this.c.shade(0, 0, 72, 9, 0, 110);
      this.status();
      this.c.round(29, 102, 14, 14, this.button == 0 ? 16769658 : 10132134);
      this.c.round(31, 104, 10, 10, 16777215);

      for (int var2 = 1; var2 < 3; var2++) {
         int var3 = var2 == 1 ? 7 : 52;
         if (var2 == this.button) {
            this.c.round(var3 - 1, 102, 15, 15, 16777215);
         }

         this.c.round(var3, 103, 13, 13, var2 == this.button ? 3438838 : 5263454);
         Art.glyph(this.c, var2 == 1 ? "flip" : "photo", var3 + 2, 105, 16777215);
      }

      if (this.flash > 0) {
         this.c.shade(0, 0, 72, 122, 16777215, this.flash * 60);
      }
   }

   private void drawPhotos() {
      List var1 = this.store.person(this.me).photos;
      this.title(this.back.peek() == Phone.Screen.THREAD ? "SEND WHICH?" : "PHOTOS " + var1.size() + "/24");
      if (var1.isEmpty()) {
         this.c.smallCentered(0, 72, 50, "NO PHOTOS YET", 10132134);
         this.c.smallCentered(0, 72, 58, "USE THE CAMERA", 10132134);
      }

      int var2 = Math.max(0, this.row / 3 - 1) * 3;

      for (int var3 = var2; var3 < Math.min(var1.size(), var2 + 9); var3++) {
         int var4 = 2 + (var3 - var2) % 3 * 23;
         int var5 = 21 + (var3 - var2) / 3 * 40;
         if (var3 == this.row) {
            this.c.rect(var4 - 1, var5 - 1, 23, 39, 16769658);
         }

         int[] var6 = this.store.photo((String)var1.get(var3));
         if (var6 == null) {
            this.c.rect(var4, var5, 21, 37, 4210760);
         } else {
            this.small(var6, var4, var5, 21, 37);
         }
      }
   }

   private void drawPhoto() {
      this.row = Math.clamp((long)this.row, 0, Math.max(0, this.album.size() - 1));
      int[] var1 = this.album.isEmpty() ? null : this.store.photo(this.album.get(this.row));
      if (var1 == null) {
         this.c.clear(0);
         this.c.smallCentered(0, 72, 55, "NO PHOTO", 10132134);
      } else {
         this.c.image(var1, 72, 122, 0, 0);
      }

      this.c.shade(0, 97, 72, 25, 0, 140);
      String var3 = this.photoButtons().get(this.button);

      String var2 = switch (var3) {
         case "send" -> "SEND";
         case "wall" -> "AS WALLPAPER";
         case "plus" -> "SAVE";
         default -> "DELETE";
      };
      this.c.smallCentered(0, 72, 98, var2, 16769658);
      this.buttons(this.photoButtons(), 105);
      var3 = this.row + 1 + "/" + this.album.size();
      this.c.shade(0, 0, Canvas.smallWidth(var3) + 5, 9, 0, 130);
      this.c.small(3, 2, var3, 16777215);
   }

   private void drawSettings() {
      this.title("SETUP");
      Store.Person var1 = this.store.person(this.me);
      String[] var2 = new String[]{"WALLPAPER", "SOUND", "READ ALL"};
      String[] var3 = new String[]{
         var1.picture.isEmpty() ? Art.WALLPAPERS[Math.floorMod(var1.wallpaper, Art.WALLPAPERS.length)] : "MY PHOTO",
         var1.quiet ? "OFF" : "ON",
         this.store.unread(this.me) + " NEW"
      };
      String[] var4 = new String[]{"wall", var1.quiet ? "belloff" : "bell", "accept"};

      for (int var5 = 0; var5 < 3; var5++) {
         int var6 = 21 + var5 * 18;
         if (var5 == this.row) {
            this.c.round(1, var6, 70, 17, 3816012);
         }

         this.c.round(3, var6 + 2, 13, 13, var5 == 0 ? 10112240 : (var5 == 1 ? 15220783 : 3192917));
         Art.glyph(this.c, var4[var5], 5, var6 + 4, 16777215);
         this.c.small(19, var6 + 3, var2[var5], 16777215);
         this.c.small(19, var6 + 10, var3[var5], 10132134);
      }

      this.c.smallCentered(0, 72, 100, "AKHU PHONE 1.0", 6316142);
   }

   private void drawWallpaper() {
      this.c.image(this.plugin.wallpaper(this.row), 72, 122, 0, 0);
      this.status();
      this.bigClock(18);
      this.c.shade(0, 98, 72, 24, 0, 140);
      this.c.smallCentered(0, 72, 101, "< " + Art.WALLPAPERS[this.row] + " >", 16777215);
      this.c.smallCentered(0, 72, 110, "SPACE: SET", 16769658);
   }

   static enum Pick {
      CHAT,
      CALL,
      SEND;
   }

   static enum Screen {
      HOME,
      CHATS,
      PEOPLE,
      THREAD,
      CALL,
      CAMERA,
      PHOTOS,
      PHOTO,
      SETTINGS,
      WALLPAPER;
   }
}
