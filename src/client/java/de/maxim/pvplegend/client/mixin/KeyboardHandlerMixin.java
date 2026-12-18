package de.maxim.pvplegend.client.mixin;

import de.maxim.pvplegend.client.trainer.Trainers;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reports hotbar key presses the moment they happen, so reaction times are not rounded to game ticks. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "keyPress", at = @At("HEAD"))
	private void pvplegend$hotbarKey(long handle, int action, KeyEvent event, CallbackInfo ci) {
		if (action != 1 || !Trainers.running() || this.minecraft.gui.screen() != null || handle != this.minecraft.getWindow().handle()) {
			return;
		}
		KeyMapping[] slots = this.minecraft.options.keyHotbarSlots;
		for (int slot = 0; slot < slots.length; slot++) {
			if (slots[slot].matches(event)) {
				Trainers.onHotbarKey(slot);
				return;
			}
		}
	}
}
