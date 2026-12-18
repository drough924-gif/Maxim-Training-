package de.maxim.pvplegend;

import de.maxim.pvplegend.entity.ModEntities;
import de.maxim.pvplegend.net.ModNetworking;
import de.maxim.pvplegend.training.ServerTraining;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint. Registers everything that has to exist on the logical server:
 * the bot entity, the network payloads and the server-side training sessions.
 */
public final class PvpLegend implements ModInitializer {
	public static final String MOD_ID = "pvplegend";
	public static final Logger LOG = LoggerFactory.getLogger("PvP Legend");

	@Override
	public void onInitialize() {
		ModEntities.register();
		ModNetworking.registerPayloads();
		ServerTraining.init();
		LOG.info("PvP Legend geladen - viel Erfolg beim Training, Maxim!");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
