package uz.akhu.phone;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class WebcamChannel implements PluginMessageListener {
   static final String CAM = "akhuphone:cam";
   static final String STATE = "akhuphone:state";
   private static final int BIGGEST = 12288;
   private final PhonePlugin plugin;
   private final Map<UUID, Calls.Call> told = new HashMap<>();

   WebcamChannel(PhonePlugin var1) {
      this.plugin = var1;
      var1.getServer().getMessenger().registerOutgoingPluginChannel(var1, "akhuphone:state");
      var1.getServer().getMessenger().registerIncomingPluginChannel(var1, "akhuphone:cam", this);
   }

   private Calls.Call call(Player var1) {
      Calls.Call var2 = this.plugin.calls().of(var1.getUniqueId());
      return var2 != null && var2.on() && var2.mine(var1.getUniqueId()).camera && !var2.mine(var1.getUniqueId()).selfie && this.plugin.ready(var1)
         ? var2
         : null;
   }

   void tick() {
      for (Player var2 : Bukkit.getOnlinePlayers()) {
         UUID var3 = var2.getUniqueId();
         Calls.Call var4 = this.told.get(var3);
         Calls.Call var5 = var2.getListeningPluginChannels().contains("akhuphone:state") && !this.plugin.app().has(var3) ? this.call(var2) : null;
         if (var5 != var4) {
            if (var4 != null) {
               var2.sendPluginMessage(this.plugin, "akhuphone:state", new byte[]{0});
               this.told.remove(var3);
            }

            if (var5 != null) {
               var2.sendPluginMessage(this.plugin, "akhuphone:state", new byte[]{1});
               this.told.put(var3, var5);
            }
         }
      }
   }

   void quit(UUID var1) {
      this.told.remove(var1);
   }

   public void onPluginMessageReceived(String var1, Player var2, byte[] var3) {
      Calls.Call var4 = this.call(var2);
      if (var1.equals("akhuphone:cam") && var4 != null && this.told.get(var2.getUniqueId()) == var4) {
         Calls.Side var5 = var4.mine(var2.getUniqueId());
         long var6 = System.currentTimeMillis();
         if (var3.length == 0) {
            var5.webcam = 0L;
            var5.picture = null;
         } else if (var3.length <= 12288 && !var5.decoding && var5.pictures.take()) {
            long var8 = Math.max(var6, var5.webcam + 1L);
            var5.webcam = var8;
            var5.decoding = true;
            this.plugin.draw(() -> {
               int[] var7;
               try {
                  var7 = read(var3);
               } finally {
                  var5.decoding = false;
               }

               if (var7 != null) {
                  this.plugin.main(() -> {
                     if (var5.webcam == var8 && this.call(var2) == var4) {
                        var5.picture = var7;
                        this.plugin.refresh(var4.caller.id);
                        this.plugin.refresh(var4.called.id);
                     }
                  });
               }
            });
         }
      }
   }

   static int[] read(byte[] var0) {
      if (var0.length >= 4 && var0.length <= 12288 && var0[0] == -1 && var0[1] == -40) {
         ImageReader var1 = ImageIO.getImageReadersByFormatName("jpeg").next();

         Object var16;
         try (MemoryCacheImageInputStream var2 = new MemoryCacheImageInputStream(new ByteArrayInputStream(var0))) {
            var1.setInput(var2, true, true);
            if (var1.getWidth(0) == 72 && var1.getHeight(0) == 122) {
               BufferedImage var15 = var1.read(0);
               int[] var4 = var15.getRGB(0, 0, 72, 122, null, 0, 72);

               for (int var5 = 0; var5 < var4.length; var5++) {
                  var4[var5] &= 16777215;
               }

               return Canvas.dither(var4, 72);
            }

            var16 = null;
         } catch (RuntimeException | IOException var13) {
            return null;
         } finally {
            var1.dispose();
         }

         return (int[])var16;
      } else {
         return null;
      }
   }
}
