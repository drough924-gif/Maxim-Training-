package de.maxim.pvplegend.client.trainer;

import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.hud.HudKit;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.net.SessionResult;
import de.maxim.pvplegend.net.SessionResult.Stat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Finds the mouse sensitivity you aim best with, like Aim Lab's sensitivity finder: seven short rounds (flicks, then
 * tracking) at different sensitivities. Each round narrows the range around the best one so far; the final value is
 * the top of a parabola fitted through the best results. At the end the new sensitivity is set (with an undo).
 */
public final class SensFinder extends ClientTrainer implements AimView {
	private static final int ROUNDS = 7;
	private static final long PAUSE = 2600L;
	private static final long FLICK = 10000L;
	private static final long TRACK = 8000L;
	private static final long ROUND = PAUSE + FLICK + TRACK;

	private final double originalSens;
	private final List<Double> multipliers = new ArrayList<>();
	private final List<Double> scores = new ArrayList<>();
	private final List<Double> sensValues = new ArrayList<>();
	private int round = -1;
	private @Nullable AimEngine engine;
	private long phaseStart;
	private int phase = -1;
	private double flickScore;
	private double currentMultiplier = 1.0;
	private int lastBeep = -1;

	public SensFinder() {
		this.originalSens = this.minecraft.options.sensitivity().get();
	}

	@Override
	public String title() {
		return "Sensitivity-Finder";
	}

	@Override
	public void start() {
		ClientState.setRepeat(() -> Trainers.start(new SensFinder()));
	}

	@Override
	public @Nullable AimEngine engine() {
		return this.engine;
	}

	@Override
	public long engineTime() {
		return this.clock() - this.phaseStart;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Flow
	// ------------------------------------------------------------------------------------------------------------

	@Override
	protected void frame() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		long clock = this.clock();
		int currentRound = (int) (clock / ROUND);
		long inRound = clock % ROUND;
		if (currentRound >= ROUNDS) {
			this.finishRound();
			Trainers.stop(true);
			return;
		}
		if (currentRound != this.round) {
			this.finishRound();
			this.round = currentRound;
			this.currentMultiplier = this.nextMultiplier();
			this.applyMultiplier(this.currentMultiplier);
			this.phase = 0;
			this.engine = null;
			this.lastBeep = -1;
		}
		int wanted = inRound < PAUSE ? 0 : inRound < PAUSE + FLICK ? 1 : 2;
		if (wanted == 0) {
			int second = (int) ((PAUSE - inRound + 999L) / 1000L);
			if (second != this.lastBeep && second <= 2) {
				this.lastBeep = second;
				Sounds.tick(1.0F);
			}
		}
		if (wanted != this.phase) {
			if (this.phase == 1 && this.engine != null) {
				this.flickScore = this.engine.normalizedScore(FLICK);
			}
			this.phase = wanted;
			this.phaseStart = clock;
			this.engine = new AimEngine(wanted == 1 ? AimEngine.Mode.FLICK : AimEngine.Mode.TRACKING, Difficulty.MEDIUM);
			this.engine.begin(player.getEyePosition(), player.getYRot(), player.getXRot(), 0L);
			if (wanted == 1) {
				Sounds.go();
			}
		}
		if (this.engine != null) {
			this.engine.frame(player.getEyePosition(), player.getYRot(), player.getXRot(), clock - this.phaseStart);
		}
	}

	/** Scores the round that just ended (flicks 55 %, tracking 45 %). */
	private void finishRound() {
		if (this.round < 0 || this.scores.size() > this.round) {
			return;
		}
		double tracking = this.engine != null && this.engine.mode == AimEngine.Mode.TRACKING ? this.engine.tracking() : 0.0;
		this.scores.add(0.55 * this.flickScore + 0.45 * tracking);
		this.flickScore = 0.0;
	}

	/** Which multiplier to test next: wide first, then narrowing around the best so far. */
	private double nextMultiplier() {
		int index = this.multipliers.size();
		double next;
		if (index == 0) {
			next = 1.0;
		} else if (index == 1) {
			next = 0.62;
		} else if (index == 2) {
			next = 1.6;
		} else {
			double best = this.bestMultiplier();
			double step = index <= 4 ? 1.25 : 1.11;
			next = index % 2 == 1 ? best / step : best * step;
			if (this.multipliers.contains(next)) {
				next = next * 1.04;
			}
		}
		this.multipliers.add(next);
		return next;
	}

	private double bestMultiplier() {
		double best = 1.0;
		double bestScore = -1.0;
		for (int i = 0; i < this.scores.size(); i++) {
			if (this.scores.get(i) > bestScore) {
				bestScore = this.scores.get(i);
				best = this.multipliers.get(i);
			}
		}
		return best;
	}

	private void applyMultiplier(double multiplier) {
		double sens = sensForMultiplier(this.originalSens, multiplier);
		this.minecraft.options.sensitivity().set(sens);
		this.sensValues.add(sens);
	}

	@Override
	public boolean onClick(boolean attack, boolean pressed) {
		LocalPlayer player = this.minecraft.player;
		if (attack && pressed && this.engine != null && this.phase == 1 && player != null) {
			if (this.engine.click(player.getEyePosition(), player.getYRot(), player.getXRot(), this.engineTime())) {
				Sounds.hit(1.0F);
			} else {
				Sounds.miss();
			}
		}
		return true;
	}

	@Override
	public void stop(boolean finished) {
		if (!finished || this.scores.size() < 3) {
			this.minecraft.options.sensitivity().set(this.originalSens);
			return;
		}
		double best = this.fittedMultiplier();
		double sens = sensForMultiplier(this.originalSens, best);
		this.minecraft.options.sensitivity().set(sens);
		this.minecraft.options.save();
		double before = this.originalSens;
		ClientState.setUndo("Alte Sensitivity", () -> {
			this.minecraft.options.sensitivity().set(before);
			this.minecraft.options.save();
			ClientState.toast("Sensitivity zurückgesetzt", "Wieder " + percent(before) + ".", Theme.MUTED);
		});
		Sounds.done();
		ClientState.onResult(this.result(sens));
	}

	/** Parabola through the best result and its neighbours (in log space), clamped to the tested range. */
	private double fittedMultiplier() {
		int n = this.scores.size();
		double best = this.bestMultiplier();
		double bestLog = Math.log(best);
		// three closest tested points around the best
		List<double[]> points = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			points.add(new double[] {Math.log(this.multipliers.get(i)), this.scores.get(i)});
		}
		points.sort((a, b) -> Double.compare(Math.abs(a[0] - bestLog), Math.abs(b[0] - bestLog)));
		if (points.size() < 3) {
			return best;
		}
		double[] p0 = points.get(0);
		double[] p1 = points.get(1);
		double[] p2 = points.get(2);
		double denominator = (p0[0] - p1[0]) * (p0[0] - p2[0]) * (p1[0] - p2[0]);
		if (Math.abs(denominator) < 1.0E-9) {
			return best;
		}
		double a = (p2[0] * (p1[1] - p0[1]) + p1[0] * (p0[1] - p2[1]) + p0[0] * (p2[1] - p1[1])) / denominator;
		double b = (p2[0] * p2[0] * (p0[1] - p1[1]) + p1[0] * p1[0] * (p2[1] - p0[1]) + p0[0] * p0[0] * (p1[1] - p2[1])) / denominator;
		if (a >= 0.0) {
			return best;
		}
		double vertex = -b / (2.0 * a);
		double min = Math.min(p0[0], Math.min(p1[0], p2[0]));
		double max = Math.max(p0[0], Math.max(p1[0], p2[0]));
		return Math.exp(Math.clamp(vertex, min, max));
	}

	private SessionResult result(double sens) {
		int dpi = Config.get().dpi;
		List<Stat> stats = new ArrayList<>();
		stats.add(Stat.info("sens", "Neue Sensitivity", sens, "sens"));
		stats.add(Stat.info("before", "Vorher", this.originalSens, "sens"));
		stats.add(Stat.info("cm360", "cm für 360° (" + dpi + " DPI)", cmPer360(sens, dpi), "cm"));
		for (int i = 0; i < this.scores.size(); i++) {
			stats.add(Stat.info("round" + i, "Runde " + (i + 1) + " mit " + percent(this.sensValues.get(i)), this.scores.get(i), "pct"));
		}
		double change = sens / Math.max(0.0001, this.originalSens);
		String tip = Math.abs(change - 1.0) < 0.06
				? "Deine bisherige Sensitivity passt schon fast perfekt. Bleib dabei, Konstanz ist wichtiger als die perfekte Zahl."
				: "Gib der neuen Einstellung ein paar Tage, bevor du sie wieder änderst. Das Muskelgedächtnis braucht Zeit.";
		return new SessionResult("sens", "sens", true, "Deine Sensitivity: " + percent(sens),
				tip + " Mit „Alte Sensitivity“ kannst du zurück.", stats);
	}

	// ------------------------------------------------------------------------------------------------------------
	// HUD
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public void renderHud(GuiGraphicsExtractor g) {
		int cx = g.guiWidth() / 2;
		int y = 8;
		int w = 190;
		long clock = this.clock();
		long inRound = clock % ROUND;
		HudKit.glass(g, cx - w / 2, y, w, 40);
		Ui.textCentered(g, UiFont.BOLD, "Runde " + Math.min(ROUNDS, this.round + 1) + " von " + ROUNDS, cx, y + 8, 0xFFFFFFFF);
		String phaseName = this.phase == 1 ? "Flicks: triff die Ziele" : this.phase == 2 ? "Tracking: bleib drauf" : "Gleich geht's weiter";
		Ui.textCentered(g, UiFont.BODY, phaseName, cx, y + 22, Theme.MUTED);
		HudKit.progress(g, cx - w / 2 + 8, y + 36, w - 16, clock / (float) (ROUND * ROUNDS), Theme.CYAN);
		if (this.phase == 0) {
			long left = PAUSE - inRound;
			String text = "Sensitivity " + percent(this.minecraft.options.sensitivity().get());
			HudKit.callout(g, text, left > 1000L ? "Spiel ganz normal, ich messe mit." : "Los in " + ((left + 999L) / 1000L), Theme.CYAN, 1.0F, 1.0F);
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Math
	// ------------------------------------------------------------------------------------------------------------

	/** Degrees the view turns per mouse count for a sensitivity option value (vanilla formula). */
	public static double degreesPerCount(double sens) {
		double f = sens * 0.6 + 0.2;
		return f * f * f * 8.0 * 0.15;
	}

	public static double cmPer360(double sens, int dpi) {
		double counts = 360.0 / degreesPerCount(sens);
		return counts / Math.max(1, dpi) * 2.54;
	}

	/** Sensitivity value that turns {@code multiplier} times as fast as {@code base}. */
	public static double sensForMultiplier(double base, double multiplier) {
		double f = (base * 0.6 + 0.2) * Math.cbrt(multiplier);
		return Math.clamp((f - 0.2) / 0.6, 0.0, 1.0);
	}

	public static String percent(double sens) {
		return String.format(Locale.ROOT, "%d %%", Math.round(sens * 200.0));
	}
}
