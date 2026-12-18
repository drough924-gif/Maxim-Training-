package de.maxim.pvplegend.client.trainer;

import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.TrainingClient;
import de.maxim.pvplegend.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/** Runs at most one client trainer at a time and feeds it input. */
public final class Trainers {
	private static @Nullable ClientTrainer active;

	private Trainers() {
	}

	public static void start(ClientTrainer trainer) {
		stop(false);
		if (ClientState.serverTraining()) {
			TrainingClient.stop();
		}
		active = trainer;
		trainer.start();
	}

	/** Ends the running trainer; {@code finished} means it ran to its end (results are shown). */
	public static void stop(boolean finished) {
		ClientTrainer trainer = active;
		active = null;
		if (trainer != null) {
			trainer.stop(finished);
		}
	}

	/** Cancels by key or button and tells the player. */
	public static void cancel() {
		if (active != null) {
			String title = active.title();
			stop(false);
			ClientState.toast(title + " beendet", "Abgebrochen, nichts wurde gewertet.", Theme.MUTED);
		}
	}

	public static boolean running() {
		return active != null;
	}

	public static @Nullable ClientTrainer active() {
		return active;
	}

	public static void tick(Minecraft minecraft) {
		ClientTrainer trainer = active;
		if (trainer == null) {
			return;
		}
		if (minecraft.player == null || minecraft.level == null) {
			stop(false);
			return;
		}
		if (!trainer.paused()) {
			trainer.tick();
		}
	}

	/** Called once per rendered frame. */
	public static void frame() {
		ClientTrainer trainer = active;
		if (trainer != null && Minecraft.getInstance().player != null) {
			trainer.advance();
		}
	}

	public static void renderHud(GuiGraphicsExtractor g) {
		ClientTrainer trainer = active;
		if (trainer != null) {
			trainer.renderHud(g);
		}
	}

	/** From the mouse mixin: true swallows the click. */
	public static boolean onClick(boolean attack, boolean pressed) {
		ClientTrainer trainer = active;
		return trainer != null && !trainer.paused() && trainer.onClick(attack, pressed);
	}

	/** From the keyboard/mouse mixins. */
	public static void onHotbarKey(int slot) {
		ClientTrainer trainer = active;
		if (trainer != null && !trainer.paused()) {
			trainer.onHotbarKey(slot);
		}
	}
}
