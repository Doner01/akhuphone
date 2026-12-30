package uz.akhu.phone;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogRegistryEntry.Builder;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.io.IOException;
import java.lang.reflect.Method;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback.Options;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class PhonePlugin extends JavaPlugin implements Listener {
   private static final String TITLE = "<gradient:#4a9bff:#b06bff><bold>AKHU PHONE</bold></gradient>";
   private static final int LONGEST = 200;
   NamespacedKey speedTag;
   private NamespacedKey phoneTag;
   private final Map<UUID, Phone> phones = new ConcurrentHashMap<>();
   private final Map<Integer, int[]> wallpapers = new ConcurrentHashMap<>();
   private ExecutorService threads;
   private Store store;
   private Skins skins;
   private Camera camera;
   private Calls calls;
   private WebcamChannel webcam;
   private Relay relay;
   private final Map<UUID, MapView> maps = new HashMap<>();
   private final Map<UUID, Long> given = new HashMap<>();
   private ZoneId zone;
   private VoiceChannel voice;
   private AppChannel app;
   private Groups groups;
   private Friends friends;
   private MapLocations locations;
   private Features features;
   private Predicate<Player> loggedIn = var0 -> true;

   public void onEnable() {
      this.saveDefaultConfig();
      this.speedTag = new NamespacedKey(this, "speed");
      this.phoneTag = new NamespacedKey(this, "phone");

      try {
         this.zone = ZoneId.of(this.getConfig().getString("timezone", "Asia/Tashkent"));
      } catch (DateTimeException var3) {
         this.zone = ZoneId.of("Asia/Tashkent");
      }

      this.threads = Executors.newFixedThreadPool(2, var0 -> {
         Thread var1x = new Thread(var0, "AkhuPhone pictures");
         var1x.setDaemon(true);
         var1x.setPriority(1);
         return var1x;
      });

      try {
         this.store = new Store(this.getDataFolder().toPath(), this.getLogger());
      } catch (IOException var2) {
         throw new IllegalStateException("Chats cannot be read, so the phone stays off", var2);
      }

      this.skins = new Skins();
      this.camera = new Camera(this.skins);
      this.calls = new Calls(this);
      this.webcam = new WebcamChannel(this);
      this.relay = new Relay(this);
      this.voice = new VoiceChannel(this);
      this.app = new AppChannel(this);
      this.groups = new Groups(this);
      this.friends = new Friends(this);
      this.locations = new MapLocations(this, this.getDataFolder().toPath());
      this.features = new Features(this, this.getDataFolder().toPath());
      this.findAuthMe();
      NamespacedKey var1 = new NamespacedKey(this, "phone");
      Bukkit.removeRecipe(var1);
      this.getServer().getPluginManager().registerEvents(this, this);
      this.getServer().getPluginManager().registerEvents(new WorldSounds(this), this);
      Bukkit.getOnlinePlayers().forEach(this::arrive);
      this.getServer().getScheduler().runTaskTimer(this, this::tick, 1L, 1L);
   }

   public void onDisable() {
      if (this.relay != null) {
         this.relay.stop();
      }

      if (this.calls != null) {
         this.calls.endAll();
      }

      this.phones.values().forEach(Phone::close);
      if (this.skins != null) {
         this.skins.stop();
      }

      if (this.threads != null) {
         this.threads.shutdownNow();
      }

      if (this.store != null) {
         this.store.close();
      }
   }

   MapView map(UUID var1) {
      return this.maps.computeIfAbsent(var1, var1x -> {
         Store.Person var2 = this.store.person(var1x);
         MapView var3 = var2.map < 0 ? null : Bukkit.getMap(var2.map);
         if (var3 == null) {
            var3 = Bukkit.createMap((World)Bukkit.getWorlds().getFirst());
            var2.map = var3.getId();
            this.store.save(var1x);
         }

         List.copyOf(var3.getRenderers()).forEach(var3::removeRenderer);
         var3.setTrackingPosition(false);
         var3.setLocked(true);
         var3.addRenderer(new MapRenderer(false) {
            private byte[] shown;

            {
               Objects.requireNonNull(PhonePlugin.this);
            }

            public void render(MapView var1, MapCanvas var2x, Player var3x) {
               Phone var4 = PhonePlugin.this.phones.get(var1x);
               if (var4 != null && var4.frame != this.shown) {
                  this.shown = var4.frame;

                  for (int var5 = 0; var5 < this.shown.length; var5++) {
                     var2x.setPixel(var5 & 127, var5 >> 7, this.shown[var5]);
                  }
               }
            }
         });
         return var3;
      });
   }

   private void own(Player var1, EquipmentSlot var2) {
      ItemStack var3 = var1.getInventory().getItem(var2);
      MapView var4 = this.map(var1.getUniqueId());
      if (var3.getItemMeta() instanceof MapMeta var5 && (!var5.hasMapView() || var5.getMapView() == null || var5.getMapView().getId() != var4.getId())) {
         var5.setMapView(var4);
         var3.setItemMeta(var5);
         var1.getInventory().setItem(var2, var3);
         this.phone(var1).dirty();
      }
   }

   private void findAuthMe() {
      Plugin var1 = this.getServer().getPluginManager().getPlugin("AuthMe");
      if (var1 != null && var1.isEnabled()) {
         try {
            Class var2 = Class.forName("fr.xephi.authme.api.v3.AuthMeApi", true, var1.getClass().getClassLoader());
            Object var3 = var2.getMethod("getInstance").invoke(null);
            Method var4 = var2.getMethod("isAuthenticated", Player.class);
            this.loggedIn = var2x -> {
               try {
                  return (Boolean)var4.invoke(var3, var2x);
               } catch (ReflectiveOperationException var4x) {
                  return false;
               }
            };
            this.getLogger().info("The phone waits for the AuthMe login");
         } catch (ReflectiveOperationException var5) {
            // Without an answer from AuthMe nobody may read chats: the name alone does not prove who it is.
            this.loggedIn = player -> false;
            this.getLogger().severe("AuthMe cannot be asked who is logged in, so the phone stays locked for everybody: " + var5);
         }
      }
   }

   static Component mm(String var0) {
      return MiniMessage.miniMessage().deserialize(var0);
   }

   void say(CommandSender var1, String var2) {
      var1.sendMessage(mm("<gradient:#4a9bff:#b06bff><bold>AKHU PHONE</bold></gradient> <dark_gray>»</dark_gray> <white>" + var2));
   }

   Store store() {
      return this.store;
   }

   Skins skins() {
      return this.skins;
   }

   Camera camera() {
      return this.camera;
   }

   Calls calls() {
      return this.calls;
   }

   ZoneId zone() {
      return this.zone;
   }

   AppChannel app() {
      return this.app;
   }

   boolean worldSounds() {
      return this.getConfig().getBoolean("world-sounds", true);
   }

   Friends friends() {
      return this.friends;
   }

   MapLocations locations() {
      return this.locations;
   }

   Features features() {
      return this.features;
   }

   Groups groups() {
      return this.groups;
   }

   /** Somebody looked at a chat. In a private chat the other one gets to know. */
   void read(UUID me, UUID chat) {
      if (this.store.seen(me, chat) && !chat.equals(Store.ALL) && this.store.group(chat) == null && !this.store.person(me).hideSeen && this.blockade(me, chat) == null) {
         this.app.read(chat, me, this.store.readBy(me, chat));
      }
   }

   Relay relay() {
      return this.relay;
   }

   void note(Player var1, String var2) {
      if (!this.app.note(var1, var2)) {
         this.say(var1, var2);
      }
   }

   boolean visible(UUID var1) {
      Player var2 = Bukkit.getPlayer(var1);
      return var2 != null && this.ready(var2) && var2.getMetadata("vanished").stream().noneMatch(MetadataValue::asBoolean);
   }

   boolean voice(UUID var1) {
      return this.voice.has(var1);
   }

   boolean ready(Player var1) {
      return this.loggedIn.test(var1);
   }

   Phone phone(Player var1) {
      return this.phone(var1.getUniqueId());
   }

   void refresh(UUID var1) {
      Phone var2 = this.phones.get(var1);
      if (var2 != null) {
         var2.dirty();
      }
   }

   Phone phone(UUID var1) {
      return this.phones.computeIfAbsent(var1, var1x -> new Phone(this, var1x));
   }

   int[] wallpaper(int var1) {
      return this.wallpapers.computeIfAbsent(var1, Art::wallpaper);
   }

   void draw(Runnable var1) {
      try {
         this.threads.execute(var1);
      } catch (RejectedExecutionException var3) {
      }
   }

   void main(Runnable var1) {
      if (this.isEnabled()) {
         Bukkit.getScheduler().runTask(this, var1);
      }
   }

   ItemStack item() {
      ItemStack var1 = new ItemStack(Material.FILLED_MAP);
      var1.editMeta(MapMeta.class, var1x -> {
         var1x.itemName(mm("<gradient:#4a9bff:#b06bff><bold>AKHU PHONE</bold></gradient>"));
         var1x.lore(List.of(mm("<!i><gray>Right click: use it"), mm("<!i><gray>W A S D: move, Space: choose, Shift: back")));
         var1x.setItemModel(new NamespacedKey("megaarena", "akhu_phone"));
         var1x.setMaxStackSize(1);
         var1x.addItemFlags(new ItemFlag[]{ItemFlag.HIDE_ADDITIONAL_TOOLTIP});
         var1x.getPersistentDataContainer().set(this.phoneTag, PersistentDataType.BYTE, (byte)1);
      });
      return var1;
   }

   private boolean is(ItemStack var1) {
      return var1 != null && var1.getType() == Material.FILLED_MAP && var1.getPersistentDataContainer().has(this.phoneTag, PersistentDataType.BYTE);
   }

   EquipmentSlot held(Player var1) {
      return null;
   }

   ItemStack has(Player var1) {
      return null;
   }

   void send(Player var1, UUID var2, char var3, String var4) {
      if (this.phone(var1).tooFast()) {
         this.say(var1, "Slow down a little.");
      } else {
         String why = this.send(var1.getUniqueId(), var1.getName(), var2, var3, var4);
         if (why != null) {
            this.say(var1, why);
         }
      }
   }

   /** Why these two cannot write to or call each other, or null when they can. The group is open to everybody. */
   String refusal(UUID from, UUID to) {
      Group group = this.store.group(to);
      if (to.equals(Store.ALL)) {
         return null;
      } else if (group != null) {
         return group.members.containsKey(from) ? null : "You are not in this group.";
      } else if (this.blockade(from, to) != null) {
         return this.blockade(from, to);
      } else if (this.store.person(to).onlyFriends && !this.store.person(to).friends.contains(from)) {
         return this.store.name(to) + " takes calls and messages from friends only.";
      } else {
         return null;
      }
   }

   /** Why one of these two does not want to hear from the other, or null. */
   String blockade(UUID from, UUID to) {
      if (this.store.person(from).blocked.contains(to)) {
         return "You blocked " + this.store.name(to) + ". Use /phone unblock " + this.store.name(to) + " first.";
      } else {
         return this.store.person(to).blocked.contains(from) ? this.store.name(to) + " does not take calls or messages from you." : null;
      }
   }

   private void block(Player player, UUID other, boolean yes) {
      String name = "<yellow>" + this.store.name(other) + "</yellow>";
      if (this.friends.block(player.getUniqueId(), other, yes)) {
         this.app.friends(player.getUniqueId(), other, "gone");
         this.say(player, yes ? name + " cannot call you or write to you any more." : name + " can call you and write to you again.");
      } else {
         this.say(player, name + (yes ? " is blocked already." : " is not blocked."));
      }
   }

   private List<String> blocked(Player player) {
      return this.store.person(player.getUniqueId()).blocked.stream().map(this.store::name).sorted(String.CASE_INSENSITIVE_ORDER).toList();
   }

   /** Sends a message. Returns null, or the reason why it was not sent. */
   String send(UUID from, String name, UUID to, char kind, String text) {
      return this.send(from, name, to, kind, text, 0L, false);
   }

   /** The same for an answer to another message of this chat, or for a forwarded message. */
   String send(UUID var1, String var2, UUID var3, char var4, String var5, long replyTo, boolean forwarded) {
      String var6 = var5.replaceAll("[[\\p{Cc}\\p{Cf}§]&&[^\\x{200D}]]", " ").strip();
      var6 = var6.codePointCount(0, var6.length()) > 200 ? var6.substring(0, var6.offsetByCodePoints(0, 200)) : var6;
      String why = this.refusal(var1, var3);
      if (why != null) {
         return why;
      }

      if (!var6.isEmpty() && !var3.equals(var1)) {
         Store.Message var7 = this.store.add(var3, var1, var4, var6, replyTo, forwarded);
         Echo.to(this.app, var1, var3, var7);
         if (Bukkit.getPlayer(var1) != null) {
            this.phone(var1).arrived(var3);
         }

         Group group = this.store.group(var3);
         boolean var8 = var3.equals(Store.ALL) || group != null;
         UUID var9 = var8 ? var3 : var1;
         Component var10 = mm("<gradient:#4a9bff:#b06bff>" + (var8 ? "Phone group" : "Phone") + "</gradient> <dark_gray>»</dark_gray> <aqua>")
            .append(Component.text(var2 + ": ", NamedTextColor.AQUA))
            .append(Component.text(var4 == 'p' ? "sent a photo" : (var4 == 'v' ? "sent a video" : (var4 == 'a' ? "sent a voice message" : var6)), NamedTextColor.WHITE));

         for (Player var12 : group != null
            ? group.members.keySet().stream().flatMap(id -> online(id).stream()).toList()
            : (var8 ? List.copyOf(Bukkit.getOnlinePlayers()) : online(var3))) {
            if (!var12.getUniqueId().equals(var1) && this.ready(var12) && !this.app.message(var12, var9, var7) && !this.phone(var12).arrived(var9)) {
               if (var8) {
                  var12.sendActionBar(var10);
               } else {
                  var12.sendMessage(var10);
               }

               if (!this.store.person(var12.getUniqueId()).quiet) {
                  var12.playSound(var12.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7F, 1.6F);
               }
            }
         }
      }

      return null;
   }

   private static List<Player> online(UUID var0) {
      Player var1 = Bukkit.getPlayer(var0);
      return var1 == null ? List.of() : List.of(var1);
   }

   void ask(Player var1, UUID var2) {
      ActionButton var3 = ActionButton.builder(Component.text("Send", NamedTextColor.GREEN)).width(100).action(DialogAction.customClick((var2x, var3x) -> {
         String var4x = var2x.getText("text");
         if (var4x != null && var3x instanceof Player var5 && this.ready(var5)) {
            this.main(() -> {
               if (var5.isOnline()) {
                  this.phone(var5).calm(8);
                  this.send(var5, var2, 't', var4x);
               }
            });
         }
      }, (Options)Options.builder().uses(1).lifetime(Duration.ofMinutes(15L)).build())).build();
      ActionButton var4 = ActionButton.builder(Component.text("Cancel"))
         .width(100)
         .action(
            DialogAction.customClick(
               (var2x, var3x) -> this.main(() -> this.phone(var1).calm(8)), (Options)Options.builder().uses(1).lifetime(Duration.ofMinutes(15L)).build()
            )
         )
         .build();
      var1.showDialog(
         Dialog.create(
            var4x -> ((Builder)var4x.empty())
               .base(
                  DialogBase.builder(Component.text("Message to " + this.store.name(var2)))
                     .inputs(List.of(DialogInput.text("text", Component.text("Your message")).width(300).maxLength(200).build()))
                     .build()
               )
               .type(DialogType.confirmation(var3, var4))
         )
      );
   }

   @EventHandler(
      priority = EventPriority.LOWEST,
      ignoreCancelled = true
   )
   public void onChat(AsyncChatEvent var1) {
      if (this.take(var1.getPlayer(), PlainTextComponentSerializer.plainText().serialize(var1.originalMessage()))) {
         var1.setCancelled(true);
         var1.viewers().clear();
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST,
      ignoreCancelled = true
   )
   public void onOldChat(AsyncPlayerChatEvent var1) {
      if (this.take(var1.getPlayer(), var1.getMessage())) {
         var1.setCancelled(true);
         var1.getRecipients().clear();
      }
   }

   private boolean take(Player var1, String var2) {
      Phone var3 = this.phones.get(var1.getUniqueId());
      boolean var4 = var3 != null && var3.writingTo() != null;
      UUID var5 = var3 == null ? null : var3.lineTo();
      if (var5 == null) {
         return false;
      } else {
         this.main(() -> {
            if (var1.isOnline() && this.ready(var1)) {
               this.send(var1, var5, 't', var2);
               if (!var4) {
                  this.say(var1, "Your line went to the phone chat with " + this.store.name(var5) + ", not to everybody.");
               }
            }
         });
         return true;
      }
   }

   @EventHandler
   public void onKeys(PlayerInputEvent var1) {
      this.phone(var1.getPlayer()).keys(var1.getInput());
   }

   @EventHandler(
      priority = EventPriority.LOW
   )
   public void onClick(PlayerInteractEvent var1) {
      Player var2 = var1.getPlayer();
      Phone var3 = this.phone(var2);
      EquipmentSlot var4 = this.held(var2);
      if (var4 != null && var1.getAction() != Action.PHYSICAL) {
         if (var3.active()) {
            var1.setCancelled(true);
            var3.click();
         } else if (var4 == var1.getHand() && var1.getAction().isRightClick() && this.ready(var2)) {
            Block var5 = var1.getClickedBlock();
            if (var5 == null || !var5.getType().isInteractable() || var2.isSneaking()) {
               var1.setCancelled(true);
               var3.click();
            }
         }
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onEntity(PlayerInteractEntityEvent var1) {
      Player var2 = var1.getPlayer();
      if (this.phone(var2).active() || var1.getRightClicked() instanceof ItemFrame && this.is(var2.getInventory().getItem(var1.getHand()))) {
         var1.setCancelled(true);
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent var1) {
      if (var1.getDamager() instanceof Player var2 && this.phone(var2).active()) {
         var1.setCancelled(true);
         this.phone(var2).click();
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onHurt(EntityDamageEvent var1) {
      if (var1.getEntity() instanceof Player var2 && var1.getFinalDamage() > 0.0) {
         this.phone(var2).forceClose();
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onDeath(PlayerDeathEvent var1) {
      this.phone(var1.getPlayer()).forceClose();
   }

   @EventHandler
   public void onWorld(PlayerChangedWorldEvent var1) {
      this.phone(var1.getPlayer()).forceClose();
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onCommand(PlayerCommandPreprocessEvent var1) {
      if (!var1.getMessage().toLowerCase(Locale.ROOT).matches("/(akhuphone:)?phone\\b.*")) {
         this.phone(var1.getPlayer()).close();
      }
   }

   @EventHandler
   public void onCraft(PrepareItemCraftEvent var1) {
      if (Arrays.stream(var1.getInventory().getMatrix()).anyMatch(this::is)) {
         var1.getInventory().setResult(null);
      }
   }

   @EventHandler(
      ignoreCancelled = true
   )
   public void onCrafter(CrafterCraftEvent var1) {
      if (var1.getBlock().getState() instanceof InventoryHolder var2 && Arrays.stream(var2.getInventory().getContents()).anyMatch(this::is)) {
         var1.setCancelled(true);
      }
   }

   @EventHandler
   public void onResult(PrepareResultEvent var1) {
      if (Arrays.stream(var1.getInventory().getContents()).anyMatch(this::is)) {
         var1.setResult(null);
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onJoin(PlayerJoinEvent var1) {
      this.arrive(var1.getPlayer());
   }

   private void arrive(Player var1) {
      Phone.walk(this, var1);
      this.phones.put(var1.getUniqueId(), new Phone(this, var1.getUniqueId()));
      Store.Person var2 = this.store.person(var1.getUniqueId());
      if (!var2.name.equals(var1.getName())) {
         var2.name = var1.getName();
         this.store.save(var1.getUniqueId());
      }
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onQuit(PlayerQuitEvent var1) {
      UUID var2 = var1.getPlayer().getUniqueId();
      this.calls.end(var2, "Call ended");
      this.webcam.quit(var2);
      this.relay.quit(var2);
      this.voice.quit(var2);
      this.app.quit(var2);
      this.phone(var2).close();
      this.phones.remove(var2);
   }

   private void tick() {
      this.camera.tick();
      this.calls.tick();
      this.webcam.tick();
      this.relay.tick();
      this.voice.tick();
      this.app.tick();

      for (Player var2 : Bukkit.getOnlinePlayers()) {
         Phone var3 = this.phone(var2);
         boolean var4 = this.ready(var2);
         EquipmentSlot var5 = var4 ? this.held(var2) : null;
         if (var5 != null) {
            this.own(var2, var5);
         }

         var3.tick(var2, var5 != null);
         if (var4 && !var3.greeted) {
            var3.greeted = true;
            this.skins.of(var2);
            UUID var6 = var2.getUniqueId();
            int var7 = this.store.unread(var6) - this.store.unread(var6, Store.ALL);
            if (var7 > 0 && !var2.getListeningPluginChannels().contains("akhuphone:app")) {
               this.say(var2, "New messages: <yellow>" + var7 + "</yellow>. Read them with the <yellow>AKHU Phone</yellow> mod.");
            }
         }
      }
   }

   public boolean onCommand(CommandSender var1, Command var2, String var3, String[] var4) {
      if (!(var1 instanceof Player var5)) {
         var1.sendMessage("Only players have a phone.");
         return true;
      } else if (!this.ready(var5)) {
         return true;
      } else {
         String var6 = var4.length == 0 ? "" : var4[0].toLowerCase(Locale.ROOT);
         switch (var6) {
            case "":
               if (this.app.open(var5)) {
                  return true;
               }

               this.say(var5, "You need the <yellow>AKHU Phone</yellow> mod. Ask an admin for it.");
               break;
            case "answer":
               this.calls.answer(var5);
               break;
            case "hangup":
               this.calls.end(var5.getUniqueId(), "Call ended");
               break;
            case "blocked":
               List<String> names = this.blocked(var5);
               this.say(var5, names.isEmpty() ? "You blocked nobody." : "You blocked: <yellow>" + String.join("</yellow>, <yellow>", names));
               break;
            case "block":
            case "unblock":
               UUID other = var4.length < 2 ? null : this.find(var4[1]);
               if (other == null) {
                  this.say(var5, "Player not found. Use: <yellow>/phone " + var6 + " Bob");
               } else if (other.equals(var5.getUniqueId())) {
                  this.say(var5, "That is you.");
               } else {
                  this.block(var5, other, var6.equals("block"));
               }
               break;
            case "text":
            case "call":
            case "video":
               UUID var9 = var4.length < 2 ? null : this.find(var4[1]);
               if (var9 == null) {
                  this.say(var5, "Player not found. Use: <yellow>/phone " + var6 + " Bob" + (var6.equals("text") ? " hello" : ""));
               } else if (var9.equals(var5.getUniqueId())) {
                  this.say(var5, "That is you.");
               } else if (this.has(var5) == null && !this.app.has(var5.getUniqueId())) {
                  this.say(var5, "You need the <yellow>AKHU Phone</yellow> mod. Ask an admin for it.");
               } else if (var6.equals("text") && var4.length == 2) {
                  this.ask(var5, var9);
               } else if (var6.equals("text")) {
                  this.send(var5, var9, 't', String.join(" ", Arrays.copyOfRange(var4, 2, var4.length)));
               } else {
                  this.calls.start(var5, var9, var6.equals("video"));
               }
               break;
            default:
               this.say(
                  var5,
                  "<yellow>/phone</yellow> open it, <yellow>/phone text Bob hello</yellow>, <yellow>/phone call Bob</yellow>, <yellow>/phone video Bob</yellow>, <yellow>/phone answer</yellow>, <yellow>/phone hangup</yellow>, <yellow>/phone block Bob</yellow>, <yellow>/phone unblock Bob</yellow>, <yellow>/phone blocked"
               );
         }

         return true;
      }
   }

   private UUID find(String var1) {
      Player var2 = Bukkit.getPlayerExact(var1);
      return var2 != null
         ? var2.getUniqueId()
         : this.store.everybody().stream().filter(var2x -> this.store.name(var2x).equalsIgnoreCase(var1)).findFirst().orElse(null);
   }

   public List<String> onTabComplete(CommandSender var1, Command var2, String var3, String[] var4) {
      if (var4.length == 2 && var4[0].equalsIgnoreCase("unblock") && var1 instanceof Player player) {
         return this.blocked(player).stream().filter(name -> name.toLowerCase(Locale.ROOT).startsWith(var4[1].toLowerCase(Locale.ROOT))).toList();
      }

      List<String> var5 = var4.length == 1
         ? List.of("text", "call", "video", "answer", "hangup", "block", "unblock", "blocked")
         : (
            var4.length == 2 && List.of("text", "call", "video", "block").contains(var4[0].toLowerCase(Locale.ROOT))
               ? this.store.everybody().stream().map(this.store::name).toList()
               : List.of()
         );
      return var5.stream().filter(var1x -> var1x.toLowerCase(Locale.ROOT).startsWith(var4[var4.length - 1].toLowerCase(Locale.ROOT))).toList();
   }
}
