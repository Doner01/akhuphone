package uz.akhu.phone.mod;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

final class Secret {
   private static final SecureRandom RANDOM = new SecureRandom();
   static final int ID = 16;
   private static final int IV = 12;
   final byte[] token;
   private final byte[] id;
   private final SecretKeySpec out;
   private final SecretKeySpec in;

   Secret(byte[] token) throws GeneralSecurityException {
      if (token.length != 32) {
         throw new GeneralSecurityException("A key has 32 bytes");
      } else {
         this.token = token;
         this.id = Arrays.copyOf(derive(token, "id"), 16);
         this.out = new SecretKeySpec(derive(token, "to server"), "AES");
         this.in = new SecretKeySpec(derive(token, "to phone"), "AES");
      }
   }

   private static byte[] derive(byte[] token, String use) throws GeneralSecurityException {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(token, "HmacSHA256"));
      return mac.doFinal(use.getBytes(StandardCharsets.UTF_8));
   }

   static KeyPair pair() throws GeneralSecurityException {
      return KeyPairGenerator.getInstance("X25519").generateKeyPair();
   }

   static byte[] agree(KeyPair mine, byte[] server) throws GeneralSecurityException {
      KeyAgreement agreement = KeyAgreement.getInstance("X25519");
      agreement.init(mine.getPrivate());
      agreement.doPhase(KeyFactory.getInstance("X25519").generatePublic(new X509EncodedKeySpec(server)), true);
      MessageDigest hash = MessageDigest.getInstance("SHA-256");
      hash.update("akhuphone".getBytes(StandardCharsets.UTF_8));
      hash.update(agreement.generateSecret());
      hash.update(server);
      return hash.digest(mine.getPublic().getEncoded());
   }

   byte[] lock(long number, String json) throws GeneralSecurityException {
      byte[] iv = new byte[12];
      RANDOM.nextBytes(iv);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(1, this.out, new GCMParameterSpec(128, iv));
      cipher.updateAAD(this.id);
      byte[] text = json.getBytes(StandardCharsets.UTF_8);
      byte[] locked = cipher.doFinal(ByteBuffer.allocate(8 + text.length).putLong(number).put(text).array());
      return ByteBuffer.allocate(28 + locked.length).put(this.id).put(iv).put(locked).array();
   }

   String unlock(long number, byte[] answer) throws GeneralSecurityException {
      if (answer.length < 36) {
         throw new GeneralSecurityException("Too short");
      } else {
         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(2, this.in, new GCMParameterSpec(128, answer, 0, 12));
         cipher.updateAAD(this.id);
         ByteBuffer plain = ByteBuffer.wrap(cipher.doFinal(answer, 12, answer.length - 12));
         if (plain.getLong() != number) {
            throw new GeneralSecurityException("An answer to another request");
         } else {
            return StandardCharsets.UTF_8.decode(plain).toString();
         }
      }
   }
}
