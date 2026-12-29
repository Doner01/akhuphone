package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

class CallsTest {
   private final UUID ann = new UUID(1L, 1L);
   private final UUID bob = new UUID(2L, 2L);
   private final PhonePlugin plugin = mock(PhonePlugin.class);
   private final AppChannel app = mock(AppChannel.class);
   private MockedStatic<Bukkit> bukkit;
   private Player annPlayer;
   private Player bobPlayer;
   private Store store;
   private Calls calls;

   @BeforeEach
   void start(@TempDir Path folder) throws Exception {
      this.store = new Store(folder, Logger.getAnonymousLogger());
      this.annPlayer = this.player(this.ann, "Ann");
      this.bobPlayer = this.player(this.bob, "Bob");
      this.bukkit = mockStatic(Bukkit.class);
      this.bukkit.when(() -> Bukkit.getPlayer(this.ann)).thenReturn(this.annPlayer);
      this.bukkit.when(() -> Bukkit.getPlayer(this.bob)).thenReturn(this.bobPlayer);
      when(this.plugin.store()).thenReturn(this.store);
      when(this.plugin.app()).thenReturn(this.app);
      when(this.plugin.isEnabled()).thenReturn(true);
      when(this.plugin.ready(any())).thenReturn(true);
      when(this.plugin.voice(any())).thenReturn(true);
      Phone phone = mock(Phone.class);
      when(this.plugin.phone(any(Player.class))).thenReturn(phone);
      when(this.app.has(any())).thenReturn(true);
      this.calls = new Calls(this.plugin);
   }

   private Player player(UUID id, String name) {
      Player player = mock(Player.class);
      when(player.getUniqueId()).thenReturn(id);
      when(player.getName()).thenReturn(name);
      when(player.canSee(any(Player.class))).thenReturn(true);
      this.store.person(id).name = name;
      return player;
   }

   @AfterEach
   void stop() {
      this.bukkit.close();
      this.store.close();
   }

   @Test
   void muteWhileRingingOpensNoMicrophone() {
      this.calls.start(this.annPlayer, this.bob, false);
      Calls.Call call = this.calls.of(this.ann);
      this.calls.mute(call, call.mine(this.ann));
      assertFalse(this.calls.hearing.containsKey(this.bob), "Bob did not answer, so his microphone must stay closed");
   }

   @Test
   void answeringOpensOnlyMicrophonesThatAreNotMuted() {
      this.calls.start(this.annPlayer, this.bob, false);
      Calls.Call call = this.calls.of(this.ann);
      this.calls.mute(call, call.mine(this.ann));
      call.talked = 0; // answered
      this.calls.tick();
      call.talked = 19;
      this.calls.tick();
      assertEquals(this.ann, this.calls.hearing.get(this.bob));
      assertFalse(this.calls.hearing.containsKey(this.ann));
      this.calls.mute(call, call.mine(this.ann));
      assertEquals(this.bob, this.calls.hearing.get(this.ann));
   }

   @Test
   void missedCallShowsUpRightAway() {
      this.calls.start(this.annPlayer, this.bob, false);
      this.calls.end(this.ann, "No answer");
      verify(this.app).message(eq(this.bobPlayer), eq(this.ann), argThat(line -> line.text().equals("Missed call")));
      assertEquals(1, this.store.unread(this.bob, this.ann));
   }

   @Test
   void declinedCallIsNotMissed() {
      this.calls.start(this.annPlayer, this.bob, false);
      this.calls.end(this.bob, "Declined");
      assertEquals("Declined call", this.store.chat(this.ann, this.bob).getLast().text());
      assertEquals(0, this.store.unread(this.bob, this.ann));
   }
}
