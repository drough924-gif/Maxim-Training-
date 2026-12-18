package maxim.training.client.mixin;

import maxim.training.client.mods.list.CameraMods;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the mod "Sichtfeld" decide how sprinting, speed, flying and the bow change the field of view. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
	private void maximtraining$fov(boolean firstPerson, float effectScale, CallbackInfoReturnable<Float> cir) {
		Float modifier = CameraMods.Fov.modifier((AbstractClientPlayer) (Object) this, firstPerson, effectScale);
		if (modifier != null) {
			cir.setReturnValue(modifier);
		}
	}
}
