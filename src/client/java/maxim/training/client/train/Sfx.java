package maxim.training.client.train;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** Sounds of the trainings, played without a world position (always at full volume). */
public final class Sfx {
	private Sfx() {
	}

	public static void play(Holder<SoundEvent> sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	public static void play(SoundEvent sound, float pitch, float volume) {
		play(Holder.direct(sound), pitch, volume);
	}
}
