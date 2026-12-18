package maxim.training.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import maxim.training.client.mods.list.FreelookMod;
import maxim.training.client.mods.list.ZoomMod;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom narrows the field of view; freelook points the camera its own way instead of where the player looks. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void maximtraining$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		float factor = ZoomMod.factor();
		if (factor != 1.0F) {
			cir.setReturnValue(cir.getReturnValueF() / factor);
		}
	}

	/** The first two calls set the camera to the entity's view (riding a minecart, or not); later ones mirror it. */
	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 0))
	private void maximtraining$freelookCart(Camera camera, float yRot, float xRot, Operation<Void> original) {
		maximtraining$rotate(camera, yRot, xRot, original);
	}

	@WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
	private void maximtraining$freelook(Camera camera, float yRot, float xRot, Operation<Void> original) {
		maximtraining$rotate(camera, yRot, xRot, original);
	}

	private static void maximtraining$rotate(Camera camera, float yRot, float xRot, Operation<Void> original) {
		if (FreelookMod.active()) {
			original.call(camera, FreelookMod.yaw(), FreelookMod.pitch());
		} else {
			original.call(camera, yRot, xRot);
		}
	}
}
