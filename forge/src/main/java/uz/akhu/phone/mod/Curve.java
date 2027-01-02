package uz.akhu.phone.mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;

/** What Java 8 lacks for the key of the phone: X25519 (RFC 7748), used once for each new key. */
final class Curve {
   private static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19L));
   private static final BigInteger A24 = BigInteger.valueOf(121665L);
   /** What stands before the 32 bytes of a public key in X.509. */
   private static final byte[] HEAD = {0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x6e, 0x03, 0x21, 0x00};
   private final byte[] secret = new byte[32];

   Curve() {
      new SecureRandom().nextBytes(this.secret);
   }

   /** The public key as it is sent to the server. */
   byte[] open() {
      byte[] nine = new byte[32];
      nine[0] = 9;
      byte[] out = Arrays.copyOf(HEAD, 44);
      System.arraycopy(times(this.secret, nine), 0, out, 12, 32);
      return out;
   }

   /** The same as Secret.agree. */
   byte[] agree(byte[] server) throws GeneralSecurityException {
      if (server.length != 44 || !Arrays.equals(Arrays.copyOf(server, 12), HEAD)) {
         throw new GeneralSecurityException("Not an X25519 key");
      }

      byte[] shared = times(this.secret, Arrays.copyOfRange(server, 12, 44));
      if (Arrays.equals(shared, new byte[32])) {
         throw new GeneralSecurityException("A weak key");
      }

      MessageDigest hash = MessageDigest.getInstance("SHA-256");
      hash.update("akhuphone".getBytes(StandardCharsets.UTF_8));
      hash.update(shared);
      hash.update(server);
      return hash.digest(this.open());
   }

   private static BigInteger number(byte[] little) {
      byte[] big = new byte[32];
      for (int i = 0; i < 32; i++) {
         big[i] = little[31 - i];
      }

      return new BigInteger(1, big);
   }

   static byte[] times(byte[] secret, byte[] point) {
      byte[] k = secret.clone();
      k[0] &= (byte)248;
      k[31] = (byte)(k[31] & 127 | 64);
      byte[] u = point.clone();
      u[31] &= 127;
      BigInteger x1 = number(u).mod(P);
      BigInteger x2 = BigInteger.ONE;
      BigInteger z2 = BigInteger.ZERO;
      BigInteger x3 = x1;
      BigInteger z3 = BigInteger.ONE;
      for (int t = 254; t >= 0; t--) {
         boolean bit = (k[t >> 3] >> (t & 7) & 1) == 1;
         BigInteger a = bit ? x3 : x2;
         BigInteger b = bit ? z3 : z2;
         BigInteger c = bit ? x2 : x3;
         BigInteger d = bit ? z2 : z3;
         BigInteger plus = a.add(b);
         BigInteger minus = a.subtract(b);
         BigInteger aa = plus.multiply(plus).mod(P);
         BigInteger bb = minus.multiply(minus).mod(P);
         BigInteger e = aa.subtract(bb);
         BigInteger da = c.subtract(d).multiply(plus).mod(P);
         BigInteger cb = c.add(d).multiply(minus).mod(P);
         BigInteger sum = da.add(cb);
         BigInteger less = da.subtract(cb);
         BigInteger x5 = sum.multiply(sum).mod(P);
         BigInteger z5 = x1.multiply(less.multiply(less).mod(P)).mod(P);
         BigInteger x4 = aa.multiply(bb).mod(P);
         BigInteger z4 = e.multiply(aa.add(A24.multiply(e))).mod(P);
         x2 = bit ? x5 : x4;
         z2 = bit ? z5 : z4;
         x3 = bit ? x4 : x5;
         z3 = bit ? z4 : z5;
      }

      byte[] big = x2.multiply(z2.modPow(P.subtract(BigInteger.valueOf(2L)), P)).mod(P).toByteArray();
      byte[] little = new byte[32];
      for (int i = 0; i < 32 && i < big.length; i++) {
         little[i] = big[big.length - 1 - i];
      }

      return little;
   }

   /** The Java 8u51 of the usual launcher allows only 128 bit keys, and the phone uses 256. */
   static void allowLongKeys() {
      try {
         if (Cipher.getMaxAllowedKeyLength("AES") < 256) {
            Field limited = Class.forName("javax.crypto.JceSecurity").getDeclaredField("isRestricted");
            limited.setAccessible(true);
            if (Modifier.isFinal(limited.getModifiers())) {
               Field modifiers = Field.class.getDeclaredField("modifiers");
               modifiers.setAccessible(true);
               modifiers.setInt(limited, limited.getModifiers() & ~Modifier.FINAL);
            }

            limited.set(null, false);
         }
      } catch (ReflectiveOperationException | GeneralSecurityException | RuntimeException e) {
         AkhuPhoneMod.LOG.warn("This Java allows no long keys. The chats need a newer Java 8", e);
      }
   }
}
