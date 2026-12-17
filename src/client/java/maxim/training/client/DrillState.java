package maxim.training.client;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.config.Stats;
import maxim.training.client.screen.ResultScreen;
import maxim.training.client.screen.TrainingResult;
import maxim.training.core.Difficulty;
import maxim.training.net.DrillHudPayload;
import maxim.training.net.DrillResultPayload;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Client side view of the drill the server runs for this player. */
public final class DrillState {
	private static @Nullable DrillHudPayload hud;
	private static long startedAt;
	private static @Nullable DrillResultPayload pendingResult;
	private static int resultDelay;

	private DrillState() {
	}

	public static @Nullable DrillHudPayload hud() {
		return hud;
	}

	public static boolean active() {
		return hud != null;
	}

	static void onHud(DrillHudPayload payload) {
		if (payload.active()) {
			if (hud == null) {
				startedAt = System.currentTimeMillis();
			}
			hud = payload;
		} else {
			hud = null;
		}
	}

	static void onResult(DrillResultPayload payload) {
		pendingResult = payload;
		// let the closing title show for a moment before the result card opens
		resultDelay = 30;
	}

	static void tick() {
		if (pendingResult != null && --resultDelay <= 0) {
			DrillResultPayload result = pendingResult;
			pendingResult = null;
			showResult(result);
		}
	}

	static void clear() {
		hud = null;
		pendingResult = null;
	}

	private static void showResult(DrillResultPayload p) {
		int seconds = startedAt > 0 ? (int) ((System.currentTimeMillis() - startedAt) / 1000L) : 0;
		List<TrainingResult.Stat> stats = new ArrayList<>();
		for (String line : p.stats()) {
			int bar = line.indexOf('|');
			stats.add(bar >= 0 ? new TrainingResult.Stat(line.substring(0, bar), line.substring(bar + 1)) : new TrainingResult.Stat(line, ""));
		}
		String mode = "drill." + p.drill() + (p.variant().isEmpty() ? "" : "." + p.variant());
		Stats.Outcome outcome = Stats.get().record(mode, p.title(), p.difficulty(), p.success(), p.score(), p.stats(), seconds);
		Difficulty diff = Difficulty.byId(p.difficulty());
		TrainingResult result = new TrainingResult(p.title(), diff.label, p.difficulty(), p.success(), p.score(), stats, outcome,
			() -> MaximTrainingClient.startDrill(p.drill(), p.difficulty(), lastCount, p.variant()), null);
		Minecraft.getInstance().gui.setScreen(new ResultScreen(result));
	}

	/** Remembered so "Nochmal" repeats the same setup. */
	public static int lastCount = 1;
}
