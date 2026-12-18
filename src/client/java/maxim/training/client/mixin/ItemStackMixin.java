package maxim.training.client.mixin;

import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Potions shimmer like enchanted items while the mod "Glänzende Tränke" is on (only drawing asks for this). */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "hasFoil", at = @At("RETURN"), cancellable = true)
	private void maximtraining$shinyPots(CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && GraphicsMods.ShinyPots.shiny((ItemStack) (Object) this)) {
			cir.setReturnValue(true);
		}
	}
}
