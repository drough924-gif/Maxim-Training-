package maxim.training.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import maxim.training.client.mods.list.CrosshairMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Swaps the vanilla crosshair sprite for the crosshair mod. Only the first sprite in the method is the crosshair; the
 * attack cooldown indicator under it keeps drawing as before.
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@WrapOperation(
		method = "extractCrosshair",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
			ordinal = 0
		)
	)
	private void maximtraining$crosshair(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y, int width, int height,
		Operation<Void> original) {
		if (!CrosshairMod.draw(graphics)) {
			original.call(graphics, pipeline, sprite, x, y, width, height);
		}
	}
}
