package maxim.training.client.mixin;

import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "Uhrzeit": the client's world clocks report the chosen time of day; the sky and light follow them. */
@Mixin(ClientClockManager.ClientClockInstance.class)
public abstract class ClientClockInstanceMixin {
	@Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
	private void maximtraining$time(CallbackInfoReturnable<Long> cir) {
		if (GraphicsMods.TimeChanger.active()) {
			cir.setReturnValue(GraphicsMods.TimeChanger.apply(cir.getReturnValueJ()));
		}
	}

	@Inject(method = "partialTick", at = @At("RETURN"), cancellable = true)
	private void maximtraining$still(CallbackInfoReturnable<Float> cir) {
		if (GraphicsMods.TimeChanger.active()) {
			cir.setReturnValue(0.0F);
		}
	}
}
