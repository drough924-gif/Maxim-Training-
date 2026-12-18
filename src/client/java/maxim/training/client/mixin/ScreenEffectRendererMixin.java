package maxim.training.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Weniger Feuer": the burning overlay sits lower and is more see-through, or is left out. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	@Unique
	private static boolean maximtraining$moved;

	@Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
	private static void maximtraining$fireStart(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		maximtraining$moved = false;
		if (GraphicsMods.LowFire.hidden()) {
			ci.cancel();
		} else if (GraphicsMods.LowFire.active()) {
			// the pose is copied when the fire is submitted, so this push and the pop below stay local
			poseStack.pushPose();
			poseStack.translate(0.0F, -GraphicsMods.LowFire.drop(), 0.0F);
			maximtraining$moved = true;
		}
	}

	@Inject(method = "submitFire", at = @At("TAIL"))
	private static void maximtraining$fireEnd(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
		if (maximtraining$moved) {
			maximtraining$moved = false;
			poseStack.popPose();
		}
	}

	@ModifyArg(
		method = "buildFireQuad",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;buildSpriteQuad(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;FFFFFI)V"
		),
		index = 8
	)
	private static int maximtraining$fireColor(int color) {
		return GraphicsMods.LowFire.color(color);
	}
}
