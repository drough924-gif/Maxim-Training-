package maxim.training.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import maxim.training.client.mods.list.ChatMods;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The chat mod and the nick hider: they change each message before the chat stores it, and the chat keeps more. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true)
	private Component maximtraining$decorate(Component contents) {
		return ChatMods.Chat.decorate(ChatMods.NickHider.hide(contents), this.allMessages);
	}

	@Inject(
		method = "addMessage",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V")
	)
	private void maximtraining$stack(Component contents, @Nullable MessageSignature signature, GuiMessageSource source, @Nullable GuiMessageTag tag,
		CallbackInfo ci, @Local GuiMessage message) {
		ChatMods.Chat.added(message, this.allMessages, this.trimmedMessages);
	}

	@ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100))
	private int maximtraining$history(int limit) {
		return ChatMods.Chat.historyLimit(limit);
	}
}
