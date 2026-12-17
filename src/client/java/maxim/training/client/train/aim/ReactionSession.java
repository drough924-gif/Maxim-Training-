package maxim.training.client.train.aim;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.screen.TrainingResult;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Reaction test: wait for the screen to turn green, then click. Clicking too early is a false
 * start, the round starts over with a new random delay.
 */
public class ReactionSession extends AimSession {
	private static final long SHOW_MS = 1100L;
	private static final long MISS_MS = 2000L;
	private static final int WAIT_TINT = 0x4A7F1D1D;
	private static final int GO_TINT = 0x8016A34A;

	private enum Phase {
		WAIT, GO, SHOW
	}

	private final int total;
	private Phase phase = Phase.WAIT;
	private long goAt;
	private long goShown;
	private long shownAt;
	private String shownText = "";
	private String shownSub = "";
	private int shownColor = Theme.TEXT;
	private int early;
	private int missed;
	private final List<Integer> times = new ArrayList<>();

	public ReactionSession(Difficulty difficulty, int optionIndex, int rounds) {
		super(AimMode.REACTION, difficulty, optionIndex, rounds);
		this.total = rounds;
	}

	@Override
	public boolean hidesCrosshair() {
		return this.live;
	}

	@Override
	protected void begin(long now) {
		this.waitPhase(now);
	}

	private void waitPhase(long now) {
		this.phase = Phase.WAIT;
		this.goAt = now + (1400L + this.random.nextInt(2200)) * MS;
		this.goShown = 0;
	}

	private void show(long now, String text, String sub, int color) {
		this.phase = Phase.SHOW;
		this.shownAt = now;
		this.shownText = text;
		this.shownSub = sub;
		this.shownColor = color;
	}

	private int done() {
		return this.times.size() + this.missed;
	}

	@Override
	protected void liveFrame(long now, float partialTick) {
		switch (this.phase) {
			case WAIT -> {
				if (now >= this.goAt) {
					// drawn in this very frame (drawHud runs right after)
					this.phase = Phase.GO;
					this.goShown = now;
				}
			}
			case GO -> {
				if ((now - this.goShown) / MS > MISS_MS) {
					this.missed++;
					this.missSound();
					this.show(now, "Verpasst", "Klick, sobald es grün wird", Theme.DANGER);
				}
			}
			case SHOW -> {
				if ((now - this.shownAt) / MS > SHOW_MS) {
					if (this.done() >= this.total) {
						this.finish();
					} else {
						this.waitPhase(now);
					}
				}
			}
		}
	}

	@Override
	protected void resumed(long pausedNanos) {
		this.goAt += pausedNanos;
		this.goShown += pausedNanos;
		this.shownAt += pausedNanos;
	}

	@Override
	protected void shot(long nanos, Vec3 origin, Vec3 dir, float partialTick) {
		long now = System.nanoTime();
		switch (this.phase) {
			case WAIT -> {
				this.early++;
				this.play(SoundEvents.NOTE_BLOCK_BASS, 0.6F, 0.5F);
				this.show(now, "Zu früh!", "Warte, bis es grün wird", Theme.DANGER);
			}
			case GO -> {
				int ms = (int) Math.max(0, (nanos - this.goShown) / MS);
				this.times.add(ms);
				this.hitSound(ms < 250 ? 1.4F : 1.0F);
				this.show(now, ms + " ms", rating(ms), color(ms));
			}
			case SHOW -> {
			}
		}
	}

	static String rating(int ms) {
		if (ms < 190) {
			return "Blitzschnell!";
		}
		if (ms < 230) {
			return "Sehr schnell";
		}
		if (ms < 280) {
			return "Gut";
		}
		if (ms < 350) {
			return "Okay";
		}
		return "Langsam";
	}

	static int color(int ms) {
		return ms < 230 ? Theme.SUCCESS : ms < 280 ? 0xFF86EFAC : ms < 350 ? Theme.WARN : 0xFFFB923C;
	}

	// ------------------------------------------------------------------ hud

	@Override
	protected void drawHud(Gfx g, long now, float partialTick) {
		if (!this.live) {
			return;
		}
		float cx = g.width / 2.0F;
		float cy = g.height / 2.0F;
		switch (this.phase) {
			case WAIT -> {
				g.rect(0, 0, g.width, g.height, WAIT_TINT);
				this.panel(g, cx, cy, "Warte \u2026", Theme.TEXT, "Klicke, sobald der Bildschirm grün wird");
			}
			case GO -> {
				g.rect(0, 0, g.width, g.height, GO_TINT);
				Fonts.Style big = Fonts.DISPLAY.withSize(64);
				g.textCenter("KLICK!", big, cx, cy, Theme.TEXT);
			}
			case SHOW -> {
				float t = Anim.clamp01((now - this.shownAt) / (float) MS / 160.0F);
				this.panel(g, cx, cy - g.dpf(6) * (1.0F - Anim.easeOutCubic(t)), this.shownText, this.shownColor, this.shownSub);
			}
		}
	}

	private void panel(Gfx g, float cx, float cy, String text, int color, String sub) {
		Fonts.Style big = Fonts.DISPLAY.withSize(40);
		float w = Math.max(g.width(text, big), g.width(sub, Fonts.SMALL)) + g.dpf(64);
		Rect r = new Rect(Math.round(cx - w / 2.0F), Math.round(cy - g.dpf(48)), w, g.dpf(96));
		TrainingHud.card(g, r, color);
		g.textCenter(text, big, r.cx(), r.y() + g.dpf(40), color);
		g.textCenter(sub, Fonts.SMALL, r.cx(), r.y() + g.dpf(74), Theme.TEXT_2);
	}

	// ------------------------------------------------------------------ numbers

	private int average() {
		long sum = 0;
		for (int t : this.times) {
			sum += t;
		}
		return this.times.isEmpty() ? 0 : (int) (sum / this.times.size());
	}

	@Override
	protected String counter(long now) {
		return Math.min(this.done() + 1, this.total) + " / " + this.total;
	}

	@Override
	protected String line() {
		if (this.times.isEmpty()) {
			return "Klicke, sobald es grün wird";
		}
		int best = this.times.stream().min(Integer::compare).orElse(0);
		return "\u00d8 " + this.average() + " ms   \u00b7   Beste " + best + " ms   \u00b7   Fehlstarts " + this.early;
	}

	@Override
	protected float progress(long now) {
		return this.done() / (float) this.total;
	}

	@Override
	protected @Nullable Result result() {
		if (this.done() == 0 && this.early == 0) {
			return null;
		}
		List<TrainingResult.Stat> stats = new ArrayList<>();
		if (this.times.isEmpty()) {
			// every round missed or started too early: still show what happened
			stats.add(stat("\u00d8 Reaktion", "\u2013"));
			stats.add(stat("Schnellste", "\u2013"));
			stats.add(stat("Fehlstarts", String.valueOf(this.early)));
			stats.add(stat("Verpasst", String.valueOf(this.missed)));
			return new Result(0, false, stats, null);
		}
		int avg = this.average();
		int best = Integer.MAX_VALUE;
		int worst = 0;
		double sq = 0.0;
		for (int t : this.times) {
			best = Math.min(best, t);
			worst = Math.max(worst, t);
			sq += (t - avg) * (double) (t - avg);
		}
		int spread = (int) Math.round(Math.sqrt(sq / this.times.size()));
		int score = Math.max(0, Math.round(100.0F * Anim.clamp01((450.0F - avg) / 270.0F)) - 5 * this.early - 5 * this.missed);
		boolean success = avg <= this.difficulty.lerp(380.0F, 220.0F) && this.early <= Math.max(1, this.total / 5);
		stats.add(stat("\u00d8 Reaktion", avg + " ms"));
		stats.add(stat("Schnellste", best + " ms"));
		stats.add(stat("Langsamste", worst + " ms"));
		stats.add(stat("Schwankung", "\u00b1" + spread + " ms"));
		stats.add(stat("Fehlstarts", String.valueOf(this.early)));
		stats.add(stat("Verpasst", String.valueOf(this.missed)));
		return new Result(score, success, stats, new Charts.Bars("REAKTION PRO RUNDE", "ms", List.copyOf(this.times), 400, ReactionSession::color));
	}
}
