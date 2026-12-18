package maxim.training.client.mixin;

import maxim.training.client.mods.list.HitboxMod;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the hitbox mod's lines while the game collects its per-frame debug lines (the gizmo collector is active here). */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
	@Inject(method = "emitGizmos", at = @At("TAIL"))
	private void maximtraining$hitboxes(Frustum frustum, double camX, double camY, double camZ, float partialTicks, CallbackInfo ci) {
		HitboxMod.emit(frustum, partialTicks);
	}
}
