package maxim.training.client.mixin;

import maxim.training.client.mods.list.TntTimerMod;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.entity.state.MinecartTntRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The TNT countdown for lit TNT minecarts (cart PvP). */
@Mixin(TntMinecartRenderer.class)
public abstract class TntMinecartRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/minecart/MinecartTNT;Lnet/minecraft/client/renderer/entity/state/MinecartTntRenderState;F)V",
		at = @At("TAIL")
	)
	private void maximtraining$fuseTag(MinecartTNT entity, MinecartTntRenderState state, float partialTicks, CallbackInfo ci) {
		Component label = TntTimerMod.label(state.fuseRemainingInTicks, true, state.distanceToCameraSq);
		if (label != null) {
			state.nameTag = label;
			if (state.nameTagAttachment == null) {
				state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
			}
		}
	}
}
