package dev.fakehorizon.mixin;

import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes {@code ClientCommonPacketListenerImpl.send(Packet)} to the handshake code. */
@Mixin(ClientCommonPacketListenerImpl.class)
public interface ClientCommonPacketListenerInvoker {
    @Invoker("send")
    void fakehorizon$send(Packet<?> packet);
}
