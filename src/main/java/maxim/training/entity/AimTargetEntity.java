package maxim.training.entity;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A floating sphere target for the aim lab. It only ever exists on the client (negative entity
 * ids, never sent to a server), the aim lab moves and removes it.
 */
public class AimTargetEntity extends Entity {
	/** Radius in blocks. */
	public float radius = 0.35F;
	public int color = 0xFF22D3EE;
	/** Ticks since spawn (drives the pop-in animation). */
	public int age;
	/** Counts down after a hit (shrink + flash animation), -1 while alive. */
	public int dying = -1;
	/** 0..1 highlight while the crosshair is on the target (tracking modes). */
	public float highlight;
	public float prevHighlight;
	public Vec3 velocity = Vec3.ZERO;

	public AimTargetEntity(EntityType<? extends AimTargetEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	@Override
	public void tick() {
		this.age++;
		this.prevHighlight = this.highlight;
		if (this.dying >= 0) {
			this.dying++;
		}
		if (this.velocity.lengthSqr() > 0.0) {
			this.setPos(this.position().add(this.velocity));
		}
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160.0 * 160.0;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	public AABB cullingBox() {
		float r = this.radius * 1.4F;
		return new AABB(this.getX() - r, this.getY() - r, this.getZ() - r, this.getX() + r, this.getY() + r, this.getZ() + r);
	}

	/** Ray/sphere test from a point along a normalized direction. Returns the hit distance or -1. */
	public double rayHit(Vec3 origin, Vec3 dir, float radiusScale) {
		Vec3 center = this.position();
		double r = this.radius * radiusScale;
		Vec3 oc = origin.subtract(center);
		double b = oc.dot(dir);
		double c = oc.dot(oc) - r * r;
		double disc = b * b - c;
		if (disc < 0.0) {
			return -1.0;
		}
		double t = -b - Math.sqrt(disc);
		return t >= 0.0 ? t : (-b + Math.sqrt(disc) >= 0.0 ? 0.0 : -1.0);
	}
}
