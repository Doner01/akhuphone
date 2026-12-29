package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class BlockTest {
   private final UUID ann = new UUID(1L, 1L);
   private final UUID bob = new UUID(2L, 2L);

   private static void set(PhonePlugin plugin, String name, Object value) throws Exception {
      Field field = PhonePlugin.class.getDeclaredField(name);
      field.setAccessible(true);
      field.set(plugin, value);
   }

   @Test
   void blockStopsMessagesAndCallsUntilUnblocked(@TempDir Path folder) throws Exception {
      Store store = new Store(folder, Logger.getAnonymousLogger());
      store.person(this.ann).name = "Ann";
      store.person(this.bob).name = "Bob";
      store.save(this.bob);
      PhonePlugin plugin = mock(PhonePlugin.class, CALLS_REAL_METHODS);
      AppChannel app = mock(AppChannel.class);
      Calls calls = new Calls(plugin);
      set(plugin, "store", store);
      set(plugin, "app", app);
      set(plugin, "calls", calls);
      set(plugin, "friends", new Friends(plugin));
      doReturn(true).when(plugin).ready(any());
      doNothing().when(plugin).say(any(), anyString());
      doNothing().when(plugin).note(any(), anyString());
      Player annPlayer = mock(Player.class);
      when(annPlayer.getUniqueId()).thenReturn(this.ann);
      Player bobPlayer = mock(Player.class);
      when(bobPlayer.getUniqueId()).thenReturn(this.bob);
      when(bobPlayer.canSee(any(Player.class))).thenReturn(true);
      when(app.has(any())).thenReturn(true);

      try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
         bukkit.when(() -> Bukkit.getPlayer(this.ann)).thenReturn(annPlayer);
         bukkit.when(() -> Bukkit.getPlayer(this.bob)).thenReturn(null);
         Command command = mock(Command.class);
         plugin.onCommand(annPlayer, command, "phone", new String[]{"block", "bob"});
         assertEquals(List.of("Bob"), plugin.onTabComplete(annPlayer, command, "phone", new String[]{"unblock", ""}));

         assertNotNull(plugin.send(this.bob, "Bob", this.ann, 't', "hi"));
         assertNotNull(plugin.send(this.ann, "Ann", this.bob, 't', "hi"));
         assertNull(plugin.send(this.bob, "Bob", Store.ALL, 't', "hi all"));
         assertTrue(store.chat(this.ann, this.bob).isEmpty());
         calls.start(bobPlayer, this.ann, false);
         assertNull(calls.of(this.ann));
         verify(plugin).note(bobPlayer, "Ann does not take calls or messages from you.");

         store.close();
         Store again = new Store(folder, Logger.getAnonymousLogger());
         assertTrue(again.person(this.ann).blocked.contains(this.bob), "blocks survive a restart");
         set(plugin, "store", again);
         plugin.onCommand(annPlayer, command, "phone", new String[]{"unblock", "Bob"});
         assertNull(plugin.refusal(this.bob, this.ann));
         again.close();
      }
   }
}
