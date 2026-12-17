package maxim.training.client.train;

import com.mojang.text2speech.Narrator;
import maxim.training.MaximTraining;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/**
 * Speaks prompts with the system voice (the same engine as the Minecraft narrator), independent of
 * the narrator setting. Created lazily on the client thread and used only there.
 */
public final class Voice {
	private static @Nullable Narrator narrator;
	private static boolean failed;

	private Voice() {
	}

	/** Says {@code text} right away, cutting off whatever was being said. */
	public static void say(String text) {
		Narrator n = narrator();
		if (n == null || text.isEmpty()) {
			return;
		}
		float volume = Minecraft.getInstance().options.getFinalSoundSourceVolume(SoundSource.VOICE);
		if (volume <= 0.0F) {
			return;
		}
		try {
			n.clear();
			n.say(text, true, volume);
		} catch (Throwable t) {
			MaximTraining.LOGGER.warn("Sprachausgabe fehlgeschlagen", t);
			failed = true;
		}
	}

	/** Creates the narrator ahead of time so the first prompt is not delayed. */
	public static void warmUp() {
		narrator();
	}

	/** True when this system can speak at all. */
	public static boolean available() {
		Narrator n = narrator();
		return n != null && n.active();
	}

	public static void stop() {
		if (narrator != null) {
			try {
				narrator.clear();
			} catch (Throwable ignored) {
				// nothing to stop
			}
		}
	}

	public static void shutdown() {
		if (narrator != null) {
			try {
				narrator.destroy();
			} catch (Throwable ignored) {
				// shutting down anyway
			}
			narrator = null;
		}
	}

	private static @Nullable Narrator narrator() {
		if (narrator == null && !failed) {
			try {
				narrator = Narrator.getNarrator();
			} catch (Throwable t) {
				MaximTraining.LOGGER.warn("Keine Sprachausgabe verfügbar", t);
				failed = true;
			}
		}
		return narrator != null && narrator.active() ? narrator : null;
	}
}
