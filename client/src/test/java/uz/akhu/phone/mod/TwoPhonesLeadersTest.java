package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.*;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import uz.akhu.phone.TwoPhoneServer;

class TwoPhonesLeadersTest extends TwoPhones {
   JsonObject list(Phone p, String game) throws Exception {
      String text = p.get(() -> p.app.leaders(game));
      return JsonParser.parseString(text.isEmpty() ? "{}" : text).getAsJsonObject();
   }
   @Test void savedPcRecordsUploadAfterHelloAndTwoPhonesSeeNewRecordsAndRestart() throws Exception {
      openBoth();
      ann.act(a -> a.set("best2.snake", "72"));
      ann.act(App::visit);
      until("saved PC record", () -> list(ann, "snake").has("own"));
      assertEquals(72, list(ann, "snake").getAsJsonObject("own").get("score").getAsInt());
      bob.act(a -> a.leaderScore("snake", 80));
      until("Bobs record", () -> list(bob, "snake").has("own"));
      assertEquals(80, list(bob, "snake").getAsJsonArray("leaders").get(0).getAsJsonObject().get("score").getAsInt());
      text(ann, bob, "scores do not break chat");
      server.close();
      server = new TwoPhoneServer(Files.createDirectories(folder.resolve("server")));
      server.join(ann.id, ann.name, (kind, data) -> { if (kind.equals(TwoPhoneServer.APP)) ann.app.json(data); });
      server.join(bob.id, bob.name, (kind, data) -> { if (kind.equals(TwoPhoneServer.APP)) bob.app.json(data); });
      ann.act(App::visit); bob.act(App::visit);
      until("server records survive", () -> {
         JsonObject state = list(ann, "snake");
         return state.has("leaders") && state.getAsJsonArray("leaders").size() == 2;
      });
      assertEquals(2, list(ann, "snake").getAsJsonObject("own").get("place").getAsInt());
      assertTrue(server.errors().isEmpty(), server.errors().toString());
   }
   @Test void leadersAreUnavailableAwayFromTheOwnServer() throws Exception {
      openBoth();
      ann.home = false;
      until("left server", () -> ann.get(() -> !ann.app.atHome()));
      assertEquals("This works on AKHU SMP only.", ann.get(() -> ann.app.leaderProblem()));
      assertEquals("", ann.get(() -> ann.app.leaders("snake")));
      ann.act(a -> a.leaderScore("snake", 99));
   }
}
