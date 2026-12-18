package de.maxim.pvplegend.client.trainer;

import com.mojang.text2speech.Narrator;
import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.client.data.Config;
import org.jspecify.annotations.Nullable;

/**
 * Spoken callouts through the system text-to-speech (the same engine as Minecraft's narrator), independent of the
 * narrator setting, so the hotbar trainer can talk without narrating every menu.
 */
public final class Voice {
	private static @Nullable Narrator narrator;
	private static boolean failed;

	private Voice() {
	}

	public static boolean available() {
		Narrator voice = get();
		return voice != null && voice.active();
	}

	public static void say(String text) {
		if (!Config.get().voice) {
			return;
		}
		Narrator voice = get();
		if (voice != null) {
			try {
				voice.say(text, true, 1.0F);
			} catch (Throwable t) {
				PvpLegend.LOG.debug("Sprachausgabe fehlgeschlagen", t);
			}
		}
	}

	public static void clear() {
		if (narrator != null) {
			try {
				narrator.clear();
			} catch (Throwable ignored) {
			}
		}
	}

	public static void shutdown() {
		if (narrator != null) {
			try {
				narrator.destroy();
			} catch (Throwable ignored) {
			}
			narrator = null;
		}
	}

	private static @Nullable Narrator get() {
		if (narrator == null && !failed) {
			try {
				narrator = Narrator.getNarrator();
			} catch (Throwable t) {
				failed = true;
				PvpLegend.LOG.info("Keine Sprachausgabe verfügbar: {}", t.getMessage());
			}
		}
		return narrator;
	}
}
