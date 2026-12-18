package maxim.training.client.mixin;

import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fullbright: the light map is built as if night vision were active. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapExtractorMixin {
	@Inject(method = "extract", at = @At("TAIL"))
	private void maximtraining$fullbright(LightmapRenderState renderState, float partialTicks, CallbackInfo ci) {
		float strength = GraphicsMods.Fullbright.strength();
		if (renderState.needsUpdate && strength > renderState.nightVisionEffectIntensity) {
			renderState.nightVisionEffectIntensity = strength;
		}
	}
}
