package uz.akhu.phone.mod;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AfterKeyPress;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import uz.akhu.phone.mod.ui.Host;

public final class AkhuPhoneMod implements ClientModInitializer, App.Game {
   static final Logger LOG = LoggerFactory.getLogger("AkhuPhone");
   static final String ADDRESSES = "213.230.69.193:20159, node2.mchost.uz:20159, akhu.mchost.uz:25565, akhu.mchost.uz:20159";
   static final String RELAY = "http://node2.mchost.uz:20352/phone/";
   /** Before 1.3.0 the mod wrote its own addresses into settings.properties. Those are not a choice of the player, so a newer list wins. */
   private static final Set<String> WRITTEN_BY_OLD_MODS = Set.of(
      "213.230.69.193:20159, node2.mchost.uz:20159, akhu.mchost.uz:25565, akhu.mchost.uz:20159", "http://node2.mchost.uz:20352/phone/"
   );
   private static AkhuPhoneMod mod;
   private final Minecraft game = Minecraft.getInstance();
   private Path folder;
   private List<String> servers = List.of();
   private String cameraName = "";
   private String micName = "";
   private KeyMapping key;
   private KeyMapping side;
   private Webcam webcam;
   private Shots shots;
   /** What the phone shows about the weather, looked up once a tick. */
   private volatile Host.Sky sky;
   private Voice voice;
   private Film film;
   private Glass glass;
   /** Null without the mod Rinku. */
   private Web web;
   private App app;
   private SurfaceSurvey surface;
   private boolean micAllowed;
   private boolean muted;
   /** The player hears the own microphone, in the settings. */
   private volatile boolean testing;
   private int ticks;
   private boolean speaker = true;
   private volatile float volume = 1.0F;
   private volatile String chosenMic = "";
   private volatile String chosenSpeaker = "";
   private boolean listening;
   private volatile boolean recording;
   private boolean keyMade;
   /** A new version that waits for the game to close. */
   private volatile Path fresh;
   /** How far the mods of the browser are, as in Host.webState. */
   private volatile String install = "";

   /** The file of this mod, or null when it does not run from one. */
   private Path jar() {
      return FabricLoader.getInstance().getModContainer("akhuphone")
         .filter(mod -> mod.getOrigin().getKind() == net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH)
         .map(mod -> mod.getOrigin().getPaths().getFirst())
         .filter(path -> path.toString().endsWith(".jar") && Files.isRegularFile(path))
         .orElse(null);
   }

   private static String version(String mod) {
      return FabricLoader.getInstance().getModContainer(mod).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("0");
   }

   private static boolean fits(String mod, String needs) {
      try {
         return net.fabricmc.loader.api.metadata.version.VersionPredicate.parse(needs).test(net.fabricmc.loader.api.Version.parse(version(mod)));
      } catch (net.fabricmc.loader.api.VersionParsingException e) {
         return false;
      }
   }

   @Override
   public String version() {
      return version("akhuphone");
   }

   @Override
   public String key() {
      return this.key == null ? "K" : this.key.getTranslatedKeyMessage().getString();
   }

   /** Looks for a new version in the background, unless the player has switched that off. */
   private void update() {
      if (this.jar() == null || !this.app.get("update", "on").equals("on")) {
         return;
      }

      Thread.ofPlatform().daemon().name("AkhuPhone update").start(() -> {
         try {
            Path found = new Updater(Updater.NEWEST, Updater.FILES, this.folder.resolve("update"), this.version(), needs -> fits("minecraft", needs)).get();
            if (found != null) {
               this.fresh = found;
               this.app.input(phone -> phone.updated(found.getFileName().toString().replaceAll("^AkhuPhone-mod-|\\.jar$", "")));
            }
         } catch (IOException | RuntimeException e) {
            LOG.info("No new version of the phone could be looked up: {}", e.toString());
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }
      });
   }

   public void onInitializeClient() {
      mod = this;
      this.folder = FabricLoader.getInstance().getConfigDir().resolve("akhuphone");
      this.surface = new SurfaceSurvey(this.folder);
      URI relay = this.settings();
      this.film = new Film(data -> this.send(Bytes.VIDEO, data));
      if (FabricLoader.getInstance().isModLoaded("rinku")) {
         try {
            this.web = new RinkuWeb(this.game);
         } catch (LinkageError e) {
            LOG.warn("This version of Rinku does not work with the phone", e);
         }
      }

      this.glass = new Glass(this.film, () -> this.web == null ? null : this.web.view(), () -> this.shots.seen());
      this.shots = new Shots(this.game, this.film);
      this.webcam = new Webcam(
         () -> SdlCamera.open(this.cameraName), this.game, image -> this.film.picture(Host.Cam.WEBCAM, image), text -> this.app.webcamGone(text)
      );
      this.voice = new Voice(
         () -> AlSound.mic(this.chosenMic.isEmpty() ? this.micName : this.chosenMic),
         () -> AlSound.speaker(
            this.chosenSpeaker.isEmpty() ? (String)this.game.options.soundDevice().get() : this.chosenSpeaker, () -> this.volume * this.game.options.getFinalSoundSourceVolume(SoundSource.VOICE)
         ),
         this.game,
         data -> {
            if (this.recording) {
               this.app.recordVoice(data);
            } else if (this.testing) {
               this.game.execute(() -> this.voice.hear(data));
            } else {
               this.send(Bytes.VOICE, data);
            }
         },
         text -> this.app.input(phone -> phone.note(text))
      );
      this.app = new App(this, this.folder, relay, this.film, this.glass);
      this.loadKey();
      this.update();
      PayloadTypeRegistry.clientboundPlay().register(Bytes.STATE, Bytes.codec(Bytes.STATE));

      for (Type<Bytes> type : List.of(Bytes.APP, Bytes.VIDEO, Bytes.PHOTO, Bytes.TOKEN, Bytes.VOICE)) {
         PayloadTypeRegistry.clientboundPlay().register(type, Bytes.codec(type));
         PayloadTypeRegistry.serverboundPlay().register(type, Bytes.codec(type));
      }

      ClientPlayNetworking.registerGlobalReceiver(Bytes.STATE, (packet, context) -> {
         int state = this.home() && packet.data().length == 1 ? packet.data()[0] : -1;
         if (state == 2 || state == 3) {
            this.micAllowed = state == 2;
            this.testing &= !this.micAllowed;
            if (this.micAllowed) {
               this.voice.retry();
            }

            this.mic();
         }
      });
      this.receive(Bytes.APP, this.app::json);
      this.receive(Bytes.VIDEO, this.film::packet);
      this.receive(Bytes.PHOTO, this.app::photoPart);
      ClientPlayNetworking.registerGlobalReceiver(Bytes.VOICE, (packet, context) -> {
         if (this.home() && this.speaker) {
            this.voice.hear(packet.data());
         }
      });
      ClientPlayNetworking.registerGlobalReceiver(Bytes.TOKEN, (packet, context) -> {
         if (this.home() && !this.keyMade) {
            this.keyMade = true;
            this.makeKey(packet.data());
         }
      });
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> this.newVisit());
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> client.execute(this::newVisit));
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> {
         this.surface.close();
         this.webcam.quit();
         this.app.quit();
         this.shots.quit();
         this.voice.quit();
         Path fresh = this.fresh;
         // The player may have switched this off after the new version was here.
         if (fresh != null && this.app.get("update", "on").equals("on")) {
            try {
               Updater.later(ProcessHandle.current().pid(), this.jar(), fresh);
            } catch (IOException e) {
               LOG.warn("The new version of the phone could not be put in its place", e);
            }
         }
      });
      Category keys = Category.register(Identifier.fromNamespaceAndPath("akhuphone", "keys"));
      this.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.akhuphone.phone", 14, keys));
      this.side = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.akhuphone.side", 13, keys));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> this.tick());
      ScreenEvents.AFTER_INIT
         .register(
            (AfterInit)(client, screen, width, height) -> ScreenKeyboardEvents.afterKeyPress(screen)
               .register(
                  (AfterKeyPress)(on, event) -> {
                     if (this.key.matches(event)
                        && !(on.getFocused() instanceof EditBox)
                        && this.game.gui.screen() == on
                        && (on instanceof TitleScreen || on instanceof PauseScreen || on instanceof JoinMultiplayerScreen)) {
                        this.game.gui.setScreen(new PhoneScreen(this.app, this.glass, this.web, this.key, this.side, on));
                     }
                  }
               )
         );
   }

   private void receive(Type<Bytes> channel, Consumer<byte[]> to) {
      ClientPlayNetworking.registerGlobalReceiver(channel, (packet, context) -> {
         if (this.home()) {
            to.accept(packet.data());
         }
      });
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
   }

   private void tick() {
      if (this.web != null) {
         int[] page = this.glass.pageSize();
         if (page != null) {
            this.web.size(page[0], page[1]);
         }

         this.web.tick(this.app.surfing());
      }

      this.surface.tick(this.game);
      // Twice a second is enough for the weather.
      if (this.ticks++ % 10 == 0) {
         this.sky = this.lookUp();
      }

      if (!this.listening && this.game.getSoundManager() != null) {
         this.listening = true;
         this.game.getSoundManager().addListener(this::heard);
      }

      while (this.key.consumeClick()) {
         if (this.app.ringing()) {
            this.app.run(this.app::answer);
         }

         if (this.game.gui.screen() == null) {
            this.open();
         } else {
            this.sameKey();
         }
      }

      while (this.side.consumeClick()) {
         if (this.app.small()) {
            this.app.run(() -> this.app.set("side", this.app.get("side", "off").equals("on") ? "off" : "on"));
         }
      }

      this.webcam.slow(this.film.live());
      if (this.webcam.on() && !this.app.small() && !(this.game.gui.screen() instanceof PhoneScreen)) {
         this.webcam.stop();
      }
   }

   /** Another mod opened something with the same key. Without a word it would look as if the phone were broken. */
   private void sameKey() {
      for (KeyMapping other : this.game.options.keyMappings) {
         if (other != this.key && other.same(this.key) && this.game.player != null) {
            LOG.warn("The key of the phone is used by {} too", other.getName());
            this.game.player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
               "akhuphone.same_key", this.key.getTranslatedKeyMessage(), net.minecraft.network.chat.Component.translatable(other.getName())
            ));
            return;
         }
      }
   }

   private void mic() {
      this.voice.mic(this.recording || this.testing || this.micAllowed && !this.muted);
   }

   @Override
   public void open() {
      this.game.execute(() -> {
         if (this.game.gui.screen() == null) {
            this.game.gui.setScreen(new PhoneScreen(this.app, this.glass, this.web, this.key, this.side, null));
         }
      });
   }

   @Override
   public Path pictures() {
      return FabricLoader.getInstance().getGameDir().resolve("screenshots");
   }

   @Override
   public String name() {
      return this.game.getUser().getName();
   }

   @Override
   public Host.Sky sky() {
      return this.sky;
   }

   private Host.Sky lookUp() {
      ClientLevel level = this.game.level;
      if (level == null || this.game.player == null) {
         return null;
      }

      BlockPos at = this.game.player.blockPosition();
      String sky = "clear";
      if (!level.canHaveWeather()) {
         sky = "none";
      } else if (level.isThundering()) {
         sky = "storm";
      } else if (level.isRaining()) {
         sky = switch (level.getPrecipitationAt(at)) {
            case RAIN -> "rain";
            case SNOW -> "snow";
            case NONE -> "cloud";
         };
      }

      String place = level.getBiome(at).unwrapKey().map(key -> Component.translatable(key.identifier().toLanguageKey("biome")).getString()).orElse("");
      return new Host.Sky(level.getOverworldClockTime(), sky, place);
   }

   @Override
   public Host.MapView map() {
      return this.surface.view();
   }

   @Override
   public BufferedImage terrain(int x, int z, int step, int w, int h) {
      return this.surface.terrain(x, z, step, w, h);
   }

   @Override
   public String webState() {
      return this.web == null ? this.install : this.web.state();
   }

   @Override
   public boolean webFull() {
      return this.web != null && this.web.full();
   }

   @Override
   public String webAddress() {
      return this.web == null ? "" : this.web.address();
   }

   @Override
   public void web(String what, String url) {
      if (what.equals("install")) {
         this.installBrowser();
      } else if (this.web != null) {
         this.game.execute(() -> {
            switch (what) {
               case "open" -> this.web.open(url);
               case "load" -> this.web.load(url);
               case "back" -> this.web.back();
               case "reload" -> this.web.reload();
               default -> this.web.close();
            }
         });
      }
   }

   /** Fabric API comes first, because Rinku does not start without it. */
   private void installBrowser() {
      Path jar = this.jar();
      if (jar == null || this.install.startsWith("gets") || this.install.equals("restart")) {
         return;
      }

      if (!fits("fabricloader", ">=0.19.5")) {
         // The phone works with an older one, but with Rinku the game would not start.
         this.install = "loader";
         return;
      }

      boolean fabric = FabricLoader.getInstance().isModLoaded("fabric-api");
      if (fabric && !fits("fabric-api", ">=0.160.7")) {
         // With an older one Rinku would keep the game from starting, and two of them do not work either.
         this.install = "old";
         return;
      }

      this.install = "gets 0";
      Thread.ofPlatform().daemon().name("AkhuPhone browser mods").start(() -> {
         try {
            BrowserEngine.Engine engine = BrowserEngine.here();
            if (engine != null) {
               BrowserEngine.get(FabricLoader.getInstance().getGameDir(), engine, percent -> this.install = "gets " + percent);
            }

            BrowserMods.get(jar.getParent(), fabric ? List.of(BrowserMods.RINKU) : List.of(BrowserMods.FABRIC, BrowserMods.RINKU));
            this.install = "restart";
         } catch (IOException | RuntimeException e) {
            LOG.warn("The mods of the browser could not be installed", e);
            this.install = "offline";
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
         }
      });
   }

   @Override
   public void copy(String text) {
      this.game.execute(() -> this.game.keyboardHandler.setClipboard(text));
   }

   /** Allowlisted technical metadata only: no settings, relay addresses, logs, chats or world data. */
   @Override
   public String diagnostics() {
      com.google.gson.JsonObject result = new com.google.gson.JsonObject();
      result.addProperty("mod", this.version());
      result.addProperty("minecraft", version("minecraft"));
      com.google.gson.JsonArray mods = new com.google.gson.JsonArray();
      FabricLoader.getInstance().getAllMods().stream()
         .filter(m -> m.getMetadata().getId().matches("[a-z0-9_.-]{1,64}"))
         .map(m -> m.getMetadata().getId() + "@" + m.getMetadata().getVersion().getFriendlyString().replaceAll("[^a-zA-Z0-9.+_-]", "").substring(0,
            Math.min(48, m.getMetadata().getVersion().getFriendlyString().replaceAll("[^a-zA-Z0-9.+_-]", "").length())))
         .sorted().limit(128).forEach(mods::add);
      result.add("mods", mods);
      return result.toString();
   }

   @Override
   public void send(byte[] json) {
      this.send(Bytes.APP, json);
   }

   @Override
   public void sendPhoto(byte[] part) {
      this.send(Bytes.PHOTO, part);
   }

   @Override
   public void cam(Host.Cam to) {
      this.game.execute(() -> {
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
      this.game.execute(() -> {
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
      this.game.execute(() -> {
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
      this.game.execute(() -> this.voice.hear(packet));
   }

   @Override
   public void wide(boolean yes) {
      this.shots.wide(yes);
      this.webcam.wide(yes);
      this.glass.wide(yes);
   }

   @Override
   public void camera(double zoom, boolean smooth) {
      this.game.execute(() -> this.shots.settings(zoom, smooth));
   }

   @Override
   public void photo(Consumer<BufferedImage> to) {
      this.game.execute(() -> {
         if (this.webcam.on()) {
            to.accept(this.film.own());
         } else if (!this.shots.photo(to)) {
            to.accept(null);
         }
      });
   }

   @Override
   public void head(String id, BiConsumer<BufferedImage, Boolean> to) {
      this.game.execute(() -> to.accept(this.face(id), false));
      CompletableFuture.delayedExecutor(5L, TimeUnit.SECONDS, this.game).execute(() -> to.accept(this.face(id), true));
   }

   private BufferedImage face(String id) {
      try {
         PlayerInfo info = this.game.getConnection() == null ? null : this.game.getConnection().getPlayerInfo(UUID.fromString(id));
         if (info == null) {
            return null;
         } else {
            Identifier skin = info.getSkin().body().texturePath();
            if (this.game.getTextureManager().getTexture(skin) instanceof DynamicTexture own && own.getPixels() != null) {
               return face(own.getPixels());
            } else {
               BufferedImage var7;
               try (InputStream in = this.game.getResourceManager().open(skin)) {
                  NativeImage image = NativeImage.read(in);

                  try {
                     var7 = face(image);
                  } catch (Throwable var11) {
                     if (image != null) {
                        try {
                           image.close();
                        } catch (Throwable var10) {
                           var11.addSuppressed(var10);
                        }
                     }

                     throw var11;
                  }

                  if (image != null) {
                     image.close();
                  }
               }

               return var7;
            }
         }
      } catch (IllegalArgumentException | IllegalStateException | IOException var13) {
         LOG.debug("Head", var13);
         return null;
      }
   }

   private static BufferedImage face(NativeImage skin) {
      BufferedImage face = new BufferedImage(8, 8, 1);

      for (int y = 0; y < 8; y++) {
         for (int x = 0; x < 8; x++) {
            int hat = skin.getPixel(40 + x, 8 + y);
            face.setRGB(x, y, hat >>> 24 > 127 ? hat : skin.getPixel(8 + x, 8 + y));
         }
      }

      return face;
   }

   @Override
   public void mute(boolean on) {
      this.game.execute(() -> {
         this.muted = on;
         this.mic();
      });
   }

   @Override
   public List<String> speakers() {
      return AlSound.speakers();
   }

   @Override
   public void noise(App.Noise noise) {
      Identifier name = Identifier.tryParse(noise.name());
      if (name != null) {
         this.game.execute(() -> this.game.getSoundManager().play(new SimpleSoundInstance(
            name, SoundSource.VOICE, noise.loud(), noise.pitch(), net.minecraft.util.RandomSource.create(), false, 0,
            net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true
         )));
      }
   }

   /** Hears every sound the player hears and passes it on during a call. Sounds from the call itself are VOICE, so nothing goes in circles. */
   private void heard(net.minecraft.client.resources.sounds.SoundInstance sound, net.minecraft.client.sounds.WeighedSoundEvents set, float range) {
      SoundSource source = sound.getSource();
      if (this.app.carries() && !sound.isLooping() && source != SoundSource.VOICE && source != SoundSource.UI && source != SoundSource.MUSIC && source != SoundSource.MASTER) {
         double loud = Math.min(1.0F, sound.getVolume());
         if (!sound.isRelative() && this.game.player != null) {
            double far = Math.sqrt(this.game.player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()));
            loud *= 1.0 - far / Math.max(1.0F, range);
         }

         if (loud > 0.04) {
            this.app.noise(new App.Noise(sound.getIdentifier().toString(), (float)loud * 0.8F, sound.getPitch()));
         }
      }
   }

   @Override
   public void voice(boolean on, float loud, String microphone, String output) {
      this.volume = loud;
      this.game.execute(() -> {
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
   public List<String> microphones() {
      return AlSound.mics();
   }

   @Override
   public boolean inWorld() {
      return this.game.level != null;
   }

   @Override
   public boolean hasWebcam() {
      try {
         return !SdlCamera.list().isEmpty();
      } catch (RuntimeException | LinkageError | IOException var2) {
         LOG.debug("Camera list", var2);
         return false;
      }
   }

   @Override
   public void sound(String name) {
      this.game.execute(() -> {
         SoundManager var10000 = this.game.getSoundManager();

         var10000.play(switch (name) {
            case "send" -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT, 1.8F);
            case "shutter" -> SimpleSoundInstance.forUI(SoundEvents.SPYGLASS_USE, 1.4F);
            case "lock" -> SimpleSoundInstance.forUI(SoundEvents.COMPARATOR_CLICK, 1.6F);
            case "message" -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1.6F);
            case "eat" -> SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 1.2F, 0.35F);
            case "point" -> SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3F, 0.25F);
            case "win" -> SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.4F, 0.4F);
            case "crash" -> SimpleSoundInstance.forUI(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.18F);
            case "lose" -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F, 0.6F);
            case "hop" -> SimpleSoundInstance.forUI(SoundEvents.SLIME_JUMP_SMALL, 1.3F, 0.3F);
            case "spring" -> SimpleSoundInstance.forUI(SoundEvents.SLIME_JUMP, 1.7F, 0.5F);
            case "break" -> SimpleSoundInstance.forUI(SoundEvents.STONE_BREAK, 1.5F, 0.4F);
            case "land" -> SimpleSoundInstance.forUI(SoundEvents.STONE_PLACE, 1.4F, 0.35F);
            case "flap" -> SimpleSoundInstance.forUI(SoundEvents.PHANTOM_FLAP, 1.9F, 0.3F);
            default -> name.startsWith("ring:") ? ring(name.split(":")) : SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F);
         });
      });
   }

   /** A note of a ringing tone: "ring", the note block instrument, and how high it is, from 0 to 24 as in the game. */
   private static SimpleSoundInstance ring(String[] note) {
      net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> block = switch (note[1]) {
         case "chime" -> SoundEvents.NOTE_BLOCK_CHIME;
         case "harp" -> SoundEvents.NOTE_BLOCK_HARP;
         case "pling" -> SoundEvents.NOTE_BLOCK_PLING;
         case "bit" -> SoundEvents.NOTE_BLOCK_BIT;
         case "xylophone" -> SoundEvents.NOTE_BLOCK_XYLOPHONE;
         case "flute" -> SoundEvents.NOTE_BLOCK_FLUTE;
         case "banjo" -> SoundEvents.NOTE_BLOCK_BANJO;
         default -> SoundEvents.NOTE_BLOCK_BELL;
      };
      return SimpleSoundInstance.forUI(block.value(), (float)Math.pow(2.0, (Integer.parseInt(note[2]) - 12) / 12.0), 0.9F);
   }

   @Override
   public boolean home() {
      ServerData server = this.game.getCurrentServer();
      return server != null && this.servers.contains(address(server.ip));
   }

   static String address(String text) {
      String clean = text.strip().toLowerCase(Locale.ROOT);
      return clean.contains(":") ? clean : clean + ":25565";
   }

   private void send(Type<Bytes> channel, byte[] data) {
      if (this.home() && ClientPlayNetworking.canSend(channel)) {
         ClientPlayNetworking.send(new Bytes(channel, data));
      }
   }

   public static void world(RenderTarget screen) {
      if (mod != null && mod.shots != null) {
         mod.shots.frame(screen);
      }
   }

   public static void beforeFrame(DeltaTracker time) {
      if (mod != null && mod.shots != null) {
         if (mod.game.gui.screen() instanceof PhoneScreen phone) {
            phone.look();
         }

         mod.shots.before(time);
      }
   }

   /** While the phone is open it is alone on the screen: the game does not draw the own hand or what it holds. */
   public static boolean handBusy() {
      return mod != null && mod.app != null && mod.app.shown();
   }

   /** How the player with this number holds a phone: 0 not at all, 1 looking at it, 2 for a selfie, 3 in the own selfie picture. */
   public static int holds(int entity) {
      if (mod == null || mod.app == null || mod.game.level == null) {
         return 0;
      } else if (mod.game.player != null && mod.game.player.getId() == entity) {
         return Shots.selfie ? 3 : mod.app.holding();
      } else {
         net.minecraft.world.entity.Entity who = mod.home() ? mod.game.level.getEntity(entity) : null;
         return who == null ? 0 : mod.app.holds(who.getUUID());
      }
   }

   private void sway() {
      if (this.game.player == null) {
         this.glass.moves(false, 0.0, false);
      } else {
         double speed = this.game.player.onGround() ? this.game.player.getDeltaMovement().horizontalDistance() / 0.13 : 0.0;
         this.glass.moves(true, Math.min(1.3, speed), this.game.gui.screen() instanceof PhoneScreen phone && phone.walking());
      }
   }

   public static void drawSign(GuiGraphicsExtractor g) {
      if (mod != null && mod.app != null) {
         mod.sway();
         mod.glass.draw(g, mod.app.shown(), mod.app.small(), mod.app.get("side", "off").equals("on"), mod.app.get("place", "middle"));
         mod.glass
            .marks(g, mod.webcam.on() || mod.webcam.open(), mod.voice.open() && !mod.app.shown(), mod.webcam.preview(), mod.app.shown() || mod.app.small());
      }
   }

   static String chosen(String saved, String builtIn) {
      String own = saved.strip();
      return own.isEmpty() || WRITTEN_BY_OLD_MODS.contains(own) ? builtIn : own;
   }

   private URI settings() {
      Properties all = new Properties();
      all.setProperty("addresses", "");
      all.setProperty("relay", "");
      all.setProperty("camera", "");
      all.setProperty("microphone", "");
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
                  out, "addresses: the only addresses that may use webcam and microphone. addresses, relay: empty = the ones built into the mod. camera, microphone: a part of the name, empty = the normal one."
               );
            }
         }
      } catch (IllegalArgumentException | IOException var11) {
         LOG.warn("The settings cannot be read", var11);
      }

      this.servers = Arrays.stream(chosen(all.getProperty("addresses"), ADDRESSES).split(",")).map(AkhuPhoneMod::address).toList();
      this.cameraName = all.getProperty("camera").strip();
      this.micName = all.getProperty("microphone").strip();

      try {
         return URI.create(chosen(all.getProperty("relay"), RELAY));
      } catch (IllegalArgumentException var6) {
         LOG.warn("The relay address is wrong", var6);
         return URI.create(RELAY);
      }
   }

   private Path keyFile() {
      return this.folder.resolve(this.game.getUser().getProfileId() + ".key");
   }

   private void loadKey() {
      try {
         if (Files.exists(this.keyFile())) {
            this.app.use(new Secret(Files.readAllBytes(this.keyFile())));
         }
      } catch (GeneralSecurityException | IOException var2) {
         LOG.warn("The phone key cannot be read. Join the server for a new one", var2);
      }
   }

   private void makeKey(byte[] server) {
      try {
         KeyPair mine = Secret.pair();
         Secret secret = new Secret(Secret.agree(mine, server));
         ClientPlayNetworking.send(new Bytes(Bytes.TOKEN, mine.getPublic().getEncoded()));
         this.app.use(secret);
         Files.write(this.keyFile(), secret.token);
      } catch (GeneralSecurityException | IOException var4) {
         LOG.warn("No phone key", var4);
      }
   }
}
