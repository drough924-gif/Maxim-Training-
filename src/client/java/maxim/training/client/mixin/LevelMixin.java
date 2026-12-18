package maxim.training.client.mixin;

import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "Wetter": only the client's level reports the chosen weather; the singleplayer server level is left alone. */
@Mixin(Level.class)
public abstract class LevelMixin {
	@Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
	private void maximtraining$rain(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientLevel) {
			cir.setReturnValue(GraphicsMods.Weather.rain(cir.getReturnValueF()));
		}
	}

	@Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true)
	private void maximtraining$thunder(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientLevel) {
			cir.setReturnValue(GraphicsMods.Weather.thunder(cir.getReturnValueF()));
		}
	}
}
