package de.maxim.pvplegend.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Callbacks from a bot to the training session that owns it. All calls happen on the server thread. */
public interface BotListener {
	default void onBotTick(PvpBot bot) {
	}

	/**
	 * The bot was hit. {@code healthLost} is the health (including absorption) the hit really took, after armor,
	 * enchantments and blocking. Targets report every hit with 0.
	 */
	default void onBotHurt(PvpBot bot, DamageSource source, float healthLost) {
	}

	default void onBotHitTarget(PvpBot bot, LivingEntity target, float damage, boolean crit) {
	}

	default void onBotDeath(PvpBot bot, DamageSource source) {
	}

	default void onBotShieldDisabled(PvpBot bot, LivingEntity attacker) {
	}

	default void onBotTotemPop(PvpBot bot) {
	}
}
