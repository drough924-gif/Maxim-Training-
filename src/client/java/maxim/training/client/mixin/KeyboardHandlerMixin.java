package maxim.training.client.mixin;

import maxim.training.client.train.Sessions;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks key repeats (a held key) while the key event is handled, so a held hotbar key never
 * counts as a second press.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("HEAD"))
	private void maximtraining$beginKey(long handle, int action, KeyEvent event, CallbackInfo ci) {
		Sessions.keyRepeat = event.repeat();
	}

	@Inject(method = "keyPress", at = @At("RETURN"))
	private void maximtraining$endKey(long handle, int action, KeyEvent event, CallbackInfo ci) {
		Sessions.keyRepeat = false;
	}
}
