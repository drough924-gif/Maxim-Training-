package maxim.training.client.train;

import maxim.training.client.hud.TrainingHud;
import maxim.training.client.ui.Gfx;
import net.minecraft.sounds.SoundEvents;

/** The "3, 2, 1" before a training, with a tick per number and a chime at the start. */
public final class Countdown {
	private static final long MS = 1_000_000L;
	private final int from;
	private final long stepMs;
	private long start;
	private int last = -1;

	public Countdown(int from, long stepMs) {
		this.from = from;
		this.stepMs = stepMs;
	}

	public void restart(long now) {
		this.start = now;
		this.last = -1;
	}

	/** Plays the ticks; returns true once the countdown is over. */
	public boolean update(long now) {
		long elapsed = (now - this.start) / MS;
		int n = this.from - (int) (elapsed / this.stepMs);
		if (n >= 1 && n != this.last) {
			this.last = n;
			Sfx.play(SoundEvents.NOTE_BLOCK_HAT, 1.0F, 0.6F);
		}
		if (elapsed >= this.stepMs * this.from) {
			if (this.last != 0) {
				this.last = 0;
				Sfx.play(SoundEvents.NOTE_BLOCK_PLING, 1.5F, 0.5F);
			}
			return true;
		}
		return false;
	}

	public void render(Gfx g, long now, String caption, int accent) {
		TrainingHud.countdown(g, (now - this.start) / MS, this.stepMs, this.from, caption, accent);
	}
}
