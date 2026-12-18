package de.maxim.pvplegend.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import de.maxim.pvplegend.client.trainer.Trainers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets the aim trainers take clicks at the exact moment (the view at click time decides the hit) and keeps them from
 * breaking blocks or hitting entities meanwhile. Also reports hotbar keys bound to mouse buttons.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private boolean mouseGrabbed;

	@Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
	private void pvplegend$trainerClick(long handle, MouseButtonInfo info, int action, CallbackInfo ci) {
		if (!Trainers.running() || handle != this.minecraft.getWindow().handle() || !this.mouseGrabbed
				|| this.minecraft.gui.screen() != null || this.minecraft.gui.overlay() != null) {
			return;
		}
		boolean pressed = action == 1;
		InputConstants.Key key = InputConstants.Type.MOUSE.getOrCreate(info.button());
		if (pressed) {
			KeyMapping[] slots = this.minecraft.options.keyHotbarSlots;
			for (int slot = 0; slot < slots.length; slot++) {
				if (slots[slot].matches(key)) {
					Trainers.onHotbarKey(slot);
					break;
				}
			}
		}
		boolean attack = this.minecraft.options.keyAttack.matches(key);
		boolean use = this.minecraft.options.keyUse.matches(key);
		if ((attack || use) && Trainers.onClick(attack, pressed)) {
			ci.cancel();
		}
	}
}
