package maxim.training.client.train;

import com.mojang.blaze3d.platform.InputConstants;
import maxim.training.client.ui.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/**
 * A training that runs fully on the client (hotbar trainer, aim lab, sens finder, ...), so it
 * works in single player and on every server alike.
 */
public abstract class Session {
	protected final Minecraft mc = Minecraft.getInstance();
	protected int ticks;
	private boolean done;

	/** Shown in the HUD and the result. */
	public abstract String title();

	public void start() {
	}

	public void tick() {
		this.ticks++;
	}

	/** A key or mouse button press in game, with its exact time. */
	public void onKeyClick(InputConstants.Key key, long nanos) {
	}

	/** Draws the session HUD (pixel space). */
	public void renderHud(Gfx g, float partialTick) {
	}

	/** Called once when the session ends, finished or aborted. */
	public void stop(boolean aborted) {
	}

	/** True while left/right clicks should not reach the world. */
	public boolean blocksAttack() {
		return false;
	}

	/** True when the session wants the crosshair hidden (it draws its own). */
	public boolean hidesCrosshair() {
		return false;
	}

	/** Plays a sound that ignores the world position (always at full volume for the player). */
	protected final void play(Holder<SoundEvent> sound, float pitch, float volume) {
		Sfx.play(sound, pitch, volume);
	}

	protected final void play(SoundEvent sound, float pitch, float volume) {
		Sfx.play(sound, pitch, volume);
	}

	/**
	 * True when the stop key should end the session with a result instead of cancelling it
	 * (open ended trainings like free bot tracking).
	 */
	public boolean finishOnStop() {
		return false;
	}

	protected final void finish() {
		this.done = true;
	}

	public final boolean isDone() {
		return this.done;
	}
}
