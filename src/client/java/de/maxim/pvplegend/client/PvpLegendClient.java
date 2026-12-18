package de.maxim.pvplegend.client;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.hud.HudRenderer;
import de.maxim.pvplegend.client.render.BotRenderer;
import de.maxim.pvplegend.client.render.OrbRenderer;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.client.trainer.Voice;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.entity.ModEntities;
import de.maxim.pvplegend.entity.PvpBot;
import de.maxim.pvplegend.net.Notice;
import de.maxim.pvplegend.net.SessionHud;
import de.maxim.pvplegend.net.SessionResult;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;

/** Client entrypoint: bot renderer, network receivers, HUD, aim targets, keys and the client trainers. */
public final class PvpLegendClient implements ClientModInitializer {
	private static boolean greeted;

	@Override
	public void onInitializeClient() {
		EntityRendererProvider<PvpBot> botRenderer = BotRenderer::new;
		Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.BOT_KEY.identifier(), botRenderer);

		ClientPlayNetworking.registerGlobalReceiver(SessionHud.TYPE, (payload, context) -> ClientState.onHud(payload));
		ClientPlayNetworking.registerGlobalReceiver(Notice.TYPE, (payload, context) -> ClientState.onNotice(payload));
		ClientPlayNetworking.registerGlobalReceiver(SessionResult.TYPE, (payload, context) -> ClientState.onResult(payload));

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			if (!greeted) {
				greeted = true;
				String key = Keys.OPEN_HUB.getTranslatedKeyMessage().getString();
				ClientState.toast("Hallo " + Config.get().name + "!", key + " öffnet PvP Legend. Viel Spaß beim Training!", Theme.VIOLET);
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			Trainers.stop(false);
			ClientState.reset();
		});

		Keys.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			Keys.handle(client);
			Trainers.tick(client);
			ClientState.tick(client);
			DevPreview.tick(client);
		});
		HudElementRegistry.addLast(PvpLegend.id("hud"), HudRenderer::render);
		LevelRenderEvents.COLLECT_SUBMITS.register(OrbRenderer::submit);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			Trainers.stop(false);
			Voice.shutdown();
		});
	}
}
