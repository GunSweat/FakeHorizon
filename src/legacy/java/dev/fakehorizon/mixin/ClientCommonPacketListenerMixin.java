package dev.fakehorizon.mixin;

import dev.fakehorizon.FakeHorizonClient;
import dev.fakehorizon.HorizonHandshake;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Watches every custom payload both configuration and play receive. */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {
    @Inject(method = "handleCustomPayload", at = @At("HEAD"))
    private void fakehorizon$onCustomPayload(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        try {
            HorizonHandshake.onPayload((ClientCommonPacketListenerImpl) (Object) this, packet);
        } catch (Throwable error) {
            // A handshake mistake must never take the connection down on its own.
            FakeHorizonClient.LOGGER.warn("[FakeHorizon] handshake step failed", error);
        }
    }
}
