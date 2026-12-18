package maxim.training.client.mixin;

import com.mojang.authlib.GameProfile;
import maxim.training.client.mods.list.ChatMods;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The nick hider's "Skin verstecken": your own skin becomes a standard skin, on your screen only. */
@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {
	@Shadow
	public abstract GameProfile getProfile();

	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void maximtraining$skin(CallbackInfoReturnable<PlayerSkin> cir) {
		GameProfile profile = this.getProfile();
		if (ChatMods.NickHider.hidesSkin(profile)) {
			cir.setReturnValue(DefaultPlayerSkin.get(profile.id()));
		}
	}
}
