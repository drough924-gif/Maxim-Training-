package maxim.training.client.mixin;

import maxim.training.client.data.NetMeter;
import maxim.training.client.mods.list.TotemPopMod;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reads a few packets for the mod's meters and counters; the game keeps handling them as before. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Inject(method = "handlePongResponse", at = @At("HEAD"))
	private void maximtraining$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
		NetMeter.onPong(packet.time());
	}

	/** Runs on the main thread only: the first call on the network thread leaves before this point. */
	@Inject(
		method = "handleEntityEvent",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/game/ClientboundEntityEventPacket;getEntity(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"
		)
	)
	private void maximtraining$entityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		ClientPacketListener self = (ClientPacketListener) (Object) this;
		Entity entity = packet.getEntity(self.getLevel());
		if (entity == null) {
			return;
		}
		if (packet.getEventId() == EntityEvent.PROTECTED_FROM_DEATH) {
			TotemPopMod.onPop(entity);
		} else if (packet.getEventId() == EntityEvent.DEATH) {
			TotemPopMod.onDeath(entity);
		}
	}
}
