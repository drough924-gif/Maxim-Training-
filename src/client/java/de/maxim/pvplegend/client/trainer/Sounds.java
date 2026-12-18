package de.maxim.pvplegend.client.trainer;

import de.maxim.pvplegend.client.data.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Short feedback sounds for the trainers (can be switched off in the settings). */
public final class Sounds {
	private Sounds() {
	}

	public static void hit(float pitch) {
		play(Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), pitch, 0.35F);
	}

	public static void miss() {
		play(SoundEvents.NOTE_BLOCK_BASS, 0.6F, 0.35F);
	}

	public static void tick(float pitch) {
		play(SoundEvents.NOTE_BLOCK_HAT, pitch, 0.4F);
	}

	public static void go() {
		play(SoundEvents.NOTE_BLOCK_PLING, 1.5F, 0.45F);
	}

	public static void done() {
		play(Holder.direct(SoundEvents.PLAYER_LEVELUP), 1.2F, 0.35F);
	}

	public static void play(Holder<SoundEvent> sound, float pitch, float volume) {
		if (Config.get().sounds) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
		}
	}
}
