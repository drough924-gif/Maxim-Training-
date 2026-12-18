package maxim.training.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import maxim.training.client.mods.Cps;
import maxim.training.client.train.Sessions;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Key and mouse presses in game reach {@code KeyMapping.click} straight from the input callback,
 * so this is where reaction times are measured to the millisecond (ticks are 50 ms apart).
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
	@Inject(method = "click", at = @At("HEAD"))
	private static void maximtraining$onClick(InputConstants.Key key, CallbackInfo ci) {
		Sessions.onKeyClick(key, System.nanoTime());
		Cps.onKeyClick(key);
	}
}
