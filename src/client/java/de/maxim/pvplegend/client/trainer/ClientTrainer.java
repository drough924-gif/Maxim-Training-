package de.maxim.pvplegend.client.trainer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * A trainer that runs entirely on the client (aim, sensitivity finder, hotbar). It has its own clock that stops
 * while a screen (pause menu, chat) is open, so pausing never costs time or points.
 */
public abstract class ClientTrainer {
	protected final Minecraft minecraft = Minecraft.getInstance();
	private long clock;
	private long lastFrame;
	private boolean paused;

	/** Name shown in the HUD and on the stop hint. */
	public abstract String title();

	public void start() {
	}

	/** Called 20 times per second while not paused. */
	public void tick() {
	}

	/** Called every frame while not paused (smooth motion, sampling). */
	protected void frame() {
	}

	/** Cleanup; {@code finished} is false when the trainer was cancelled. */
	public void stop(boolean finished) {
	}

	public void renderHud(GuiGraphicsExtractor g) {
	}

	/** Attack (left) or use (right) click while playing. Return true to swallow it. */
	public boolean onClick(boolean attack, boolean pressed) {
		return false;
	}

	/** A hotbar key (0..8) was pressed. */
	public void onHotbarKey(int slot) {
	}

	/** Milliseconds this trainer has been running, without pauses. */
	public final long clock() {
		return this.clock;
	}

	public final boolean paused() {
		return this.paused;
	}

	final void advance() {
		long now = Util.getMillis();
		long delta = this.lastFrame == 0L ? 0L : Math.min(250L, now - this.lastFrame);
		this.lastFrame = now;
		this.paused = this.minecraft.gui.screen() != null || !this.minecraft.isWindowActive();
		if (!this.paused) {
			this.clock += delta;
			this.frame();
		}
	}
}
