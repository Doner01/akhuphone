package uz.akhu.phone;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

final class Calls {
   private static final int RING = 600;
   private final PhonePlugin plugin;
   private final Map<UUID, Calls.Call> calls = new HashMap<>();
   private final Map<UUID, Limit> rings = new HashMap<>();
   final Map<UUID, UUID> hearing = new ConcurrentHashMap<>();

   Calls(PhonePlugin var1) {
      this.plugin = var1;
   }

   Calls.Call of(UUID var1) {
      return this.calls.get(var1);
   }

   void start(Player var1, UUID var2, boolean var3) {
      Player var4 = Bukkit.getPlayer(var2);
      String var5 = this.plugin.store().name(var2);
      if (!var1.getUniqueId().equals(var2) && !this.calls.containsKey(var1.getUniqueId())) {
         if (var4 == null || !this.plugin.ready(var4) || !var1.canSee(var4)) {
            this.plugin.note(var1, var5 + " is not online.");
         } else if (this.plugin.refusal(var1.getUniqueId(), var2) != null) {
            this.plugin.note(var1, this.plugin.refusal(var1.getUniqueId(), var2));
         } else if (this.calls.containsKey(var2)) {
            this.plugin.note(var1, var5 + " is in another call.");
         } else if (this.plugin.has(var4) == null && !this.plugin.app().has(var2)) {
            this.plugin.note(var1, var5 + " has no phone with them.");
         } else if (!this.plugin.phone(var1).tooFast() && this.rings.computeIfAbsent(var1.getUniqueId(), var0 -> new Limit(3.0, 0.1)).take()) {
            Calls.Call var6 = new Calls.Call(new Calls.Side(var1.getUniqueId(), var3), new Calls.Side(var2, var3), var3);
            this.calls.put(var1.getUniqueId(), var6);
            this.calls.put(var2, var6);
            this.plugin.phone(var1).callScreen();
            this.plugin.phone(var4).callScreen();
            if (!this.plugin.app().has(var2)) {
               this.plugin.say(var4, "<green>" + var1.getName() + "</green> is calling. Hold your phone and right click, or <yellow>/phone answer");
            }
         } else {
            this.plugin.note(var1, "Slow down a little.");
         }
      }
   }

   void answer(Player var1) {
      Calls.Call var2 = this.of(var1.getUniqueId());
      if (var2 != null && !var2.on() && var2.called.id.equals(var1.getUniqueId())) {
         var2.talked = 0;

         for (Calls.Side var6 : new Calls.Side[]{var2.caller, var2.called}) {
            Player var7 = Bukkit.getPlayer(var6.id);
            this.plugin.phone(var7).answered();
            var7.playSound(var7.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.6F, 1.6F);
            if (!this.plugin.voice(var6.id)) {
               this.plugin.say(var7, "You need the <yellow>AKHU Phone</yellow> mod to talk and hear.");
            }
         }

         this.hear(var2);
      }
   }

   void end(UUID var1, String var2) {
      Calls.Call var3 = this.of(var1);
      if (var3 != null) {
         for (Calls.Side var7 : new Calls.Side[]{var3.caller, var3.called}) {
            this.calls.remove(var7.id);
            this.hearing.remove(var7.id);
            this.plugin.app().why(var7.id, var2, Math.max(0, var3.talked) / 20);
            Player var8 = Bukkit.getPlayer(var7.id);
            if (var8 != null && this.plugin.app().has(var7.id)) {
               this.plugin.phone(var8).callEnded();
            } else if (var8 != null) {
               var8.playSound(var8.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.6F, 0.7F);
               var8.sendActionBar(PhonePlugin.mm("<gray>" + var2));
               this.plugin.phone(var8).callEnded();
            }
         }

         boolean var9 = this.plugin.store().unread(var3.called.id, var3.caller.id) > 0;
         boolean declined = !var3.on() && var2.equals("Declined");
         Store.Message line = this.plugin.store().add(var3.called.id, var3.caller.id, 'c', var3.on() ? "Call " + var3.time() : (declined ? "Declined call" : "Missed call"));
         if ((var3.on() || declined) && !var9) {
            this.plugin.store().seen(var3.called.id, var3.caller.id);
         }

         Player called = Bukkit.getPlayer(var3.called.id);
         if (!var3.on() && !declined && called != null && this.plugin.isEnabled()) {
            this.plugin.app().message(called, var3.caller.id, line);
         }
      }
   }

   void endAll() {
      List.copyOf(this.calls.keySet()).forEach(var1 -> this.end(var1, "Call ended"));
      this.hearing.clear();
   }

   void mute(Calls.Call var1, Calls.Side var2) {
      var2.muted = !var2.muted;
      this.hear(var1);
   }

   private void hear(Calls.Call var1) {
      // Until the call is answered nobody's microphone may open, even when somebody presses mute.
      if (!var1.on()) {
         return;
      }

      for (Calls.Side var5 : new Calls.Side[]{var1.caller, var1.called}) {
         if (var5.muted) {
            this.hearing.remove(var5.id);
         } else {
            this.hearing.put(var5.id, var1.other(var5.id).id);
         }
      }
   }

   void tick() {
      for (Calls.Call var2 : this.calls.values().stream().distinct().toList()) {
         var2.age++;
         Player var3 = Bukkit.getPlayer(var2.caller.id);
         Player var4 = Bukkit.getPlayer(var2.called.id);
         if (!this.plugin.ready(var3) || !this.plugin.ready(var4)) {
            this.end(var2.caller.id, "Call ended");
         } else if (!var2.on()) {
            if (var2.age > 600) {
               this.end(var2.caller.id, "No answer");
            } else if (var2.age % 40 < 12 && var2.age % 4 == 1) {
               boolean var5 = this.plugin.app().has(var4.getUniqueId());
               if (!var5 && !this.plugin.store().person(var4.getUniqueId()).quiet) {
                  var4.playSound(var4.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.9F, var2.age % 8 == 1 ? 1.5F : 1.9F);
               }

               if (!var5) {
                  var4.sendActionBar(PhonePlugin.mm("<green>" + var3.getName() + " is calling..."));
               }

               if (var2.age % 40 == 1 && !this.plugin.app().has(var3.getUniqueId())) {
                  var3.playSound(var3.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 0.35F, 1.0F);
               }
            }
         } else {
            var2.talked++;
            if (var2.talked % 20 == 0) {
               this.hear(var2);
               this.plugin.phone(var3).dirty();
               this.plugin.phone(var4).dirty();
            }

            this.film(var2, var2.caller, var3, var2.talked % 2 == 0);
            this.film(var2, var2.called, var4, var2.talked % 2 == 1);
         }
      }
   }

   private void film(Calls.Call var1, Calls.Side var2, Player var3, boolean var4) {
      if (var2.camera && !this.plugin.app().has(var2.id)) {
         if (var4 && !var2.live() && !var2.busy && (this.plugin.held(var3) != null || this.plugin.held(Bukkit.getPlayer(var1.other(var2.id).id)) != null)) {
            var2.busy = true;
            Camera.View var5 = this.plugin.camera().aim(var3, var2.selfie);
            this.plugin.draw(() -> {
               label40: {
                  try {
                     int[] var4x = this.plugin.camera().render(var5, 72, 122, false);
                     if (!var2.live() && !Arrays.equals(var4x, var2.picture)) {
                        var2.picture = var2.camera ? var4x : null;
                        break label40;
                     }
                  } finally {
                     var2.busy = false;
                  }

                  return;
               }

               this.plugin.refresh(var1.caller.id);
               this.plugin.refresh(var1.called.id);
            });
         }
      } else if (var2.picture != null) {
         var2.picture = null;
         this.plugin.refresh(var1.caller.id);
         this.plugin.refresh(var1.called.id);
      }
   }

   static final class Call {
      final Calls.Side caller;
      final Calls.Side called;
      final boolean video;
      int age;
      int talked = -1;

      Call(Calls.Side var1, Calls.Side var2, boolean var3) {
         this.video = var3;
         this.caller = var1;
         this.called = var2;
      }

      Calls.Side mine(UUID var1) {
         return this.caller.id.equals(var1) ? this.caller : this.called;
      }

      Calls.Side other(UUID var1) {
         return this.caller.id.equals(var1) ? this.called : this.caller;
      }

      boolean on() {
         return this.talked >= 0;
      }

      String time() {
         return String.format(Locale.ROOT, "%02d:%02d", this.talked / 1200, this.talked / 20 % 60);
      }
   }

   static final class Side {
      final UUID id;
      boolean camera;
      boolean selfie;
      boolean muted;
      volatile int[] picture;
      volatile boolean busy;
      volatile long webcam;
      volatile boolean decoding;
      final Limit pictures = new Limit(3.0, 10.5);

      boolean live() {
         return System.currentTimeMillis() - this.webcam < 2000L;
      }

      Side(UUID var1, boolean var2) {
         this.id = var1;
         this.camera = var2;
      }
   }
}
