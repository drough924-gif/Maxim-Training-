package de.maxim.pvplegend.training;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Looks at every melee hit of the player the way a coach would: was the attack fully charged, was it a crit, was it
 * a sprint hit (which needs a W-tap or S-tap before the next one), how long was the combo.
 */
final class HitTracker {
	/** What a single landed hit was. */
	enum Quality {
		CRIT,
		SPRINT,
		CLEAN,
		EARLY
	}

	int attacks;
	int hits;
	int crits;
	int sprintHits;
	int earlyHits;
	int combo;
	int bestCombo;
	float damage;
	float lastCharge = 1.0F;

	private boolean pendingCrit;
	private boolean pendingSprint;
	private int pendingTick = -1;

	/** Call when the player starts an attack (before vanilla applies it). */
	void beforeAttack(ServerPlayer player, Entity target, int tick) {
		this.attacks++;
		this.lastCharge = player.getAttackStrengthScale(0.5F);
		boolean full = this.lastCharge > 0.9F;
		this.pendingSprint = full && player.isSprinting();
		this.pendingCrit = full && player.fallDistance > 0.0 && !player.onGround() && !player.onClimbable() && !player.isInWater()
				&& !player.isMobilityRestricted() && !player.isPassenger() && target instanceof LivingEntity && !player.isSprinting();
		this.pendingTick = tick;
	}

	/** Call when a melee hit of the player really did damage. */
	Quality landed(float healthLost, int tick) {
		this.hits++;
		this.damage += healthLost;
		this.combo++;
		this.bestCombo = Math.max(this.bestCombo, this.combo);
		if (this.pendingTick != tick) {
			return Quality.CLEAN;
		}
		this.pendingTick = -1;
		if (this.lastCharge <= 0.9F) {
			this.earlyHits++;
			return Quality.EARLY;
		}
		if (this.pendingCrit) {
			this.crits++;
			return Quality.CRIT;
		}
		if (this.pendingSprint) {
			this.sprintHits++;
			return Quality.SPRINT;
		}
		return Quality.CLEAN;
	}

	/** The player got hit: the combo is over. */
	void comboBroken() {
		this.combo = 0;
	}

	float ratio(int part) {
		return this.hits == 0 ? 0.0F : part / (float) this.hits;
	}
}
