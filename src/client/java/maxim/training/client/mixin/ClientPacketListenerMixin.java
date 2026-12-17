package maxim.training.client.mixin;

import maxim.training.client.data.NetMeter;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the server's ping answers to the live ping meter; the game keeps handling them as before. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handlePongResponse", at = @At("HEAD"))
	private void maximtraining$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
		NetMeter.onPong(packet.time());
	}
}
