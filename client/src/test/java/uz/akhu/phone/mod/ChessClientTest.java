package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class ChessClientTest {
   @Test void pollingIsBoundedActionsCarryRevisionAndOnlyServerChangesBoard() {
      List<JsonObject> requests = new ArrayList<>();
      List<Consumer<JsonObject>> callbacks = new ArrayList<>();
      ChessClient client = new ChessClient((request, answer) -> { requests.add(request); callbacks.add(answer); });
      assertEquals("{}", client.view("friend"));
      for (int i = 0; i < 500; i++) client.view("friend");
      assertEquals(1, requests.size());
      callbacks.getFirst().accept(JsonParser.parseString("{'chess':{'state':'playing','revision':7,'board':'server-only'}}").getAsJsonObject());
      client.send("friend", "move", "e2", "e4", "");
      assertEquals(7, requests.getLast().get("revision").getAsInt());
      assertEquals("e2", requests.getLast().get("from").getAsString());
      assertTrue(client.view("friend").contains("server-only"));
      client.send("friend", "resign", "", "", "");
      assertEquals(2, requests.size(), "no duplicate action while a reply is pending");
      callbacks.getLast().accept(JsonParser.parseString("{'chess':{'state':'playing','revision':8,'board':'new-server-board'}}").getAsJsonObject());
      assertTrue(client.view("friend").contains("new-server-board"));
   }

   @Test void lateReplyAfterServerChangeCannotRestoreOldGame() {
      List<Consumer<JsonObject>> callbacks = new ArrayList<>();
      ChessClient client = new ChessClient((request, answer) -> callbacks.add(answer));
      client.view("friend"); client.reset();
      callbacks.getFirst().accept(JsonParser.parseString("{'chess':{'revision':100}}").getAsJsonObject());
      assertEquals("{}", client.view("friend"));
   }

   @Test void clickDuringRefreshIsNotLostAndLateViewsCannotRollBackNewMoves() {
      List<JsonObject> requests = new ArrayList<>();
      List<Consumer<JsonObject>> callbacks = new ArrayList<>();
      ChessClient client = new ChessClient((request, answer) -> { requests.add(request); callbacks.add(answer); });
      client.view("friend");
      callbacks.getFirst().accept(JsonParser.parseString("{'chess':{'revision':7}}").getAsJsonObject());
      client.invalidate("friend"); client.view("friend");
      client.send("friend", "move", "e2", "e4", "");
      assertEquals(3, requests.size(), "a background refresh must not swallow a move click");
      callbacks.get(2).accept(JsonParser.parseString("{'chess':{'revision':8}}").getAsJsonObject());
      callbacks.get(1).accept(JsonParser.parseString("{'chess':{'revision':7}}").getAsJsonObject());
      assertEquals(8, JsonParser.parseString(client.view("friend")).getAsJsonObject().get("revision").getAsInt());
   }

   @Test void aGameThatCannotBeReadIsAskedForLessAndLessOften() {
      long[] now = {1_000_000L};
      List<JsonObject> requests = new ArrayList<>();
      String[] answer = {"{'error':'Chess could not be loaded or saved.'}"};
      ChessClient client = new ChessClient((request, back) -> { requests.add(request); back.accept(JsonParser.parseString(answer[0]).getAsJsonObject()); }, () -> now[0]);
      for (int i = 0; i < 500; i++) client.view("friend");
      assertEquals(1, requests.size(), "an error is no reason to ask in every picture");
      for (int i = 0; i < 60 * 20; i++) { now[0] += 50; client.view("friend"); }
      assertTrue(requests.size() <= 6, "asked " + requests.size() + " times in a minute");
      requests.clear();
      client.send("friend", "move", "e2", "e4", "");
      for (int i = 0; i < 500; i++) client.view("friend");
      assertEquals(List.of("move", "view"), requests.stream().map(r -> r.get("action").getAsString()).toList(), "a move that failed looks once at the board");
      now[0] += 30000; requests.clear(); answer[0] = "{'chess':{'revision':3}}";
      client.view("friend"); now[0] += 1500; client.view("friend");
      assertEquals(2, requests.size(), "it works again: as often as before");
   }
}
