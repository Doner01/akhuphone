package uz.akhu.phone;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MapLocationsTest {
   @Test void onlyMutualUnblockedOptedInFriendsMayReadLocation() {
      UUID a = UUID.randomUUID(), b = UUID.randomUUID();
      assertTrue(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(),Set.of(),false));
      assertFalse(MapLocations.allowed(a,b,Set.of(),Set.of(a),Set.of(),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(),Set.of(),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(b),Set.of(),true));
      assertFalse(MapLocations.allowed(a,b,Set.of(b),Set.of(a),Set.of(),Set.of(a),true));
   }
}
