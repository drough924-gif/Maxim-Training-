package de.maxim.pvplegend.client.trainer;

import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.hud.HudKit;
import de.maxim.pvplegend.client.ui.Anim;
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

/** Aim Lab style scenarios with glowing targets in front of the player. Runs on any world and server. */
public final class AimTrainer extends ClientTrainer implements AimView {
	private static final long COUNTDOWN = 3000L;

	private final AimEngine.Mode mode;
	private final Difficulty difficulty;
	private final int seconds;
	private final AimEngine engine;
	private boolean begun;
	private int lastBeep = -1;

	public AimTrainer(AimEngine.Mode mode, Difficulty difficulty, int seconds) {
		this.mode = mode;
		this.difficulty = difficulty;
		this.seconds = seconds;
		this.engine = new AimEngine(mode, difficulty);
	}

	@Override
	public String title() {
		return "Aim-Training";
	}

	@Override
	public void start() {
		ClientState.setRepeat(() -> Trainers.start(new AimTrainer(this.mode, this.difficulty, this.seconds)));
	}

	@Override
	public @Nullable AimEngine engine() {
		return this.begun ? this.engine : null;
	}

	@Override
	public long engineTime() {
		return this.clock() - COUNTDOWN;
	}

	@Override
	protected void frame() {
		LocalPlayer player = this.minecraft.player;
		if (player == null) {
			return;
		}
		long clock = this.clock();
		if (clock < COUNTDOWN) {
			int second = (int) ((COUNTDOWN - clock + 999L) / 1000L);
			if (second != this.lastBeep) {
				this.lastBeep = second;
				Sounds.tick(1.0F);
			}
			return;
		}
		long time = clock - COUNTDOWN;
		if (!this.begun) {
			this.begun = true;
			this.engine.begin(player.getEyePosition(), player.getYRot(), player.getXRot(), time);
			Sounds.go();
		}
		if (time >= this.seconds * 1000L) {
			Trainers.stop(true);
			return;
		}
		this.engine.frame(player.getEyePosition(), player.getYRot(), player.getXRot(), time);
	}

	@Override
	public boolean onClick(boolean attack, boolean pressed) {
		LocalPlayer player = this.minecraft.player;
		if (!attack || !pressed || !this.begun || player == null) {
			return true;
		}
		if (!this.mode.clicks()) {
			return true;
		}
		boolean hit = this.engine.click(player.getEyePosition(), player.getYRot(), player.getXRot(), this.engineTime());
		if (hit) {
			Sounds.hit(1.0F + Math.min(this.engine.streak, 10) * 0.04F);
		} else {
			Sounds.miss();
		}
		return true;
	}

	@Override
	public void stop(boolean finished) {
		if (finished) {
			Sounds.done();
			ClientState.onResult(this.result());
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// HUD
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public void renderHud(GuiGraphicsExtractor g) {
		long clock = this.clock();
		if (clock < COUNTDOWN) {
			HudKit.countdown(g, COUNTDOWN - clock, this.mode.label + " · " + this.difficulty.label);
			return;
		}
		long time = clock - COUNTDOWN;
		long left = this.seconds * 1000L - time;
		int cx = g.guiWidth() / 2;
		int y = 8;
		int w = 150;
		HudKit.glass(g, cx - w / 2, y, w, 40);
		String timer = HudKit.time(left);
		Ui.textCentered(g, UiFont.NUMBER, timer, cx, y + 7, left < 5000L ? Theme.RED : 0xFFFFFFFF);
		String detail;
		if (this.mode == AimEngine.Mode.TRACKING) {
			detail = Math.round(this.engine.tracking() * 100.0F) + " % auf dem Ziel";
		} else {
			detail = this.engine.hits + " Treffer  ·  " + Math.round(this.engine.accuracy() * 100.0F) + " %";
		}
		Ui.textCentered(g, UiFont.BODY, detail, cx, y + 27, Theme.MUTED);
		HudKit.progress(g, cx - w / 2 + 8, y + 38, w - 16, time / (this.seconds * 1000.0F), Theme.CYAN);

		// streak and miss feedback near the crosshair
		long sinceMiss = time - this.engine.lastMiss;
		if (sinceMiss < 250L) {
			float alpha = 1.0F - sinceMiss / 250.0F;
			Ui.ring(g, cx, g.guiHeight() / 2, 7, Theme.alpha(Theme.RED, alpha));
		}
		long sinceHit = time - this.engine.lastHit;
		if (this.engine.streak >= 5 && sinceHit < 600L) {
			float alpha = 1.0F - Anim.clamp01((sinceHit - 300L) / 300.0F);
			Ui.textCentered(g, UiFont.BOLD, this.engine.streak + "er Serie", cx, g.guiHeight() / 2 + 14, Theme.alpha(Theme.GOLD, alpha));
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Result
	// ------------------------------------------------------------------------------------------------------------

	private SessionResult result() {
		AimEngine e = this.engine;
		List<Stat> stats = new ArrayList<>();
		String headline;
		boolean success;
		String tip;
		float accuracy = e.accuracy();
		switch (this.mode) {
			case TRACKING -> {
				float tracking = e.tracking();
				stats.add(Stat.high("tracking", "Auf dem Ziel", tracking, "pct"));
				headline = Math.round(tracking * 100.0F) + " % auf dem Ziel";
				success = tracking >= 0.5F;
				tip = tracking < 0.35F
						? "Schau auf das Ziel, nicht auf dein Fadenkreuz, und zieh die Maus gleichmäßig mit statt in kleinen Rucken."
						: tracking < 0.6F
								? "Gut dabei. Bei Richtungswechseln verlierst du das Ziel: reagier auf den Wechsel, nicht vorher raten."
								: "Starkes Tracking. Probier die nächste Stufe, dort strafed das Ziel schneller und springt.";
			}
			case PLACEMENT -> {
				stats.add(Stat.high("score", "Punkte", e.score(), "int"));
				stats.add(Stat.low("vertical", "Ø Höhenabweichung", e.averageVertical(), "deg"));
				stats.add(Stat.low("avg", "Ø Zeit bis Treffer", e.averageTime(), "ms"));
				stats.add(Stat.high("accuracy", "Genauigkeit", accuracy, "pct"));
				stats.add(Stat.info("hits", "Treffer", e.hits, "int"));
				stats.add(Stat.info("timeouts", "Verpasst", e.timeouts, "int"));
				headline = String.format(Locale.GERMANY, "%.1f° neben der Kopfhöhe", e.averageVertical());
				success = e.averageVertical() <= 6.0 && accuracy >= 0.6F;
				tip = e.averageVertical() > 8.0
						? "Dein Fadenkreuz war im Schnitt zu weit über oder unter Kopfhöhe. Halte es auf dem Horizont, dann musst du nur noch seitlich ziehen."
						: "Gute Platzierung. Jetzt Tempo: der erste Zug zum Ziel darf grob sein, die Korrektur macht den Treffer.";
			}
			default -> {
				stats.add(Stat.high("score", "Punkte", e.score(), "int"));
				if (this.mode == AimEngine.Mode.GRIDSHOT) {
					stats.add(Stat.high("hits", "Treffer", e.hits, "int"));
				}
				stats.add(Stat.high("accuracy", "Genauigkeit", accuracy, "pct"));
				stats.add(Stat.low("avg", "Ø Zeit pro Ziel", e.averageTime(), "ms"));
				if (e.fastest != Long.MAX_VALUE) {
					stats.add(Stat.info("fastest", "Schnellster Treffer", e.fastest, "ms"));
				}
				if (this.mode != AimEngine.Mode.GRIDSHOT) {
					stats.add(Stat.info("hits", "Treffer", e.hits, "int"));
					stats.add(Stat.info("timeouts", "Verpasst", e.timeouts, "int"));
				}
				stats.add(Stat.info("streak", "Beste Serie", e.bestStreak, "int"));
				headline = String.format(Locale.GERMANY, "%,d Punkte", e.score());
				success = accuracy >= 0.75F && e.hits > 0;
				tip = accuracy < 0.6F
						? "Viele Fehlschüsse. Klick erst, wenn das Fadenkreuz wirklich im Ziel ist: Genauigkeit zählt bei den Punkten mit."
						: accuracy > 0.92F && e.averageTime() > 700.0
								? "Sehr genau, aber noch vorsichtig. Klick, sobald du im Ziel bist, nicht erst wenn die Maus ganz stillsteht."
								: "Saubere Runde. Für mehr Punkte: plane den Weg zum nächsten Ziel schon, während du das aktuelle triffst.";
			}
		}
		String key = "aim:" + this.mode.name().toLowerCase(Locale.ROOT) + ":" + this.difficulty.ordinal() + ":" + this.seconds;
		return new SessionResult("aim", key, success, headline, tip, stats);
	}
}
