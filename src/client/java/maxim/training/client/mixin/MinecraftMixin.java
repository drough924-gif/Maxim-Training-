package maxim.training.client.mixin;

import maxim.training.client.train.Sessions;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While an aim session runs, clicks shoot targets instead of breaking blocks or hitting things. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void maximtraining$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (Sessions.blocksAttack()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void maximtraining$continueAttack(boolean down, CallbackInfo ci) {
		if (Sessions.blocksAttack()) {
			ci.cancel();
		}
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void maximtraining$startUseItem(CallbackInfo ci) {
		if (Sessions.blocksAttack()) {
			ci.cancel();
		}
	}
}
