package maxim.training.client.mods;

import maxim.training.client.mods.list.HitParticlesMod;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Follows the player's fights for the combat mods: which hits really landed (the target starts its hurt animation),
 * the reach of each landed hit, the combo and the last target.
 */
public final class CombatTracker {
	/** How long a hit may take to show on the target. */
	private static final long LAND_WINDOW = 350L;
	private static final long COMBO_TIMEOUT = 2500L;
	private static final long TARGET_TIMEOUT = 5000L;

	private static @Nullable LivingEntity pending;
	private static long pendingAt;
	private static int pendingHurt;
	private static double pendingReach;

	private static @Nullable LivingEntity target;
	private static long targetAt;

	private static int combo;
	private static int bestCombo;
	private static long lastHitAt;
	private static double lastReach = -1.0;
	private static int ownHurt;

	private CombatTracker() {
	}

	public static void init() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && entity instanceof LivingEntity living && player == Minecraft.getInstance().player) {
				onAttack(player, living);
			}
			return InteractionResult.PASS;
		});
	}

	private static void onAttack(Player player, LivingEntity entity) {
		pending = entity;
		pendingAt = System.currentTimeMillis();
		pendingHurt = entity.hurtTime;
		pendingReach = reach(player, entity);
		target = entity;
		targetAt = pendingAt;
	}

	/** Distance from the eyes to the nearest point of the target's hitbox, the way servers check reach. */
	public static double reach(Player player, LivingEntity entity) {
		Vec3 eye = player.getEyePosition();
		AABB box = entity.getBoundingBox();
		double x = Math.clamp(eye.x, box.minX, box.maxX);
		double y = Math.clamp(eye.y, box.minY, box.maxY);
		double z = Math.clamp(eye.z, box.minZ, box.maxZ);
		return eye.distanceTo(new Vec3(x, y, z));
	}

	public static void tick(Minecraft mc) {
		LocalPlayer player = mc.player;
		long now = System.currentTimeMillis();
		if (player == null) {
			pending = null;
			target = null;
			combo = 0;
			return;
		}
		// taking a hit ends the combo
		if (player.hurtTime > ownHurt) {
			combo = 0;
		}
		ownHurt = player.hurtTime;

		LivingEntity hit = pending;
		if (hit != null) {
			if (hit.hurtTime > pendingHurt) {
				combo++;
				bestCombo = Math.max(bestCombo, combo);
				lastHitAt = now;
				lastReach = pendingReach;
				targetAt = now;
				pending = null;
				HitParticlesMod.onLanded(hit);
			} else if (now - pendingAt > LAND_WINDOW || hit.isRemoved()) {
				pending = null;
			} else {
				pendingHurt = Math.min(pendingHurt, hit.hurtTime);
			}
		}
		if (combo > 0 && now - lastHitAt > COMBO_TIMEOUT) {
			combo = 0;
		}
		LivingEntity t = target;
		if (t != null && (t.isRemoved() || now - targetAt > TARGET_TIMEOUT)) {
			target = null;
		}
	}

	public static int combo() {
		return combo;
	}

	public static int bestCombo() {
		return bestCombo;
	}

	/** Reach of the last landed hit in blocks, or -1. */
	public static double lastReach() {
		return lastReach;
	}

	public static long lastHitAt() {
		return lastHitAt;
	}

	/** The entity fought last, while the fight is fresh. */
	public static @Nullable LivingEntity target() {
		return target;
	}

	/** 1 right after the last action against the target, falling to 0 when it times out. */
	public static float targetFreshness() {
		long age = System.currentTimeMillis() - targetAt;
		return age >= TARGET_TIMEOUT ? 0.0F : 1.0F - Math.max(0.0F, age - (TARGET_TIMEOUT - 600L)) / 600.0F;
	}
}
