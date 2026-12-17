package maxim.training;

import maxim.training.entity.ModEntities;
import maxim.training.net.ModNetworking;
import maxim.training.server.TrainingServer;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Maxim Training – common entrypoint.
 * Registers the shared content (entities, payloads) and the server side drill system.
 */
public final class MaximTraining implements ModInitializer {
	public static final String MOD_ID = "maximtraining";
	public static final Logger LOGGER = LoggerFactory.getLogger("Maxim Training");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModEntities.init();
		ModNetworking.init();
		TrainingServer.init();
		LOGGER.info("Maxim Training geladen - auf zur PvP-Legende!");
	}
}
