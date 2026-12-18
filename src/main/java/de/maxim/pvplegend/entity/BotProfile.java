package de.maxim.pvplegend.entity;

import de.maxim.pvplegend.common.Difficulty;

/**
 * How well a bot plays. Every value is interpolated between "Anfänger" and "Legende" so each difficulty step
 * feels clearly harder: faster aim, less aim error, shorter reaction time, fuller hits and more techniques.
 *
 * @param reach           maximum attack distance in blocks (players: 3.0)
 * @param minCharge       minimum attack charge before swinging (1.0 = always full strength)
 * @param chargeJitter    random extra wait per swing, as a fraction of the attack delay
 * @param aimSpeed        maximum rotation in degrees per tick
 * @param aimSmooth       fraction of the remaining angle covered per tick
 * @param aimError        size of the wandering aim error in degrees
 * @param reactionTicks   how many ticks old the target position is that the bot "sees"
 * @param lead            how many ticks of target movement the bot predicts
 * @param strafeSkill     0 = runs straight at you, 1 = strafes constantly and unpredictably
 * @param sprintChance    chance to sprint while approaching
 * @param wtapChance      chance to W-tap (release forward) after a sprint hit
 * @param stapChance      chance to S-tap (step back) after a hit
 * @param critChance      chance to go for a jump crit when the next hit is ready
 * @param jumpResetChance chance to jump right after taking a hit to cancel knockback
 * @param blockSkill      how often the bot raises its shield against a charged hit
 * @param healThreshold   health (incl. absorption) below which the bot heals
 * @param totemSwapTicks  ticks until a popped totem is replaced
 * @param maceSkill       chance per opportunity to wind-charge jump for a mace smash
 */
public record BotProfile(
		Difficulty difficulty,
		float reach,
		float minCharge,
		float chargeJitter,
		float aimSpeed,
		float aimSmooth,
		float aimError,
		int reactionTicks,
		float lead,
		float strafeSkill,
		float sprintChance,
		float wtapChance,
		float stapChance,
		float critChance,
		float jumpResetChance,
		float blockSkill,
		float healThreshold,
		int totemSwapTicks,
		float maceSkill) {

	public static BotProfile of(Difficulty difficulty) {
		float t = difficulty.t();
		return new BotProfile(
				difficulty,
				lerp(t, 2.55F, 3.0F),
				lerp(t, 0.55F, 0.95F),
				lerp(t, 0.30F, 0.03F),
				lerp(t, 8.0F, 42.0F),
				lerp(t, 0.28F, 0.78F),
				lerp(t, 9.0F, 0.8F),
				Math.round(lerp(t, 8.0F, 1.0F)),
				lerp(t, 0.0F, 1.2F),
				lerp(t, 0.05F, 1.0F),
				lerp(t, 0.55F, 1.0F),
				lerp(t, 0.0F, 0.85F),
				lerp(t, 0.0F, 0.30F),
				lerp(t, 0.0F, 0.45F),
				lerp(t, 0.0F, 0.75F),
				lerp(t, 0.0F, 0.85F),
				lerp(t, 5.0F, 11.0F),
				Math.round(lerp(t, 30.0F, 3.0F)),
				lerp(t, 0.0F, 0.55F));
	}

	private static float lerp(float t, float a, float b) {
		return a + (b - a) * t;
	}
}
