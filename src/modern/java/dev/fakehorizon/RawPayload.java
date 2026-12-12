package dev.fakehorizon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Opaque bytes on one registered channel.
 *
 * <p>26.3's {@code DiscardedPayload} keeps only the channel id and throws the body
 * away, so a channel whose bytes matter has to be registered with a codec of its
 * own. Fabric's payload registry then reads and writes the body with this codec.</p>
 */
public record RawPayload(Type<RawPayload> type, byte[] data) implements CustomPacketPayload {
    public static StreamCodec<FriendlyByteBuf, RawPayload> codec(Type<RawPayload> type) {
        return StreamCodec.ofMember(
                (payload, buffer) -> buffer.writeBytes(payload.data()),
                buffer -> {
                    byte[] bytes = new byte[buffer.readableBytes()];
                    buffer.readBytes(bytes);
                    return new RawPayload(type, bytes);
                });
    }
}
