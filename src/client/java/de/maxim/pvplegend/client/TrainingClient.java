package de.maxim.pvplegend.client;

import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.common.PvpMode;
import de.maxim.pvplegend.net.TrainingRequest;
import de.maxim.pvplegend.net.TrainingRequest.Kind;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** Sends training requests to the server (the integrated one in singleplayer). */
public final class TrainingClient {
	private TrainingClient() {
	}

	/** Whether server-side trainings are possible here. */
	public static boolean available() {
		return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(TrainingRequest.TYPE);
	}

	public static boolean send(TrainingRequest request) {
		if (!available()) {
			ClientState.toast("Nur mit Mod auf dem Server", "Bots, Parkour, MLG und Drills brauchen PvP Legend auf dem Server. In Einzelspieler-Welten klappt alles.",
					Theme.RED);
			return false;
		}
		ClientPlayNetworking.send(request);
		boolean repeatable = switch (request.kind()) {
			case STOP, RESTORE_INVENTORY, CLEAR_BOTS -> false;
			case AIM_BOTS -> !request.flag();
			case PARKOUR -> !request.variant().equals("checkpoint");
			default -> true;
		};
		if (repeatable) {
			ClientState.setRepeat(() -> send(request));
		}
		return true;
	}

	public static void fight(PvpMode mode, int opponents, Difficulty difficulty) {
		send(new TrainingRequest(Kind.FIGHT, mode.name(), difficulty.ordinal(), opponents, "", true));
	}

	public static void aimBots(int count, String pattern, Difficulty difficulty, boolean addToRunning) {
		send(new TrainingRequest(Kind.AIM_BOTS, "", difficulty.ordinal(), count, pattern, addToRunning));
	}

	public static void drill(String drill, String kitMode, Difficulty difficulty) {
		send(new TrainingRequest(Kind.DRILL, kitMode, difficulty.ordinal(), 0, drill, false));
	}

	public static void parkour(String style, int jumps, Difficulty difficulty) {
		send(new TrainingRequest(Kind.PARKOUR, "", difficulty.ordinal(), jumps, style, false));
	}

	public static void checkpoint() {
		send(new TrainingRequest(Kind.PARKOUR, "", 0, 0, "checkpoint", false));
	}

	public static void mlg(String clutch, int rounds, Difficulty difficulty) {
		send(new TrainingRequest(Kind.MLG, "", difficulty.ordinal(), rounds, clutch, false));
	}

	public static void bow(String layout, int arrows, Difficulty difficulty) {
		send(new TrainingRequest(Kind.BOW, "", difficulty.ordinal(), arrows, layout, false));
	}

	public static void kit(PvpMode mode) {
		send(new TrainingRequest(Kind.KIT, mode.name(), 0, 0, "", false));
	}

	public static void clearBots() {
		send(new TrainingRequest(Kind.CLEAR_BOTS, "", 0, 0, "", false));
	}

	public static void removeBot(int entityId) {
		send(new TrainingRequest(Kind.CLEAR_BOTS, "", 0, entityId, "", false));
	}

	public static void stop() {
		send(TrainingRequest.simple(Kind.STOP));
	}
}
