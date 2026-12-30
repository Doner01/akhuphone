package uz.akhu.phone.mod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;

record Bytes(Type<Bytes> type, byte[] data) implements CustomPacketPayload {
   /** As much as the game itself lets a server send in one packet. A longer list would be cut and nobody could read it. */
   static final int LONGEST = 1048576;
   static final Type<Bytes> APP = channel("app");
   static final Type<Bytes> VIDEO = channel("video");
   static final Type<Bytes> PHOTO = channel("photo");
   static final Type<Bytes> STATE = channel("state");
   static final Type<Bytes> TOKEN = channel("token");
   static final Type<Bytes> VOICE = channel("voice");

   private static Type<Bytes> channel(String name) {
      return new Type(Identifier.fromNamespaceAndPath("akhuphone", name));
   }

   static StreamCodec<RegistryFriendlyByteBuf, Bytes> codec(Type<Bytes> type) {
      return StreamCodec.of((buf, packet) -> buf.writeBytes(packet.data), buf -> {
         byte[] data = new byte[Math.min(buf.readableBytes(), LONGEST)];
         buf.readBytes(data);
         buf.skipBytes(buf.readableBytes());
         return new Bytes(type, data);
      });
   }
}
