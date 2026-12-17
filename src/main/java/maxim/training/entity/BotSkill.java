package maxim.training.entity;

import maxim.training.core.Difficulty;

/**
 * All tuning values of a training bot for one difficulty level.
 *
 * @param reactionTicks  delay before the bot reacts to new situations
 * @param turnSpeed      max rotation per tick in degrees
 * @param aimError       random aim offset in degrees
 * @param reach          attack reach in blocks (vanilla max is 3.0)
 * @param cooldownMin    min fraction of the attack cooldown the bot waits before swinging
 * @param cooldownMax    max fraction of the attack cooldown
 * @param strafe         strafe intensity 0..1
 * @param strafeSwitch   average ticks between strafe direction changes
 * @param wTapChance     chance to W-tap after a hit
 * @param critChance     chance to go for a jump crit
 * @param jumpReset      chance to jump-reset when hit
 * @param blockChance    chance to raise the shield when the player threatens a hit
 * @param healAt         health at which the bot heals (gapple / pot)
 * @param speed          movement speed multiplier
 * @param spacing        preferred distance to the target while fighting
 */
public record BotSkill(
	int reactionTicks,
	float turnSpeed,
	float aimError,
	float reach,
	float cooldownMin,
	float cooldownMax,
	float strafe,
	int strafeSwitch,
	float wTapChance,
	float critChance,
	float jumpReset,
	float blockChance,
	float healAt,
	float speed,
	float spacing
) {
	public static BotSkill of(Difficulty d) {
		return switch (d) {
			case BEGINNER -> new BotSkill(11, 9f, 10f, 2.45f, 1.15f, 1.9f, 0.0f, 40, 0.0f, 0.0f, 0.0f, 0.10f, 5f, 0.82f, 1.8f);
			case EASY -> new BotSkill(8, 14f, 7f, 2.6f, 1.0f, 1.5f, 0.25f, 32, 0.1f, 0.05f, 0.05f, 0.20f, 7f, 0.9f, 2.0f);
			case MEDIUM -> new BotSkill(6, 20f, 4.5f, 2.8f, 0.95f, 1.25f, 0.55f, 26, 0.35f, 0.15f, 0.2f, 0.35f, 8f, 0.97f, 2.3f);
			case HARD -> new BotSkill(4, 30f, 2.6f, 2.9f, 0.92f, 1.08f, 0.8f, 20, 0.6f, 0.3f, 0.45f, 0.5f, 9f, 1.0f, 2.55f);
			case ULTRA -> new BotSkill(3, 45f, 1.5f, 2.97f, 0.9f, 1.0f, 0.95f, 15, 0.8f, 0.42f, 0.7f, 0.65f, 10f, 1.0f, 2.75f);
			case LEGEND -> new BotSkill(1, 65f, 0.8f, 3.0f, 0.9f, 0.96f, 1.0f, 11, 0.95f, 0.55f, 0.85f, 0.8f, 11f, 1.03f, 2.85f);
		};
	}
}
