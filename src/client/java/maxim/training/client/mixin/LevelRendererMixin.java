package maxim.training.client.mixin;

import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** "Block-Umrandung": colour and line width of the outline around the targeted block. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@ModifyVariable(method = "submitHitOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int maximtraining$outlineColor(int color) {
		return GraphicsMods.BlockOutline.color(color);
	}

	@ModifyVariable(method = "submitHitOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float maximtraining$outlineWidth(float width) {
		return GraphicsMods.BlockOutline.width(width);
	}
}
