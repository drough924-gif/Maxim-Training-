package maxim.training.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import maxim.training.client.mods.list.NameTagsMod;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The name tag mod: size, box opacity and text shadow of the names above players and mobs. */
@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionMixin {
	@WrapOperation(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V"))
	private void maximtraining$size(PoseStack poseStack, float x, float y, float z, Operation<Void> original) {
		float k = NameTagsMod.scale();
		original.call(poseStack, x * k, y * k, z * k);
	}

	@ModifyExpressionValue(
		method = "submitNameTag",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;getBackgroundOpacity(F)F")
	)
	private float maximtraining$background(float opacity) {
		return NameTagsMod.background(opacity);
	}

	@ModifyReturnValue(method = "nameTag", at = @At("RETURN"))
	private static TextFeatureRenderer.Submit maximtraining$shadow(TextFeatureRenderer.Submit submit) {
		return NameTagsMod.shadow(submit);
	}
}
