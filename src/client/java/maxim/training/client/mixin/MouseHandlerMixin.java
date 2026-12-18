package maxim.training.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import maxim.training.client.mods.list.FreelookMod;
import maxim.training.client.mods.list.ZoomMod;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mouse turning for freelook and zoom, and the wheel for the zoom strength. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void maximtraining$turn(LocalPlayer player, double xo, double yo, Operation<Void> original) {
		if (FreelookMod.active()) {
			FreelookMod.turn(xo, yo);
			return;
		}
		double factor = ZoomMod.mouseFactor();
		original.call(player, xo * factor, yo * factor);
	}

	@Inject(
		method = "onScroll",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;"),
		cancellable = true
	)
	private void maximtraining$zoomWheel(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		if (ZoomMod.scroll(yoffset)) {
			ci.cancel();
		}
	}
}
