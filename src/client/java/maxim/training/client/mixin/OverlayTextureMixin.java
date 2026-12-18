package maxim.training.client.mixin;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import maxim.training.client.mods.list.HitColorMod;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hands out the hit colour texture instead of Minecraft's red one while the mod "Treffer-Farbe" is on. */
@Mixin(OverlayTexture.class)
public abstract class OverlayTextureMixin {
	@Inject(method = "getTextureView", at = @At("RETURN"), cancellable = true)
	private void maximtraining$hitColor(CallbackInfoReturnable<GpuTextureView> cir) {
		GpuTextureView view = HitColorMod.view();
		if (view != null) {
			cir.setReturnValue(view);
		}
	}
}
