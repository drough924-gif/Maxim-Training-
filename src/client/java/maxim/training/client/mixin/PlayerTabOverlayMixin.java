package maxim.training.client.mixin;

import maxim.training.client.mods.list.ChatMods;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The nick hider in the tab list: your own line shows the nick. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	@Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
	private void maximtraining$nick(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
		if (ChatMods.NickHider.isSelf(info.getProfile())) {
			cir.setReturnValue(ChatMods.NickHider.hide(cir.getReturnValue()));
		}
	}
}
