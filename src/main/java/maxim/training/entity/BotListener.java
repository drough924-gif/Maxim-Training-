package maxim.training.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Callbacks from a training bot to the drill that owns it (server side only).
 */
public interface BotListener {
	default void onBotHurt(TrainingBot bot, DamageSource source, float amount) {
	}

	default void onBotDeath(TrainingBot bot, DamageSource source) {
	}

	default void onBotBlocked(TrainingBot bot, LivingEntity attacker) {
	}

	default void onBotShieldDisabled(TrainingBot bot, LivingEntity attacker) {
	}

	default void onBotHitTarget(TrainingBot bot, LivingEntity target, float damage) {
	}
}
