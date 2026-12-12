package dev.fakehorizon;

import dev.fakehorizon.mixin.ClientCommonPacketListenerInvoker;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.BrandPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Method;

/**
 * The Horizon handshake, spoken from inside the configuration phase.
 *
 * <p>What a real Horizon client does, and what this reproduces:</p>
 * <ol>
 *   <li>The server sends {@code minecraft:brand = "horizon"} first in configuration.</li>
 *   <li>The client sends its own brand {@code horizon}, then a Query on
 *       {@code horizon:payloads}: {@code [0, 1]} (tag Query, raw transport revision 1),
 *       then {@code horizon:mod_list} with no shared mods: {@code [0]}.</li>
 *   <li>The server answers the Query with an Offer (a manifest of its declarations).</li>
 *   <li>The client answers the server's Query with its own Offer: {@code [1, 1, 0]}
 *       (tag Offer, revision 1, zero declarations). The server freezes the
 *       negotiation on that Offer; without it, {@code finish_without_offer()}
 *       fails with "Horizon raw protocol: missing response on horizon:payloads".</li>
 * </ol>
 *
 * <p>The server's own engine declarations are optional, so an empty manifest is a
 * valid intersection for an unmodded server. A server that requires both-side
 * mods still refuses through its real mod-list and manifest gates.</p>
 */
public final class HorizonHandshake {
    private static final ResourceLocation PAYLOADS_ID =
            ResourceLocation.fromNamespaceAndPath("horizon", "payloads");
    private static final ResourceLocation MOD_LIST_ID =
            ResourceLocation.fromNamespaceAndPath("horizon", "mod_list");

    public static final CustomPacketPayload.Type<RawPayload> PAYLOADS_S2C =
            new CustomPacketPayload.Type<>(PAYLOADS_ID);
    public static final CustomPacketPayload.Type<RawPayload> PAYLOADS_C2S =
            new CustomPacketPayload.Type<>(PAYLOADS_ID);
    public static final CustomPacketPayload.Type<RawPayload> MOD_LIST_C2S =
            new CustomPacketPayload.Type<>(MOD_LIST_ID);

    /** Control::Query: tag 0 (query) + global raw transport revision 1. */
    private static final byte[] QUERY = {0x00, 0x01};
    /** Control::Offer with no declarations: tag 1, revision 1, VarInt count 0. */
    private static final byte[] EMPTY_OFFER = {0x01, 0x01, 0x00};
    /** horizon:mod_list of a client with no both-side mods: VarInt count 0. */
    private static final byte[] EMPTY_MOD_LIST = {0x00};

    private static boolean announced;
    private static boolean offered;

    private HorizonHandshake() {
    }

    /** Called once from the client initializer, before any connection exists. */
    public static void register() {
        configurationS2C().register(PAYLOADS_S2C, RawPayload.codec(PAYLOADS_S2C));
        configurationC2S().register(PAYLOADS_C2S, RawPayload.codec(PAYLOADS_C2S));
        configurationC2S().register(MOD_LIST_C2S, RawPayload.codec(MOD_LIST_C2S));

        ClientConfigurationNetworking.registerGlobalReceiver(PAYLOADS_S2C,
                (payload, context) -> onServerPayload(payload.data()));
        ClientConfigurationConnectionEvents.INIT.register((handler, client) -> {
            announced = false;
            offered = false;
        });
    }

    /**
     * Fabric named these factories differently across the 1.21 line
     * ({@code configurationS2C}) and 26.x ({@code clientboundConfiguration}).
     * Resolve whichever this API has.
     */
    @SuppressWarnings("unchecked")
    private static PayloadTypeRegistry<FriendlyByteBuf> registry(String... names) {
        for (String name : names) {
            try {
                Method method = PayloadTypeRegistry.class.getMethod(name);
                return (PayloadTypeRegistry<FriendlyByteBuf>) method.invoke(null);
            } catch (ReflectiveOperationException ignored) {
                // try the next spelling
            }
        }
        throw new IllegalStateException("No configuration payload registry on this Fabric API");
    }

    private static PayloadTypeRegistry<FriendlyByteBuf> configurationS2C() {
        return registry("clientboundConfiguration", "configurationS2C");
    }

    private static PayloadTypeRegistry<FriendlyByteBuf> configurationC2S() {
        return registry("serverboundConfiguration", "configurationC2S");
    }

    /** Called from the mixin before vanilla handles a configuration payload. */
    public static void onPayload(ClientCommonPacketListenerImpl listener,
                                 ClientboundCustomPayloadPacket packet) {
        if (!(listener instanceof ClientConfigurationPacketListenerImpl)) {
            return;
        }
        if (packet.payload() instanceof BrandPayload brand
                && "horizon".equalsIgnoreCase(brand.brand())) {
            announce(listener);
        }
    }

    private static void announce(ClientCommonPacketListenerImpl listener) {
        if (announced) {
            return;
        }
        announced = true;
        // The brand is a vanilla payload; send it as-is, through the listener.
        ((ClientCommonPacketListenerInvoker) listener)
                .fakehorizon$send(new ServerboundCustomPayloadPacket(new BrandPayload("horizon")));
        ClientConfigurationNetworking.send(new RawPayload(PAYLOADS_C2S, QUERY));
        ClientConfigurationNetworking.send(new RawPayload(MOD_LIST_C2S, EMPTY_MOD_LIST));
        FakeHorizonClient.LOGGER.info("[FakeHorizon] Horizon server found: brand, query and mod list sent");
    }

    private static void onServerPayload(byte[] data) {
        if (offered || !isQuery(data)) {
            return;
        }
        offered = true;
        ClientConfigurationNetworking.send(new RawPayload(PAYLOADS_C2S, EMPTY_OFFER));
        FakeHorizonClient.LOGGER.info("[FakeHorizon] answered horizon:payloads Query with an Offer");
    }

    /** A Query is exactly the two-byte mark; anything else is the server's Offer. */
    private static boolean isQuery(byte[] data) {
        return data != null
                && data.length == 2
                && data[0] == 0x00
                && data[1] == 0x01;
    }
}
