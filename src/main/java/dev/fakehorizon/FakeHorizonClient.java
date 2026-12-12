package dev.fakehorizon;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FakeHorizon: lets a Fabric client answer the Horizon client handshake.
 *
 * <p>A Horizon server with {@code horizon-clients-only = true} first reads
 * {@code minecraft:brand}. Since the payload negotiation it also requires a
 * marked response on {@code horizon:payloads}, so a spoofed brand alone is
 * refused with "Horizon raw protocol: missing response on horizon:payloads".</p>
 */
public final class FakeHorizonClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("fakehorizon");

    @Override
    public void onInitializeClient() {
        HorizonHandshake.register();
        LOGGER.info("[FakeHorizon] loaded: brand + horizon:payloads negotiation enabled");
    }
}
