package maxim.training.client.mixin;

import maxim.training.client.mods.list.TntTimerMod;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the TNT countdown in the name tag of lit TNT; the game then draws it like any name tag. */
@Mixin(TntRenderer.class)
public abstract class TntRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/item/PrimedTnt;Lnet/minecraft/client/renderer/entity/state/TntRenderState;F)V",
		at = @At("TAIL")
	)
	private void maximtraining$fuseTag(PrimedTnt entity, TntRenderState state, float partialTicks, CallbackInfo ci) {
		Component label = TntTimerMod.label(state.fuseRemainingInTicks, false, state.distanceToCameraSq);
		if (label != null) {
			state.nameTag = label;
			if (state.nameTagAttachment == null) {
				state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks));
			}
		}
	}
}
