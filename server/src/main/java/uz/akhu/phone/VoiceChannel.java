package uz.akhu.phone;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

final class VoiceChannel implements PluginMessageListener {
   static final String VOICE = "akhuphone:voice";
   private static final int BIGGEST = 500;
   private static final byte SPEAK = 2;
   private static final byte SILENT = 3;
   private final PhonePlugin plugin;
   private final Set<UUID> able = ConcurrentHashMap.newKeySet();
   private final Set<UUID> speaking = new HashSet<>();
   private final Map<UUID, Limit> limits = new HashMap<>();

   VoiceChannel(PhonePlugin var1) {
      this.plugin = var1;
      var1.getServer().getMessenger().registerOutgoingPluginChannel(var1, "akhuphone:voice");
      var1.getServer().getMessenger().registerIncomingPluginChannel(var1, "akhuphone:voice", this);
   }

   boolean has(UUID var1) {
      return this.able.contains(var1);
   }

   void tick() {
      for (Player var2 : Bukkit.getOnlinePlayers()) {
         UUID var3 = var2.getUniqueId();
         Set var4 = var2.getListeningPluginChannels();
         boolean var5 = var4.contains("akhuphone:voice") && var4.contains("akhuphone:state");
         if (var5 ? this.able.add(var3) : this.able.remove(var3)) {
            this.plugin.refresh(var3);
         }

         boolean var6 = var5 && this.plugin.calls().hearing.containsKey(var3);
         if (var6 ? this.speaking.add(var3) : this.speaking.remove(var3)) {
            var2.sendPluginMessage(this.plugin, "akhuphone:state", new byte[]{(byte)(var6 ? 2 : 3)});
         }
      }
   }

   void quit(UUID var1) {
      this.able.remove(var1);
      this.speaking.remove(var1);
      this.limits.remove(var1);
   }

   public void onPluginMessageReceived(String var1, Player var2, byte[] var3) {
      UUID var4 = this.plugin.calls().hearing.get(var2.getUniqueId());
      if (var4 != null && var3.length != 0 && var3.length <= 500 && this.limits.computeIfAbsent(var2.getUniqueId(), var0 -> new Limit(30.0, 55.0)).take()) {
         Player var5 = Bukkit.getPlayer(var4);
         if (var5 != null && this.has(var4)) {
            var5.sendPluginMessage(this.plugin, "akhuphone:voice", var3);
         }
      }
   }
}
