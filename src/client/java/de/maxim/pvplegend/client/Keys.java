package de.maxim.pvplegend.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.screen.HubScreen;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.entity.PvpBot;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** PvP Legend key bindings (changeable in Optionen → Steuerung). Key codes are SDL scancodes since 26.x. */
public final class Keys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(PvpLegend.id("main"));

	public static final KeyMapping OPEN_HUB = new KeyMapping("key.pvplegend.open", InputConstants.KEY_RSHIFT, CATEGORY);
	public static final KeyMapping STOP = new KeyMapping("key.pvplegend.stop", InputConstants.KEY_BACKSPACE, CATEGORY);
	public static final KeyMapping CHECKPOINT = new KeyMapping("key.pvplegend.checkpoint", InputConstants.KEY_R, CATEGORY);
	public static final KeyMapping DELETE_BOT = new KeyMapping("key.pvplegend.delete_bot", InputConstants.KEY_DELETE, CATEGORY);

	private Keys() {
	}

	static void register() {
		KeyMappingHelper.registerKeyMapping(OPEN_HUB);
		KeyMappingHelper.registerKeyMapping(STOP);
		KeyMappingHelper.registerKeyMapping(CHECKPOINT);
		KeyMappingHelper.registerKeyMapping(DELETE_BOT);
	}

	static void handle(Minecraft minecraft) {
		while (OPEN_HUB.consumeClick()) {
			if (minecraft.gui.screen() == null && minecraft.player != null) {
				minecraft.gui.setScreen(new HubScreen());
			}
		}
		while (STOP.consumeClick()) {
			if (Trainers.running()) {
				Trainers.cancel();
			} else if (ClientState.serverTraining()) {
				TrainingClient.stop();
			}
		}
		while (CHECKPOINT.consumeClick()) {
			if (ClientState.serverTraining() && ClientState.hud().kind().equals("parkour")) {
				TrainingClient.checkpoint();
			}
		}
		while (DELETE_BOT.consumeClick()) {
			if (minecraft.crosshairPickEntity instanceof PvpBot bot && minecraft.player != null
					&& bot.getOwnerEntityId() == minecraft.player.getId()) {
				TrainingClient.removeBot(bot.getId());
			} else {
				ClientState.toast("Kein Bot im Visier", "Schau einen deiner Bots an und drück die Taste nochmal.", Theme.MUTED);
			}
		}
	}
}
