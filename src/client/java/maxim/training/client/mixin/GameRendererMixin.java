package maxim.training.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** "Kamera-Wackeln": scales the screen tilt when you take damage (the vanilla option is multiplied, not replaced). */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@ModifyExpressionValue(
		method = "bobHurt",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D")
	)
	private double maximtraining$hurtTilt(double strength) {
		return strength * GraphicsMods.HurtCam.factor();
	}
}
