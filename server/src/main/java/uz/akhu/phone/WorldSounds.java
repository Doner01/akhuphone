package uz.akhu.phone;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.SoundGroup;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Lets the one you are talking with hear what happens around you. */
final class WorldSounds implements Listener {
   private static final double STRIDE = 1.8;
   private static final double NEAR = 16.0;
   private final PhonePlugin plugin;
   private final Map<UUID, Double> walked = new HashMap<>();

   WorldSounds(PhonePlugin plugin) {
      this.plugin = plugin;
   }

   /** Who should hear this player from far away, or null. A muted player sends nothing. */
   private Player listener(Player from) {
      UUID to = this.plugin.calls().hearing.get(from.getUniqueId());
      if (to == null || !this.plugin.worldSounds() || this.plugin.app().carrySounds(from.getUniqueId(), to)) {
         return null;
      }

      Player other = Bukkit.getPlayer(to);
      if (other == null) {
         return null;
      }

      return near(from, other) ? null : other;
   }

   /** Whether these two hear the same things anyway. */
   static boolean near(Player one, Player two) {
      return one.getWorld().equals(two.getWorld()) && one.getLocation().distanceSquared(two.getLocation()) < NEAR * NEAR;
   }

   private static void play(Player to, Sound sound, float loud) {
      if (sound != null) {
         to.playSound(to, sound, SoundCategory.VOICE, loud, 1.0F);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onStep(PlayerMoveEvent event) {
      Player from = event.getPlayer();
      Player to = this.listener(from);
      if (to == null || from.isSneaking() || from.isInsideVehicle()) {
         return;
      }

      Location a = event.getFrom();
      Location b = event.getTo();
      if (!a.getWorld().equals(b.getWorld()) || Math.abs(b.getY() - a.getY()) > 0.6) {
         return;
      }

      double far = this.walked.getOrDefault(from.getUniqueId(), 0.0) + Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ());
      if (far >= STRIDE) {
         far = 0.0;
         org.bukkit.block.Block under = b.getBlock().getRelative(BlockFace.DOWN);
         if (!under.isEmpty()) {
            SoundGroup ground = under.getBlockData().getSoundGroup();
            play(to, ground.getStepSound(), 0.25F);
         }
      }

      this.walked.put(from.getUniqueId(), far);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onHurt(EntityDamageEvent event) {
      if (event.getEntity() instanceof Player hurt) {
         Player to = this.listener(hurt);
         if (to != null) {
            play(to, Sound.ENTITY_PLAYER_HURT, 0.7F);
            if (event instanceof EntityDamageByEntityEvent by) {
               Entity who = by.getDamager();
               if (who instanceof Projectile shot && shot.getShooter() instanceof Entity shooter) {
                  who = shooter;
               }

               // the mob's own voice, so the friend can tell what is attacking
               to.playSound(to, "minecraft:entity." + who.getType().getKey().getKey() + ".ambient", SoundCategory.VOICE, 0.6F, 1.0F);
            }
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onHit(EntityDamageByEntityEvent event) {
      if (event.getDamager() instanceof Player from && event.getEntity() instanceof LivingEntity target) {
         Player to = this.listener(from);
         if (to != null) {
            play(to, Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.5F);
            if (!to.equals(target)) {
               play(to, target.getHurtSound(), 0.6F);
            }
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBreak(BlockBreakEvent event) {
      Player to = this.listener(event.getPlayer());
      if (to != null) {
         play(to, event.getBlock().getBlockData().getSoundGroup().getBreakSound(), 0.5F);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPlace(BlockPlaceEvent event) {
      Player to = this.listener(event.getPlayer());
      if (to != null) {
         play(to, event.getBlockPlaced().getBlockData().getSoundGroup().getPlaceSound(), 0.5F);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEat(PlayerItemConsumeEvent event) {
      Player to = this.listener(event.getPlayer());
      if (to != null) {
         play(to, Sound.ENTITY_PLAYER_BURP, 0.5F);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.walked.remove(event.getPlayer().getUniqueId());
   }
}
