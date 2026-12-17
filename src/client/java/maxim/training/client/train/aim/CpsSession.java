package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Click speed test. The timer starts with the first click, every click is timed exactly. */
public class CpsSession extends AimSession {
	private final long durationMs;
	private final List<Long> clicks = new ArrayList<>();
	private long firstClick;

	public CpsSession(Difficulty difficulty, int optionIndex, int seconds) {
		super(AimMode.CPS, difficulty, optionIndex, seconds);
		this.durationMs = seconds * 1000L;
	}

	@Override
	protected void begin(long now) {
	}

	private long elapsedMs(long now) {
		return this.firstClick == 0 ? 0 : Math.clamp((now - this.firstClick) / MS, 0, this.durationMs);
	}

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		if (this.firstClick == 0) {
			this.firstClick = nanos;
		} else if ((nanos - this.firstClick) / MS >= this.durationMs) {
			return;
		}
		this.clicks.add(nanos);
		this.shots++;
	}

	@Override
	protected void liveTick(long now) {
		if (this.firstClick != 0 && (now - this.firstClick) / MS >= this.durationMs) {
			this.finish();
		}
	}

	@Override
	protected void resumed(long pausedNanos) {
		if (this.firstClick != 0) {
			this.firstClick += pausedNanos;
			this.clicks.replaceAll(t -> t + pausedNanos);
		}
	}

	/** Clicks in the last second. */
	private int liveCps(long now) {
		int n = 0;
		for (int i = this.clicks.size() - 1; i >= 0 && now - this.clicks.get(i) < 1000L * MS; i--) {
			n++;
		}
		return n;
	}

	// ------------------------------------------------------------------ hud

	@Override
	protected String counter(long now) {
		return clock(this.durationMs - this.elapsedMs(now));
	}

	@Override
	protected String line() {
		if (this.firstClick == 0) {
			return "Der Timer startet mit deinem ersten Klick";
		}
		return this.clicks.size() + " Klicks   \u00b7   \u00d8 " + format(this.average(System.nanoTime())) + " CPS";
	}

	@Override
	protected float progress(long now) {
		return this.elapsedMs(now) / (float) this.durationMs;
	}

	@Override
	protected void drawHud(Gfx g, long now, float partialTick) {
		if (!this.live) {
			return;
		}
		float cx = g.width / 2.0F;
		float top = g.height / 2.0F + g.dpf(70);
		if (this.firstClick == 0) {
			float pulse = 0.75F + 0.25F * (float) Math.sin(now / 1e9 * 5.0);
			String text = "Klicke so schnell du kannst!";
			float w = g.width(text, Fonts.BODY_B) + g.dpf(44);
			Rect r = new Rect(Math.round(cx - w / 2.0F), top, w, g.dpf(44));
			TrainingHud.card(g, r, this.mode.color);
			g.textCenter(text, Fonts.BODY_B, r.cx(), r.cy(), Theme.fade(Theme.TEXT, pulse));
			return;
		}
		int cps = this.liveCps(now);
		Fonts.Style big = Fonts.DISPLAY.withSize(56);
		float w = g.dpf(170);
		Rect r = new Rect(Math.round(cx - w / 2.0F), top, w, g.dpf(104));
		TrainingHud.card(g, r, color(cps));
		g.textCenter(String.valueOf(cps), big, r.cx(), r.y() + g.dpf(44), color(cps));
		g.textCenter("KLICKS PRO SEKUNDE", Fonts.TINY, r.cx(), r.y() + g.dpf(84), Theme.TEXT_3);
	}

	static int color(int cps) {
		return cps >= 12 ? Theme.VIOLET : cps >= 9 ? Theme.SUCCESS : cps >= 6 ? Theme.WARN : 0xFFFB923C;
	}

	private static String format(float v) {
		return String.format(Locale.GERMANY, "%.1f", v);
	}

	private float average(long now) {
		long ms = this.elapsedMs(now);
		return ms < 250 ? this.clicks.size() : this.clicks.size() * 1000.0F / ms;
	}

	// ------------------------------------------------------------------ result

	@Override
	protected @Nullable Result result() {
		if (this.clicks.size() < 3) {
			return null;
		}
		int seconds = (int) (this.durationMs / 1000L);
		float avg = this.clicks.size() / (float) seconds;
		// best one-second window
		int max = 0;
		for (int i = 0, j = 0; i < this.clicks.size(); i++) {
			while (this.clicks.get(i) - this.clicks.get(j) >= 1000L * MS) {
				j++;
			}
			max = Math.max(max, i - j + 1);
		}
		List<Integer> perSecond = new ArrayList<>();
		for (int s = 0; s < seconds; s++) {
			perSecond.add(0);
		}
		for (long t : this.clicks) {
			int s = (int) Math.min(seconds - 1, (t - this.firstClick) / (1000L * MS));
			perSecond.set(s, perSecond.get(s) + 1);
		}
		// how even the clicks are: spread of the gaps relative to their mean
		double mean = 0.0;
		for (int i = 1; i < this.clicks.size(); i++) {
			mean += this.clicks.get(i) - this.clicks.get(i - 1);
		}
		mean /= this.clicks.size() - 1;
		double sq = 0.0;
		for (int i = 1; i < this.clicks.size(); i++) {
			double d = this.clicks.get(i) - this.clicks.get(i - 1) - mean;
			sq += d * d;
		}
		double cv = Math.sqrt(sq / (this.clicks.size() - 1)) / Math.max(1.0, mean);
		int steady = (int) Math.round(Math.clamp(100.0 * (1.0 - cv), 0.0, 100.0));

		int score = Math.round(100.0F * Anim.clamp01((avg - 3.0F) / 11.0F));
		boolean success = avg >= this.difficulty.lerp(5.0F, 11.0F);
		List<TrainingResult.Stat> stats = new ArrayList<>();
		stats.add(stat("\u00d8 CPS", format(avg)));
		stats.add(stat("Max. CPS", String.valueOf(max)));
		stats.add(stat("Klicks", String.valueOf(this.clicks.size())));
		stats.add(stat("Gleichmäßigkeit", steady + " %"));
		stats.add(stat("Dauer", seconds + " s"));
		stats.add(stat("Einordnung", avg >= 13.0F ? "Extrem" : avg >= 10.0F ? "Sehr schnell" : avg >= 8.0F ? "Schnell" : avg >= 6.0F ? "Solide" : "Ausbaufähig"));
		return new Result(score, success, stats, new Charts.Bars("KLICKS PRO SEKUNDE", "CPS", perSecond, 10, CpsSession::color));
	}
}
