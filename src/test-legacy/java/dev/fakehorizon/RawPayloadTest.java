package dev.fakehorizon;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The bytes the Horizon negotiation codec must see, checked without a game running. */
class RawPayloadTest {
    private static final CustomPacketPayload.Type<RawPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("horizon", "payloads"));

    @Test
    void anEmptyOfferIsExactlyThreeBytes() {
        assertArrayEquals(new byte[]{0x01, 0x01, 0x00}, encode(new byte[]{0x01, 0x01, 0x00}));
    }

    @Test
    void aQueryIsExactlyTwoBytes() {
        assertArrayEquals(new byte[]{0x00, 0x01}, encode(new byte[]{0x00, 0x01}));
    }

    @Test
    void anEmptyModListIsOneByte() {
        assertArrayEquals(new byte[]{0x00}, encode(new byte[]{0x00}));
    }

    @Test
    void decodeReadsTheWholeBodyBack() {
        byte[] body = {0x01, 0x01, 0x00};
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(body));
        RawPayload decoded = RawPayload.codec(TYPE).decode(buffer);
        assertArrayEquals(body, decoded.data());
        assertEquals(TYPE, decoded.type());
        assertEquals(0, buffer.readableBytes());
    }

    private static byte[] encode(byte[] body) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        RawPayload.codec(TYPE).encode(buffer, new RawPayload(TYPE, body));
        byte[] written = new byte[buffer.readableBytes()];
        buffer.readBytes(written);
        return written;
    }
}
