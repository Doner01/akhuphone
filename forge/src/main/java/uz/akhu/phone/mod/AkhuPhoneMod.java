package uz.akhu.phone.mod;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import uz.akhu.phone.mod.ui.Host;

/** The phone in Minecraft 1.12.2. Everything that is not the game itself is the same code as in the mod for new versions. */
@Mod(modid = "akhuphone", name = "AKHU Phone", useMetadata = true, clientSideOnly = true, acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.12.2]")
public final class AkhuPhoneMod implements App.Game {
   static final Logger LOG = LogManager.getLogger("AkhuPhone");
   static final String ADDRESSES = "213.230.69.193:20159, node2.mchost.uz:20159, akhu.mchost.uz:25565, akhu.mchost.uz:20159";
   static final String RELAY = "http://node2.mchost.uz:20352/phone/";
   private static final List<String> CHANNELS = List.of("app", "video", "photo", "state", "token", "voice");
   /** A 1.12.2 game cannot send more in one packet. */
   private static final int LONGEST = 32767;
   private static AkhuPhoneMod mod;
   private final Minecraft game = Minecraft.getMinecraft();
   private final Executor main = this.game::addScheduledTask;
   private Path folder;
   private List<String> servers = List.of();
   private String micName = "";
   private KeyBinding key;
   private KeyBinding side;
   private Webcam webcam;
   private Shots shots;
   private volatile Host.Sky sky;
   private Voice voice;
   private Film film;
   private Glass glass;
   private App app;
   private SurfaceSurvey surface;
   private NetHandlerPlayClient visited;
   private boolean micAllowed;
   private boolean muted;
   private volatile boolean testing;
   private int ticks;
   private boolean speaker = true;
   private volatile float volume = 1.0F;
   private volatile String chosenMic = "";
   private volatile String chosenSpeaker = "";
   private boolean listening;
   private volatile boolean recording;
   private boolean keyMade;
   private float gameSound = 1.0F;

   @Mod.EventHandler
   public void init(FMLInitializationEvent event) {
      mod = this;
      Curve.allowLongKeys();
      this.folder = Loader.instance().getConfigDir().toPath().resolve("akhuphone");
      this.surface = new SurfaceSurvey(this.folder);
      URI relay = this.settings();
      this.film = new Film(data -> this.send("video", data));
      this.glass = new Glass(this.film, () -> this.shots.seen());
      this.shots = new Shots(this.game, this.film);
      this.webcam = new Webcam(() -> {
         throw new IOException("The webcam does not work on 1.12.2.");
      }, this.main, image -> this.film.picture(Host.Cam.WEBCAM, image), text -> this.app.webcamGone(text));
      this.voice = new Voice(
         () -> JavaSound.mic(this.chosenMic.isEmpty() ? this.micName : this.chosenMic),
         () -> JavaSound.speaker(this.chosenSpeaker, () -> this.volume * this.gameSound),
         this.main,
         data -> {
            if (this.recording) {
               this.app.recordVoice(data);
            } else if (this.testing) {
               this.main.execute(() -> this.voice.hear(data));
            } else {
               this.send("voice", data);
            }
         },
         text -> this.app.input(phone -> phone.note(text))
      );
      this.app = new App(this, this.folder, relay, this.film, this.glass);
      this.loadKey();
      for (String channel : CHANNELS) {
         NetworkRegistry.INSTANCE.newEventDrivenChannel("akhuphone:" + channel).register(new Object() {
            @SubscribeEvent
            public void packet(FMLNetworkEvent.ClientCustomPacketEvent event) {
               ByteBuf from = event.getPacket().payload();
               byte[] data = new byte[from.readableBytes()];
               from.readBytes(data);
               main.execute(() -> received(channel, data));
            }
         });
      }

      this.key = new KeyBinding("key.akhuphone.phone", Keyboard.KEY_K, "key.category.akhuphone.keys");
      this.side = new KeyBinding("key.akhuphone.side", Keyboard.KEY_J, "key.category.akhuphone.keys");
      ClientRegistry.registerKeyBinding(this.key);
      ClientRegistry.registerKeyBinding(this.side);
      MinecraftForge.EVENT_BUS.register(this);
      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         this.surface.close();
         this.app.quit();
         this.shots.quit();
         this.voice.quit();
      }, "AkhuPhone end"));
   }

   @Mod.EventHandler
   public void ready(FMLPostInitializationEvent event) {
      try {
         for (Map.Entry<String, RenderPlayer> render : this.game.getRenderManager().getSkinMap().entrySet()) {
            PhoneModel.into(render.getValue(), render.getKey().equals("slim"));
         }
      } catch (RuntimeException e) {
         LOG.warn("The phone in the hand cannot be shown", e);
      }
   }

   private void received(String channel, byte[] data) {
      if (!this.home()) {
         return;
      }

      switch (channel) {
         case "app" -> this.app.json(data);
         case "video" -> this.film.packet(data);
         case "photo" -> this.app.photoPart(data);
         case "voice" -> {
            if (this.speaker) {
               this.voice.hear(data);
            }
         }
         case "token" -> {
            if (!this.keyMade) {
               this.keyMade = true;
               this.makeKey(data);
            }
         }
         case "state" -> {
            int state = data.length == 1 ? data[0] : -1;
            if (state == 2 || state == 3) {
               this.micAllowed = state == 2;
               this.testing &= !this.micAllowed;
               if (this.micAllowed) {
                  this.voice.retry();
               }

               this.mic();
            }
         }
         default -> {
         }
      }
   }

   private void newVisit() {
      this.webcam.stop();
      this.shots.cam(Host.Cam.OFF);
      this.film.live(false);
      this.film.cam(Host.Cam.OFF);
      this.micAllowed = false;
      this.muted = false;
      this.recording = false;
      this.testing = false;
      this.voice.stop();
      this.keyMade = false;
      this.app.visit();
      if (this.visited != null && this.home()) {
         // Forge tells this only to servers with Forge.
         String all = String.join("\0", CHANNELS.stream().map(c -> "akhuphone:" + c).toList());
         this.packet("REGISTER", all.getBytes(StandardCharsets.UTF_8));
      }
   }

   private void packet(String channel, byte[] data) {
      NetHandlerPlayClient to = this.game.getConnection();
      if (to != null) {
         to.sendPacket(new CPacketCustomPayload(channel, new PacketBuffer(Unpooled.wrappedBuffer(data))));
      }
   }

   private void send(String channel, byte[] data) {
      if (this.home() && data.length <= LONGEST) {
         this.packet("akhuphone:" + channel, data);
      }
   }

   @SubscribeEvent
   public void tick(TickEvent.ClientTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
         return;
      }

      NetHandlerPlayClient now = this.game.player == null ? null : this.game.player.connection;
      if (now != this.visited) {
         this.visited = now;
         this.newVisit();
      }

      this.gameSound = this.game.gameSettings.getSoundLevel(SoundCategory.MASTER) * this.game.gameSettings.getSoundLevel(SoundCategory.VOICE);
      this.surface.tick(this.game);
      // Twice a second is enough for the weather.
      if (this.ticks++ % 10 == 0) {
         this.sky = this.lookUp();
      }

      if (!this.listening && this.game.getSoundHandler() != null) {
         this.listening = true;
         this.game.getSoundHandler().addListener(this::heard);
      }

      while (this.key.isPressed()) {
         if (this.app.ringing()) {
            this.app.run(this.app::answer);
         }

         if (this.game.currentScreen == null) {
            this.open();
         } else {
            this.sameKey();
         }
      }

      while (this.side.isPressed()) {
         if (this.app.small()) {
            this.app.run(() -> this.app.set("side", this.app.get("side", "off").equals("on") ? "off" : "on"));
         }
      }
   }

   /** Another mod opened something with the same key. Without a word it would look as if the phone were broken. */
   private void sameKey() {
      for (KeyBinding other : this.game.gameSettings.keyBindings) {
         if (other != this.key && other.getKeyCode() == this.key.getKeyCode() && this.game.player != null) {
            LOG.warn("The key of the phone is used by {} too", other.getKeyDescription());
            this.game.player.sendMessage(new TextComponentTranslation(
               "akhuphone.same_key", this.key.getDisplayName(), new TextComponentTranslation(other.getKeyDescription())
            ));
            return;
         }
      }
   }

   @SubscribeEvent
   public void menuKey(GuiScreenEvent.KeyboardInputEvent.Post event) {
      GuiScreen on = event.getGui();
      if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent() && Keyboard.getEventKey() == this.key.getKeyCode() && this.game.currentScreen == on
         && (on instanceof GuiMainMenu || on instanceof GuiIngameMenu || on instanceof GuiMultiplayer)) {
         this.game.displayGuiScreen(new PhoneScreen(this.app, this.glass, this.key, this.side, on));
      }
   }

   @SubscribeEvent
   public void frame(TickEvent.RenderTickEvent event) {
      if (event.phase == TickEvent.Phase.START) {
         if (this.game.currentScreen instanceof PhoneScreen phone) {
            phone.look();
         }

         this.shots.before(event.renderTickTime);
      } else {
         this.sway();
         Gl.flat(this.game);

         try {
            this.glass.draw(this.game.displayWidth, this.game.displayHeight, this.app.shown(), this.app.small(), this.app.get("side", "off").equals("on"), this.app.get("place", "middle"));
            this.glass.marks(false, this.voice.open() && !this.app.shown(), null, this.app.shown() || this.app.small());
         } finally {
            Gl.done();
         }
      }
   }

   private void sway() {
      EntityPlayer me = this.game.player;
      if (me == null) {
         this.glass.moves(false, 0.0, false);
      } else {
         double speed = me.onGround ? Math.sqrt(me.motionX * me.motionX + me.motionZ * me.motionZ) / 0.13 : 0.0;
         this.glass.moves(true, Math.min(1.3, speed), this.game.currentScreen instanceof PhoneScreen phone && phone.walking());
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void world(RenderWorldLastEvent event) {
      this.shots.frame();
   }

   /** While the phone is open it is alone on the screen: the game does not draw the own hand or what it holds. */
   @SubscribeEvent
   public void hand(RenderHandEvent event) {
      if (Shots.extra || this.app.shown()) {
         event.setCanceled(true);
      }
   }

   /** The black box around a block is not part of a photo. */
   @SubscribeEvent
   public void outline(DrawBlockHighlightEvent event) {
      if (Shots.extra || this.app.shown()) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void angle(EntityViewRenderEvent.FOVModifier event) {
      if (Shots.extra) {
         event.setFOV(Shots.angle());
      }
   }

   /** How this player holds a phone: 0 not at all, 1 looking at it, 2 for a selfie, 3 in the own selfie picture. */
   static int holds(Entity who) {
      if (mod == null || mod.app == null) {
         return 0;
      } else if (who == mod.game.player) {
         return Shots.selfie ? 3 : mod.app.holding();
      } else {
         return mod.home() ? mod.app.holds(who.getUniqueID()) : 0;
      }
   }

   private void mic() {
      this.voice.mic(this.recording || this.testing || this.micAllowed && !this.muted);
   }

   @Override
   public void open() {
      this.main.execute(() -> {
         if (this.game.currentScreen == null) {
            this.game.displayGuiScreen(new PhoneScreen(this.app, this.glass, this.key, this.side, null));
         }
      });
   }

   @Override
   public String version() {
      return Loader.instance().getIndexedModList().get("akhuphone").getVersion();
   }

   @Override
   public String key() {
      return this.key == null ? "K" : this.key.getDisplayName();
   }

   @Override
   public Path pictures() {
      return this.game.gameDir.toPath().resolve("screenshots");
   }

   @Override
   public String name() {
      return this.game.getSession().getUsername();
   }

   @Override
   public Host.Sky sky() {
      return this.sky;
   }

   private Host.Sky lookUp() {
      if (this.game.world == null || this.game.player == null) {
         return null;
      }

      BlockPos at = new BlockPos(this.game.player);
      Biome biome = this.game.world.getBiome(at);
      String sky = "clear";
      if (!this.game.world.provider.isSurfaceWorld()) {
         sky = "none";
      } else if (this.game.world.isThundering()) {
         sky = "storm";
      } else if (this.game.world.isRaining()) {
         sky = biome.getTemperature(at) < 0.15F ? "snow" : (biome.canRain() ? "rain" : "cloud");
      }

      return new Host.Sky(this.game.world.getWorldTime(), sky, biome.getBiomeName());
   }

   @Override
   public Host.MapView map() {
      return this.surface.view();
   }

   @Override
   public BufferedImage terrain(int x, int z, int step, int w, int h) {
      return this.surface.terrain(x, z, step, w, h);
   }

   /** There is no browser for a game this old. The build puts a fitting text on that page. */
   @Override
   public String webState() {
      return "old";
   }

   @Override
   public void copy(String text) {
      this.main.execute(() -> GuiScreen.setClipboardString(text));
   }

   /** Allowlisted technical metadata only: no settings, relay addresses, logs, chats or world data. */
   @Override
   public String diagnostics() {
      com.google.gson.JsonObject result = new com.google.gson.JsonObject();
      result.addProperty("mod", this.version());
      result.addProperty("minecraft", "1.12.2-forge");
      com.google.gson.JsonArray mods = new com.google.gson.JsonArray();
      Loader.instance().getActiveModList().stream()
         .filter(m -> m.getModId().matches("[A-Za-z0-9_.-]{1,64}"))
         .map(m -> {
            String version = m.getVersion().replaceAll("[^a-zA-Z0-9.+_-]", "");
            return m.getModId().toLowerCase(Locale.ROOT) + "@" + version.substring(0, Math.min(48, version.length()));
         })
         .sorted().limit(128).forEach(mods::add);
      result.add("mods", mods);
      return result.toString();
   }

   @Override
   public void send(byte[] json) {
      this.send("app", json);
   }

   @Override
   public void sendPhoto(byte[] part) {
      this.send("photo", part);
   }

   @Override
   public void cam(Host.Cam to) {
      this.main.execute(() -> {
         this.shots.cam(to);
         if (to == Host.Cam.WEBCAM) {
            this.webcam.start();
         } else {
            this.webcam.stop();
         }
      });
   }

   @Override
   public void record(boolean on) {
      this.main.execute(() -> {
         // As with calls, the microphone opens only on the servers in the settings.
         this.recording = on && this.home();
         this.mic();
      });
   }

   @Override
   public void tune(double gain, double gate, boolean clean) {
      this.voice.tune(gain, gate, clean);
   }

   @Override
   public void testMic(boolean on) {
      this.main.execute(() -> {
         // A call has the microphone already, and the other one should not hear a test.
         this.testing = on && !this.micAllowed;
         this.voice.retry();
         this.mic();
      });
   }

   @Override
   public double micLevel() {
      return this.voice.level();
   }

   @Override
   public void hear(byte[] packet) {
      this.main.execute(() -> this.voice.hear(packet));
   }

   @Override
   public void wide(boolean yes) {
      this.shots.wide(yes);
      this.glass.wide(yes);
   }

   @Override
   public void camera(double zoom, boolean smooth) {
      this.main.execute(() -> this.shots.settings(zoom, smooth));
   }

   @Override
   public void photo(Consumer<BufferedImage> to) {
      this.main.execute(() -> {
         if (!this.shots.photo(to)) {
            to.accept(null);
         }
      });
   }

   @Override
   public void head(String id, BiConsumer<BufferedImage, Boolean> to) {
      this.main.execute(() -> to.accept(this.face(id), false));
      // The skin may still be on its way.
      Thread later = new Thread(() -> {
         try {
            Thread.sleep(5000L);
            this.main.execute(() -> to.accept(this.face(id), true));
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }
      }, "AkhuPhone head");
      later.setDaemon(true);
      later.start();
   }

   private BufferedImage face(String id) {
      try {
         NetworkPlayerInfo info = this.game.getConnection() == null ? null : this.game.getConnection().getPlayerInfo(UUID.fromString(id));
         if (info == null) {
            return null;
         }

         this.game.getTextureManager().bindTexture(info.getLocationSkin());
         int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
         int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
         // Mods may bring bigger skins.
         int s = w / 64;
         if (s < 1 || w > 4096 || h < 16 * s || h > 4096) {
            return null;
         }

         ByteBuffer all = BufferUtils.createByteBuffer(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
         GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
         GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, all);
         BufferedImage face = new BufferedImage(8, 8, 1);
         for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
               int hat = all.getInt(((8 + y) * s * w + (40 + x) * s) * 4);
               int c = hat >>> 24 > 127 ? hat : all.getInt(((8 + y) * s * w + (8 + x) * s) * 4);
               face.setRGB(x, y, (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255);
            }
         }

         return face;
      } catch (RuntimeException e) {
         LOG.debug("Head", e);
         return null;
      }
   }

   @Override
   public void mute(boolean on) {
      this.main.execute(() -> {
         this.muted = on;
         this.mic();
      });
   }

   @Override
   public List<String> speakers() {
      return JavaSound.speakers();
   }

   @Override
   public List<String> microphones() {
      return JavaSound.mics();
   }

   private void play(ResourceLocation name, SoundCategory from, float loud, float pitch) {
      this.game.getSoundHandler().playSound(new PositionedSoundRecord(name, from, loud, pitch, false, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F));
   }

   @Override
   public void noise(App.Noise noise) {
      // Some sounds have other names in new versions. What this game does not have is left out.
      ResourceLocation name = new ResourceLocation(noise.name().replace("block.note_block.", "block.note."));
      if (SoundEvent.REGISTRY.containsKey(name)) {
         this.main.execute(() -> this.play(name, SoundCategory.VOICE, noise.loud(), noise.pitch()));
      }
   }

   /** Hears every sound the player hears and passes it on during a call. Sounds from the call itself are VOICE, so nothing goes in circles. */
   private void heard(ISound sound, SoundEventAccessor set) {
      SoundCategory source = sound.getCategory();
      if (this.app.carries() && !sound.canRepeat() && source != SoundCategory.VOICE && source != SoundCategory.MUSIC && source != SoundCategory.MASTER) {
         double loud = Math.min(1.0F, sound.getVolume());
         if (sound.getAttenuationType() != ISound.AttenuationType.NONE && this.game.player != null) {
            double far = Math.sqrt(this.game.player.getDistanceSq(sound.getXPosF(), sound.getYPosF(), sound.getZPosF()));
            loud *= 1.0 - far / Math.max(16.0F, 16.0F * sound.getVolume());
         }

         if (loud > 0.04) {
            this.app.noise(new App.Noise(sound.getSoundLocation().toString().replace("block.note.", "block.note_block."), (float)loud * 0.8F, sound.getPitch()));
         }
      }
   }

   @Override
   public void voice(boolean on, float loud, String microphone, String output) {
      this.volume = loud;
      this.main.execute(() -> {
         this.speaker = on;
         if (!this.chosenSpeaker.equals(output)) {
            this.chosenSpeaker = output;
            this.voice.newSpeaker();
         }

         if (!this.chosenMic.equals(microphone)) {
            this.chosenMic = microphone;
            this.voice.mic(false);
            this.mic();
         }
      });
   }

   @Override
   public boolean inWorld() {
      return this.game.world != null;
   }

   @Override
   public boolean hasWebcam() {
      return false;
   }

   private void ui(SoundEvent what, float pitch, float loud) {
      this.play(what.getSoundName(), SoundCategory.MASTER, loud, pitch);
   }

   @Override
   public void sound(String name) {
      this.main.execute(() -> {
         switch (name) {
            case "send" -> this.ui(SoundEvents.BLOCK_NOTE_PLING, 1.8F, 0.25F);
            case "lock" -> this.ui(SoundEvents.BLOCK_COMPARATOR_CLICK, 1.6F, 0.25F);
            case "message" -> this.ui(SoundEvents.BLOCK_NOTE_CHIME, 1.6F, 0.25F);
            case "eat" -> this.ui(SoundEvents.ENTITY_ITEM_PICKUP, 1.2F, 0.35F);
            case "point" -> this.ui(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.3F, 0.25F);
            case "win" -> this.ui(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.4F, 0.4F);
            case "crash" -> this.ui(SoundEvents.ENTITY_GENERIC_EXPLODE, 1.5F, 0.18F);
            case "lose" -> this.ui(SoundEvents.BLOCK_NOTE_BASS, 0.7F, 0.6F);
            case "hop" -> this.ui(SoundEvents.ENTITY_SMALL_SLIME_JUMP, 1.3F, 0.3F);
            case "spring" -> this.ui(SoundEvents.ENTITY_SLIME_JUMP, 1.7F, 0.5F);
            case "break" -> this.ui(SoundEvents.BLOCK_STONE_BREAK, 1.5F, 0.4F);
            case "land" -> this.ui(SoundEvents.BLOCK_STONE_PLACE, 1.4F, 0.35F);
            case "flap" -> this.ui(SoundEvents.ENTITY_ENDERDRAGON_FLAP, 1.9F, 0.1F);
            default -> {
               if (name.startsWith("ring:")) {
                  this.ring(name.split(":"));
               } else {
                  this.ui(SoundEvents.UI_BUTTON_CLICK, 1.4F, 0.25F);
               }
            }
         }
      });
   }

   /** A note of a ringing tone: "ring", the note block instrument, and how high it is, from 0 to 24 as in the game. */
   private void ring(String[] note) {
      SoundEvent block = switch (note[1]) {
         case "chime" -> SoundEvents.BLOCK_NOTE_CHIME;
         case "harp" -> SoundEvents.BLOCK_NOTE_HARP;
         case "pling", "bit" -> SoundEvents.BLOCK_NOTE_PLING;
         case "xylophone" -> SoundEvents.BLOCK_NOTE_XYLOPHONE;
         case "flute" -> SoundEvents.BLOCK_NOTE_FLUTE;
         case "banjo" -> SoundEvents.BLOCK_NOTE_GUITAR;
         default -> SoundEvents.BLOCK_NOTE_BELL;
      };
      this.ui(block, (float)Math.pow(2.0, (Integer.parseInt(note[2]) - 12) / 12.0), 0.9F);
   }

   @Override
   public boolean home() {
      ServerData server = this.game.getCurrentServerData();
      return server != null && !this.game.isSingleplayer() && this.servers.contains(address(server.serverIP));
   }

   static String address(String text) {
      String clean = text.strip().toLowerCase(Locale.ROOT);
      return clean.contains(":") ? clean : clean + ":25565";
   }

   static String chosen(String saved, String builtIn) {
      String own = saved.strip();
      return own.isEmpty() ? builtIn : own;
   }

   private URI settings() {
      Properties all = new Properties();
      for (String name : List.of("addresses", "relay", "microphone")) {
         all.setProperty(name, "");
      }

      Path file = this.folder.resolve("settings.properties");

      try {
         Files.createDirectories(this.folder);
         if (Files.exists(file)) {
            try (Reader in = Files.newBufferedReader(file)) {
               all.load(in);
            }
         } else {
            try (Writer out = Files.newBufferedWriter(file)) {
               all.store(
                  out, "addresses: the only addresses that may use the microphone. addresses, relay: empty = the ones built into the mod. microphone: a part of the name, empty = the normal one."
               );
            }
         }
      } catch (IllegalArgumentException | IOException e) {
         LOG.warn("The settings cannot be read", e);
      }

      this.servers = Arrays.stream(chosen(all.getProperty("addresses"), ADDRESSES).split(",")).map(AkhuPhoneMod::address).toList();
      this.micName = all.getProperty("microphone").strip();

      try {
         return URI.create(chosen(all.getProperty("relay"), RELAY));
      } catch (IllegalArgumentException e) {
         LOG.warn("The relay address is wrong", e);
         return URI.create(RELAY);
      }
   }

   private Path keyFile() {
      return this.folder.resolve(this.game.getSession().getProfile().getId() + ".key");
   }

   private void loadKey() {
      try {
         if (Files.exists(this.keyFile())) {
            this.app.use(new Secret(Files.readAllBytes(this.keyFile())));
         }
      } catch (GeneralSecurityException | IOException e) {
         LOG.warn("The phone key cannot be read. Join the server for a new one", e);
      }
   }

   private void makeKey(byte[] server) {
      try {
         Curve mine = new Curve();
         Secret secret = new Secret(mine.agree(server));
         this.send("token", mine.open());
         this.app.use(secret);
         Files.write(this.keyFile(), secret.token);
      } catch (GeneralSecurityException | IOException e) {
         LOG.warn("No phone key", e);
      }
   }
}
