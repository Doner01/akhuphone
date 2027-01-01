package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.security.KeyPair;
import org.junit.jupiter.api.Test;

class CurveTest {
   /** The server uses the X25519 of Java itself, so both must come to the same key. */
   @Test
   void sameKeyAsJava() throws Exception {
      for (int i = 0; i < 50; i++) {
         Curve mine = new Curve();
         KeyPair server = Secret.pair();
         byte[] open = server.getPublic().getEncoded();
         javax.crypto.KeyAgreement agreement = javax.crypto.KeyAgreement.getInstance("X25519");
         agreement.init(server.getPrivate());
         agreement.doPhase(java.security.KeyFactory.getInstance("X25519").generatePublic(new java.security.spec.X509EncodedKeySpec(mine.open())), true);
         java.security.MessageDigest hash = java.security.MessageDigest.getInstance("SHA-256");
         hash.update("akhuphone".getBytes("UTF-8"));
         hash.update(agreement.generateSecret());
         hash.update(open);
         assertArrayEquals(hash.digest(mine.open()), mine.agree(open));
      }
   }
}
