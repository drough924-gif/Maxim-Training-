package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.PvpMode;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Gives the kit of a mode. The real inventory is kept safe and comes back with "Inventar zurück" or the next training. */
final class KitSession extends TrainingSession {
	private final PvpMode mode;

	KitSession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.mode = PvpMode.byName(request.mode());
	}

	@Override
	public String kind() {
		return "kit";
	}

	@Override
	protected boolean begin(ServerPlayer player) {
		this.takeSnapshot(player);
		Kits.give(player, this.mode);
		toast(player, this.mode.label + "-Kit ausgerüstet", "Dein eigenes Inventar ist gesichert und kommt zurück, sobald du das Kit ablegst.",
				this.mode.color);
		return true;
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		this.hud(player, this.mode.label + "-Kit", "Dein Inventar ist sicher", List.of(), -1.0F, this.mode.color);
	}
}
