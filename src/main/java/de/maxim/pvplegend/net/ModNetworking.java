package de.maxim.pvplegend.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** Registers the payload types on both sides. Receivers are registered by the server and client entrypoints. */
public final class ModNetworking {
	private ModNetworking() {
	}

	public static void registerPayloads() {
		PayloadTypeRegistry.serverboundPlay().register(TrainingRequest.TYPE, TrainingRequest.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SessionHud.TYPE, SessionHud.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SessionResult.TYPE, SessionResult.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Notice.TYPE, Notice.CODEC);
	}
}
