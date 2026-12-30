package uz.akhu.phone.mod;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.Unpooled;
import java.util.Random;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

class BytesTest {
   @Test void aLongAnswerIsNotCut() {
      byte[] data = new byte[300000];
      new Random(1L).nextBytes(data);
      RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
      Bytes.codec(Bytes.APP).encode(buf, new Bytes(Bytes.APP, data));
      assertArrayEquals(data, Bytes.codec(Bytes.APP).decode(buf).data());
      assertEquals(0, buf.readableBytes());
   }
}
