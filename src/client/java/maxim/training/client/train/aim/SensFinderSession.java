package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.config.ModConfig;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Finds the best mouse sensitivity: a warm-up, then five flick rounds with different
 * sensitivities in random order (blind, so expectations do not count). The time per target and
 * the misses of every round give a curve; its lowest point is the recommendation.
 */
public class SensFinderSession extends FlickSession {
	/** Turn speed multipliers tested, relative to the current sensitivity. */
	static final float[] MULTIPLIERS = {0.7F, 0.85F, 1.0F, 1.15F, 1.3F};
	private static final int WARMUP = 5;
	private static final long BREAK_MS = 1700;

	private final int perRound;
	private final int[] order = {0, 1, 2, 3, 4};
	private final long[] roundTime = new long[MULTIPLIERS.length];
	private final int[] roundHits = new int[MULTIPLIERS.length];
	private final int[] roundShots = new int[MULTIPLIERS.length];
	/** -1 while warming up. */
	private int round = -1;
	private int inRound;
	private double original = 0.5;
	private long breakUntil;
	private boolean pendingNext;

	public SensFinderSession(Difficulty difficulty, int optionIndex, int perRound) {
		super(AimMode.SENS, difficulty, optionIndex, WARMUP + perRound * MULTIPLIERS.length);
		this.perRound = perRound;
		for (int i = this.order.length - 1; i > 0; i--) {
			int j = this.random.nextInt(i + 1);
			int tmp = this.order[i];
			this.order[i] = this.order[j];
			this.order[j] = tmp;
		}
	}

	@Override
	protected void setup() {
		this.original = this.mc.options.sensitivity().get();
		ModConfig cfg = ModConfig.get();
		cfg.sensBackup = this.original;
		cfg.save();
	}

	@Override
	protected void cleanup() {
		restore(this.original);
	}

	/** Puts a sensitivity back that a crashed sens finder left changed. */
	public static void restoreAfterCrash() {
		ModConfig cfg = ModConfig.get();
		if (cfg.sensBackup >= 0.0) {
			restore(cfg.sensBackup);
		}
	}

	private static void restore(double value) {
		Minecraft mc = Minecraft.getInstance();
		mc.options.sensitivity().set(value);
		mc.options.save();
		ModConfig cfg = ModConfig.get();
		cfg.sensBackup = -1.0;
		cfg.save();
	}

	/** The option value that turns {@code multiplier} times as fast as {@code base}. */
	static double scaled(double base, double multiplier) {
		// Minecraft turns with (s * 0.6 + 0.2)^3, so the cube root keeps the speed ratio exact
		double ss = base * 0.6 + 0.2;
		return Math.clamp((ss * Math.cbrt(multiplier) - 0.2) / 0.6, 0.0, 1.0);
	}

	/** Minecraft shows the sensitivity as percent, 0.5 is "100%". */
	public static String percent(double value) {
		return Math.round(value * 200.0) + " %";
	}

	@Override
	protected void next(long now) {
		if (now < this.breakUntil) {
			this.pendingNext = true;
			return;
		}
		super.next(now);
	}

	@Override
	protected void liveTick(long now) {
		if (this.pendingNext && now >= this.breakUntil) {
			this.pendingNext = false;
			super.next(now);
		}
	}

	@Override
	protected void resumed(long pausedNanos) {
		super.resumed(pausedNanos);
		if (this.breakUntil != 0) {
			this.breakUntil += pausedNanos;
		}
	}

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		if (this.current == null) {
			return;
		}
		if (this.round >= 0) {
			this.roundShots[this.order[this.round]]++;
		}
		super.shot(nanos, origin, dir, partialTick);
	}

	@Override
	protected void onHit(int ttk) {
		if (this.round >= 0) {
			int m = this.order[this.round];
			this.roundTime[m] += ttk;
			this.roundHits[m]++;
		}
		this.inRound++;
		int needed = this.round < 0 ? WARMUP : this.perRound;
		if (this.inRound >= needed) {
			this.inRound = 0;
			this.round++;
			if (this.round < MULTIPLIERS.length) {
				this.mc.options.sensitivity().set(scaled(this.original, MULTIPLIERS[this.order[this.round]]));
				this.breakUntil = System.nanoTime() + BREAK_MS * MS;
			}
		}
	}

	@Override
	protected String counter(long now) {
		return this.round < 0 ? "Aufwärmen" : "Runde " + Math.min(this.round + 1, MULTIPLIERS.length) + " / " + MULTIPLIERS.length;
	}

	@Override
	protected String line() {
		if (this.round < 0) {
			return "Erst mal warm werden, mit deiner jetzigen Empfindlichkeit";
		}
		return "Jede Runde hat eine andere Empfindlichkeit. Einfach normal spielen!";
	}

	@Override
	protected float progress(long now) {
		return this.spawned / (float) this.total;
	}

	@Override
	protected void drawHud(Gfx g, long now, float partialTick) {
		if (now >= this.breakUntil || this.round >= MULTIPLIERS.length) {
			return;
		}
		float t = Anim.clamp01((this.breakUntil - now) / (float) (BREAK_MS * MS));
		float alpha = Math.min(1.0F, Math.min((1.0F - t) * 6.0F, t * 4.0F));
		Rect card = Rect.centered(g.width / 2.0F, g.height / 2.0F - g.dpf(120), g.dpf(330), g.dpf(92));
		g.shadow(card, 1, Theme.withAlpha(0x000000, Math.round(110 * alpha)));
		g.round(card, g.dpf(20), Theme.withAlpha(0x0B0D14, Math.round(232 * alpha)));
		g.border(card, g.dpf(20), Theme.withAlpha(this.mode.color, Math.round(120 * alpha)));
		g.textCenter("Runde " + (this.round + 1) + " von " + MULTIPLIERS.length, Fonts.H2, card.cx(), card.y() + g.dpf(34), Theme.fade(Theme.TEXT, alpha));
		g.textCenter("Neue Empfindlichkeit: kurz dran gewöhnen", Fonts.SMALL, card.cx(), card.y() + g.dpf(62), Theme.fade(Theme.TEXT_2, alpha));
	}

	@Override
	protected @Nullable Result result() {
		Result base = super.result();
		if (base == null || this.round < MULTIPLIERS.length) {
			return null;
		}
		double[] cost = new double[MULTIPLIERS.length];
		int bestIndex = 0;
		for (int i = 0; i < MULTIPLIERS.length; i++) {
			double avg = this.roundHits[i] == 0 ? 2000.0 : this.roundTime[i] / (double) this.roundHits[i];
			double missRate = this.roundShots[i] == 0 ? 0.0 : (this.roundShots[i] - this.roundHits[i]) / (double) this.roundShots[i];
			cost[i] = avg * (1.0 + 0.8 * missRate);
			if (cost[i] < cost[bestIndex]) {
				bestIndex = i;
			}
		}
		double multiplier = bestMultiplier(cost, bestIndex);
		double recommended = scaled(this.original, multiplier);
		ModConfig.get().sensRecommended = recommended;
		ModConfig.get().save();
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("Empfohlen", percent(recommended)));
		stats.add(stat("Bisher", percent(this.original)));
		stats.add(stat("\u00d8 Zeit pro Ziel", this.averageTime() + " ms"));
		stats.add(stat("Genauigkeit", this.accuracyPercent() + " %"));
		return new Result(base.score(), true, stats, new SensChart(cost, bestIndex, this.original, recommended, new int[1]));
	}

	/**
	 * Fits a parabola through the five rounds (over the log of the multiplier) and returns its
	 * lowest point, or the best round when the curve does not open upwards.
	 */
	private static double bestMultiplier(double[] cost, int bestIndex) {
		int n = cost.length;
		double sx = 0;
		double sx2 = 0;
		double sx3 = 0;
		double sx4 = 0;
		double sy = 0;
		double sxy = 0;
		double sx2y = 0;
		for (int i = 0; i < n; i++) {
			double x = Math.log(MULTIPLIERS[i]);
			double y = cost[i];
			sx += x;
			sx2 += x * x;
			sx3 += x * x * x;
			sx4 += x * x * x * x;
			sy += y;
			sxy += x * y;
			sx2y += x * x * y;
		}
		// normal equations for y = a x^2 + b x + c, solved with Cramer's rule
		double[][] m = {{sx4, sx3, sx2}, {sx3, sx2, sx}, {sx2, sx, n}};
		double[] v = {sx2y, sxy, sy};
		double det = det3(m);
		if (Math.abs(det) < 1e-12) {
			return MULTIPLIERS[bestIndex];
		}
		double a = det3(replace(m, 0, v)) / det;
		double b = det3(replace(m, 1, v)) / det;
		if (a <= 0.0) {
			return MULTIPLIERS[bestIndex];
		}
		double x = Math.clamp(-b / (2.0 * a), Math.log(MULTIPLIERS[0]), Math.log(MULTIPLIERS[n - 1]));
		return Math.exp(x);
	}

	private static double det3(double[][] m) {
		return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1])
			- m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
			+ m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
	}

	private static double[][] replace(double[][] m, int col, double[] v) {
		double[][] r = new double[3][3];
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				r[i][j] = j == col ? v[i] : m[i][j];
			}
		}
		return r;
	}

	/** The five rounds as bars plus the buttons to take or keep the recommendation. */
	private record SensChart(double[] cost, int best, double original, double recommended, int[] choice) implements TrainingResult.Extra {
		@Override
		public float height(Gfx g, float width) {
			return g.dpf(176);
		}

		@Override
		public void render(Ui ui, Gfx g, Rect area) {
			g.round(area, g.dpf(12), Theme.CARD);
			g.border(area, g.dpf(12), Theme.BORDER_SOFT);
			float x = area.x() + g.dpf(14);
			g.text("ZEIT + FEHLER PRO EMPFINDLICHKEIT (KLEINER IST BESSER)", Fonts.TINY, x, area.y() + g.dpf(18), Theme.TEXT_3);
			double max = 0;
			for (double c : this.cost) {
				max = Math.max(max, c);
			}
			Rect plot = new Rect(x, area.y() + g.dpf(34), g.dpf(270), area.h() - g.dpf(48));
			Rect[] cols = plot.columns(MULTIPLIERS.length, g.dpf(10));
			for (int i = 0; i < MULTIPLIERS.length; i++) {
				Rect c = cols[i];
				float barArea = c.h() - g.dpf(36);
				float bh = (float) Math.max(g.dpf(4), barArea * this.cost[i] / max);
				float bottom = c.y() + g.dpf(14) + barArea;
				boolean best = i == this.best;
				g.round(c.cx() - g.dpf(12), bottom - bh, g.dpf(24), bh, g.dpf(6), best ? Theme.SUCCESS : Theme.withAlpha(0xFFFFFF, 50));
				g.textCenter(Math.round(this.cost[i]) + "", Fonts.TINY, c.cx(), bottom - bh - g.dpf(8), best ? Theme.SUCCESS : Theme.TEXT_3);
				g.textCenter(Math.round(MULTIPLIERS[i] * 100) + "%", Fonts.SMALL_B, c.cx(), bottom + g.dpf(12), best ? Theme.TEXT : Theme.TEXT_3);
			}
			// recommendation and buttons
			float rx = plot.right() + g.dpf(24);
			float rw = area.right() - g.dpf(14) - rx;
			g.text("EMPFEHLUNG", Fonts.TINY, rx, area.y() + g.dpf(42), Theme.TEXT_3);
			float end = g.text(percent(this.recommended), Fonts.STAT, rx, area.y() + g.dpf(66), Theme.SUCCESS);
			g.text("statt " + percent(this.original), Fonts.SMALL, end + g.dpf(8), area.y() + g.dpf(68), Theme.TEXT_3);
			Rect apply = new Rect(rx, area.bottom() - g.dpf(52), rw * 0.56F, g.dpf(36));
			Rect keep = new Rect(apply.right() + g.dpf(8), apply.y(), rw - apply.w() - g.dpf(8), apply.h());
			if (this.choice[0] == 1) {
				g.text("\u2713 Übernommen. Viel Erfolg!", Fonts.BODY_B, rx, apply.cy(), Theme.SUCCESS);
			} else if (this.choice[0] == 2) {
				g.text("Alles bleibt wie es war.", Fonts.BODY_B, rx, apply.cy(), Theme.TEXT_2);
			} else {
				if (ui.button("sens:apply", apply, "Übernehmen", "check", Ui.Kind.SUCCESS)) {
					Minecraft mc = Minecraft.getInstance();
					mc.options.sensitivity().set(this.recommended);
					mc.options.save();
					this.choice[0] = 1;
				}
				if (ui.button("sens:keep", keep, "Behalten", null, Ui.Kind.GHOST)) {
					this.choice[0] = 2;
				}
			}
		}
	}
}
