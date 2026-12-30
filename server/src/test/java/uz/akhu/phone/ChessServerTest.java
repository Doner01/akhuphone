package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChessServerTest {
   @TempDir Path folder;
   final UUID a = new UUID(1, 1), b = new UUID(2, 2), c = new UUID(3, 3);
   PhonePlugin plugin;
   Store store;
   ChessServer server;
   long revision;

   @BeforeEach void start() throws Exception {
      plugin = mock(PhonePlugin.class);
      store = new Store(folder.resolve("legacy"), Logger.getAnonymousLogger());
      when(plugin.store()).thenReturn(store);
      store.person(a).name = "Ann"; store.person(b).name = "Bob"; store.person(c).name = "Cat";
      store.person(a).friends.add(b); store.person(b).friends.add(a);
      server = new ChessServer(plugin, folder);
   }
   @AfterEach void stop() { store.close(); }

   JsonObject request(UUID me, UUID who, String action, String move, long rev) {
      JsonObject req = new JsonObject();
      req.addProperty("chat", who.toString()); req.addProperty("action", action);
      req.addProperty("revision", rev);
      req.addProperty("from", move.length() >= 4 ? move.substring(0, 2) : "");
      req.addProperty("to", move.length() >= 4 ? move.substring(2, 4) : "");
      req.addProperty("promotion", move.length() == 5 ? move.substring(4) : "");
      return server.request(me, req);
   }
   JsonObject act(UUID me, String action, String move) {
      JsonObject answer = request(me, me.equals(a) ? b : a, action, move, revision);
      assertFalse(answer.has("error"), answer::toString);
      JsonObject board = answer.getAsJsonObject("chess");
      revision = board.get("revision").getAsLong(); return board;
   }
   void playing() { act(a, "invite", ""); act(b, "accept", ""); }
   String state() { return act(a, "view", "").get("state").getAsString(); }
   Path file() throws Exception { try (var files = Files.list(folder.resolve("chess"))) { return files.filter(p -> p.toString().endsWith(".json")).findFirst().orElseThrow(); } }

   long wins(UUID who) {
      JsonObject state = new Leaders(plugin, folder).list(who, "chess");
      return state.has("own") ? state.getAsJsonObject("own").get("score").getAsLong() : 0;
   }
   @Test void onlyRealWinsCountOnceNotDrawsOrAlreadyEndedGames() {
      playing();
      act(a, "move", "f2f3"); act(b, "move", "e7e5"); act(a, "move", "g2g4"); act(b, "move", "d8h4");
      assertEquals(1, wins(b)); assertEquals(0, wins(a));
      act(a, "view", ""); act(b, "view", "");
      assertTrue(request(a, b, "resign", "", revision).has("error"));
      server = new ChessServer(plugin, folder);
      act(b, "view", ""); assertEquals(1, wins(b));
      act(a, "invite", ""); act(b, "accept", ""); act(a, "offer", ""); act(b, "draw", "");
      assertEquals(1, wins(b)); assertEquals(0, wins(a));
      act(a, "invite", ""); act(b, "accept", ""); act(b, "resign", "");
      assertEquals(1, wins(a)); assertEquals(1, wins(b));
   }

   @Test void mutualFriendsOnlyAndBothBlockListsApplyEvenAfterAnInvite() {
      assertTrue(request(c, a, "invite", "", 0).has("error"));
      store.person(b).friends.clear();
      assertTrue(request(a, b, "invite", "", 0).has("error"));
      store.person(b).friends.add(a);
      act(a, "invite", "");
      assertTrue(request(a, b, "accept", "", revision).has("error"));
      store.person(b).blocked.add(a);
      assertTrue(request(a, b, "view", "", revision).has("error"));
      assertTrue(request(b, a, "accept", "", revision).has("error"));
      store.person(b).blocked.clear(); store.person(a).blocked.add(b);
      assertTrue(request(b, a, "invite", "", revision).has("error"));
   }

   @Test void authoritativeTurnLegalMovesRevisionAndRestart() throws Exception {
      playing();
      assertTrue(request(b, a, "move", "e7e5", revision).has("error"));
      assertTrue(request(a, b, "move", "e2e5", revision).has("error"));
      JsonObject first = act(a, "move", "e2e4");
      assertTrue(request(a, b, "move", "d2d4", revision - 1).has("error"));
      server = new ChessServer(plugin, folder); // no online Player or client state required
      assertEquals(first.get("board"), act(b, "view", "").get("board"));
      assertEquals(b.toString(), act(a, "view", "").get("turn").getAsString());
      act(b, "move", "e7e5");
      assertEquals("playing", state());
      act(a, "resign", "");
      server = new ChessServer(plugin, folder);
      assertEquals("black-wins-resign", state());
      long endedRevision = revision;
      act(b, "invite", "");
      assertTrue(request(a, b, "resign", "", endedRevision).has("error"));
   }

   @Test void checkmateResignationAndDrawAgreementAreFinal() {
      playing();
      act(a, "move", "f2f3"); act(b, "move", "e7e5"); act(a, "move", "g2g4");
      assertEquals("black-wins-mate", act(b, "move", "d8h4").get("state").getAsString());
      assertTrue(request(a, b, "move", "a2a3", revision).has("error"));
      act(a, "invite", ""); act(b, "accept", "");
      act(a, "offer", ""); act(a, "move", "e2e4");
      assertEquals("draw-agreed", act(b, "draw", "").get("state").getAsString());
   }

   @Test void repetitionPersistsAllowsClaimAndFivefoldIsAutomatic() {
      playing();
      for (int i = 0; i < 2; i++) cycle();
      assertTrue(act(a, "view", "").get("claim").getAsBoolean());
      server = new ChessServer(plugin, folder);
      assertEquals("draw-claimed", act(a, "claim", "").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      for (int i = 0; i < 4; i++) cycle();
      assertEquals("draw-fivefold", state());
   }
   @Test void drawMayBeClaimedWithAnIntendedLegalMoveAndInvitesSurviveReconnect() throws Exception {
      act(a, "invite", "");
      server = new ChessServer(plugin, folder);
      assertEquals(1, server.invitations(b).size());
      assertTrue(server.invitations(a).isEmpty());
      act(b, "accept", "");
      cycle();
      act(a, "move", "g1f3"); act(b, "move", "g8f6"); act(a, "move", "f3g1");
      assertEquals("draw-claimed", act(b, "claim", "f6g8").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      replacePosition("7k/8/8/8/8/8/8/KR6 w - - 99 1");
      assertEquals("draw-claimed", act(a, "claim", "b1b2").get("state").getAsString());
   }
   void cycle() { act(a, "move", "g1f3"); act(b, "move", "g8f6"); act(a, "move", "f3g1"); act(b, "move", "f6g8"); }

   void replacePosition(String fen) throws Exception {
      Path file = file();
      ChessServer.Game game = new Gson().fromJson(Files.readString(file), ChessServer.Game.class);
      game.position = ChessPositionTest.fen(fen); game.history.clear(); game.history.add(game.position.key());
      Files.writeString(file, new Gson().toJson(game));
   }
   @Test void fiftyAndSeventyFiveMoveRulesMaterialAndStalemate() throws Exception {
      playing();
      replacePosition("7k/8/8/8/8/8/8/KR6 w - - 99 1");
      act(a, "move", "b1b2");
      assertTrue(act(b, "view", "").get("claim").getAsBoolean());
      assertEquals("draw-claimed", act(b, "claim", "").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      replacePosition("7k/8/8/8/8/8/8/KR6 w - - 149 1");
      assertEquals("draw-75", act(a, "move", "b1b2").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      replacePosition("7k/8/8/8/8/8/8/KB6 w - - 0 1");
      assertEquals("draw-material", act(a, "move", "b1c2").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      replacePosition("7k/8/5KQ1/8/8/8/8/8 w - - 0 1");
      assertEquals("draw-stalemate", act(a, "move", "g6f7").get("state").getAsString());
   }

   @Test void damageNeverOverwritesSavedGamesAndLegacyDataIsUntouched() throws Exception {
      Path legacy = folder.resolve("legacy/old-photo.jpg");
      Files.writeString(legacy, "legacy data");
      playing();
      Path file = file();
      Files.writeString(file, "{damaged");
      assertTrue(request(a, b, "invite", "", revision).has("error"));
      assertEquals("{damaged", Files.readString(file));
      assertEquals("legacy data", Files.readString(legacy));
   }

   @Test void givingUpAgainstALoneKingIsADraw() throws Exception {
      playing();
      replacePosition("7k/8/8/8/8/8/8/KR6 w - - 0 1");
      assertEquals("draw-material", act(a, "resign", "").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      replacePosition("7k/8/8/8/8/8/8/KR6 w - - 0 1");
      assertEquals("white-wins-resign", act(b, "resign", "").get("state").getAsString());
      act(a, "invite", ""); act(b, "accept", "");
      assertEquals("black-wins-resign", act(a, "resign", "").get("state").getAsString());
   }

   @Test void onlyTheOtherPlayerCanTurnDownADrawOffer() {
      playing();
      assertTrue(request(b, a, "reject", "", revision).has("error"), "nothing was offered");
      act(a, "offer", "");
      assertTrue(request(a, b, "reject", "", revision).has("error"), "an offer cannot be taken back");
      assertEquals("", act(b, "reject", "").get("offer").getAsString());
      act(a, "offer", "");
      assertEquals("draw-agreed", act(b, "draw", "").get("state").getAsString());
   }
}
