package maxim.training.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(DrillStartPayload.TYPE, DrillStartPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DrillStopPayload.TYPE, DrillStopPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DrillHudPayload.TYPE, DrillHudPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DrillResultPayload.TYPE, DrillResultPayload.CODEC);
	}
}
