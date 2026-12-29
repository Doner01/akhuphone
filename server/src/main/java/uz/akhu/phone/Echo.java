package uz.akhu.phone;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

final class Echo {
   static void to(AppChannel var0, UUID var1, UUID var2, Store.Message var3) {
      Player var4 = Bukkit.getPlayer(var1);
      if (var4 != null) {
         var0.message(var4, var2, var3);
      }
   }
}
