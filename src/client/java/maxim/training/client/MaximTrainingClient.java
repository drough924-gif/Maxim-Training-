package maxim.training.client;

import com.mojang.blaze3d.platform.InputConstants;
import maxim.training.MaximTraining;
import maxim.training.client.data.FpsMeter;
import maxim.training.client.data.NetMeter;
import maxim.training.client.data.ServerPing;
import maxim.training.client.entity.AimTargetRenderer;
import maxim.training.client.entity.ClientTrainingBot;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.mods.ClientMods;
import maxim.training.client.mods.HudEditorScreen;
import maxim.training.client.mods.HudRenderer;
import maxim.training.client.mods.list.CameraMods;
import maxim.training.client.mods.list.ChatMods;
import maxim.training.client.mods.list.ComfortMods;
import maxim.training.client.mods.list.FreelookMod;
import maxim.training.client.mods.list.PotionsMod;
import maxim.training.client.mods.list.ScoreboardMod;
import maxim.training.client.mods.list.ScreenMods;
import maxim.training.client.mods.list.ZoomMod;
import maxim.training.client.screen.HubScreen;
import maxim.training.client.train.Sessions;
import maxim.training.client.train.Voice;
import maxim.training.client.train.aim.SensFinderSession;
import maxim.training.entity.AimTargetEntity;
import maxim.training.entity.ModEntities;
import maxim.training.entity.TrainingBot;
import maxim.training.net.DrillHudPayload;
import maxim.training.net.DrillResultPayload;
import maxim.training.net.DrillStartPayload;
import maxim.training.net.DrillStopPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.jspecify.annotations.Nullable;

public final class MaximTrainingClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MaximTraining.id("main"));
	public static KeyMapping openMenu;
	public static KeyMapping stopKey;
	public static KeyMapping botAdd;
	public static KeyMapping botRemove;
	public static KeyMapping hudEditor;

	@Override
	@SuppressWarnings("unchecked")
	public void onInitializeClient() {
		TrainingBot.factory = (type, level) -> level instanceof ClientLevel ? new ClientTrainingBot(type, level) : new TrainingBot(type, level);

		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.TRAINING_BOT,
			(EntityRendererProvider<TrainingBot>) (EntityRendererProvider<?>) (EntityRendererProvider<ClientTrainingBot>) ctx -> new AvatarRenderer<>(ctx, false));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.AIM_TARGET,
			(EntityRendererProvider<AimTargetEntity>) AimTargetRenderer::new);

		openMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.open_menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, CATEGORY));
		stopKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.stop", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY));
		botAdd = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.bot_add", InputConstants.Type.KEYBOARD, InputConstants.KEY_UP, CATEGORY));
		botRemove = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.bot_remove", InputConstants.Type.KEYBOARD, InputConstants.KEY_DOWN, CATEGORY));
		hudEditor = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.hud_editor", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY));
		ZoomMod.bind(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, CATEGORY)));
		FreelookMod.bind(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.freelook", InputConstants.Type.KEYBOARD, InputConstants.KEY_LALT, CATEGORY)));
		ComfortMods.Stopwatch.bind(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.stopwatch", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, CATEGORY)));
		CameraMods.Snaplook.bind(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.maximtraining.snaplook", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, CATEGORY)));
		for (int i = 0; i < 3; i++) {
			ChatMods.TextKeys.bind(i, KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.maximtraining.text_" + (i + 1), InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY)));
		}

		ClientTickEvents.END_CLIENT_TICK.register(MaximTrainingClient::tick);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MaximTraining.id("client_mods"), HudRenderer::render);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MaximTraining.id("training_hud"), TrainingHud::render);
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, original -> graphics -> {
			if (!PotionsMod.hidesVanillaEffects()) {
				original.extractRenderState(graphics);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> graphics -> {
			if (!Sessions.hidesCrosshair()) {
				original.extractRenderState(graphics);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, original -> graphics -> ComfortMods.BossBar.render(graphics, original));
		HudElementRegistry.replaceElement(VanillaHudElements.TITLE_AND_SUBTITLE, original -> graphics -> ScreenMods.Titles.render(graphics, original));
		HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, original -> graphics -> ScreenMods.ActionBar.render(graphics, original));
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, original -> graphics -> {
			if (!ScoreboardMod.replacesVanilla()) {
				original.extractRenderState(graphics);
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(DrillHudPayload.TYPE, (payload, context) -> DrillState.onHud(payload));
		ClientPlayNetworking.registerGlobalReceiver(DrillResultPayload.TYPE, (payload, context) -> DrillState.onResult(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			Sessions.stop(true);
			DrillState.clear();
		});
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> SensFinderSession.restoreAfterCrash());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			ClientMods.save();
			Sessions.stop(true);
			Voice.shutdown();
		});
	}

	private static void tick(Minecraft mc) {
		while (openMenu.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new HubScreen());
			}
		}
		while (stopKey.consumeClick()) {
			stopEverything();
		}
		while (hudEditor.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new HudEditorScreen());
			}
		}
		Sessions.tick();
		DrillState.tick();
		FpsMeter.tick();
		ClientMods.tick(mc);
		NetMeter.tick();
		ServerPing.tick();
	}

	/** Ends the client session and the server drill, if any. */
	public static void stopEverything() {
		Sessions.stopByUser();
		if (DrillState.active() && ClientPlayNetworking.canSend(DrillStopPayload.TYPE)) {
			ClientPlayNetworking.send(DrillStopPayload.INSTANCE);
		}
	}

	/** True when the connected server runs the mod (drills with arenas and fighting bots). */
	public static boolean serverDrills() {
		Minecraft mc = Minecraft.getInstance();
		return mc.getConnection() != null && ClientPlayNetworking.canSend(DrillStartPayload.TYPE);
	}

	/**
	 * Why a training cannot start right now, or null when it can.
	 *
	 * @param needsServer whether it runs on the server (arenas and bots)
	 */
	public static @Nullable String trainingBlocker(boolean needsServer) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return "Nur in einer Welt möglich";
		}
		if (needsServer && !serverDrills()) {
			return "Braucht die Mod auf dem Server";
		}
		if (Sessions.running() || DrillState.active()) {
			return "Es läuft schon ein Training";
		}
		return null;
	}

	/** Asks the server to start a drill; returns false when the server cannot run drills. */
	public static boolean startDrill(String drill, int difficulty, int count, String variant) {
		if (!serverDrills()) {
			return false;
		}
		Sessions.stop(true);
		// "Nochmal" on the result card repeats the same setup
		DrillState.lastCount = count;
		ClientPlayNetworking.send(new DrillStartPayload(drill, difficulty, count, variant));
		return true;
	}
}
