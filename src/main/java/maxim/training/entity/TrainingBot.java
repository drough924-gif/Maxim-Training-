package maxim.training.entity;

import maxim.training.MaximTraining;
import maxim.training.core.Difficulty;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A player-shaped training bot.
 * <p>
 * Server side it fights (or poses as a target) inside drills. With {@link #setClientOnly} it runs
 * fully on the client, invisible for everybody else, which powers the crosshair/tracking bots
 * that work on every server.
 */
public class TrainingBot extends Avatar {
	/** Swapped by the client entrypoint so client worlds get the renderable subclass. */
	public static EntityType.EntityFactory<TrainingBot> factory = TrainingBot::new;

	public static final ResourceKey<DamageType> BOT_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, MaximTraining.id("bot_attack"));
	private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(TrainingBot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_COLOR = SynchedEntityData.defineId(TrainingBot.class, EntityDataSerializers.INT);

	public enum Behavior {
		/** Fights the target like a real player. */
		FIGHTER,
		/** Keeps the shield up, drops it now and then (shield stun drill). */
		SHIELD_WALL,
		/** Strafes left/right around an anchor (bow drill). */
		MOVING_TARGET,
		/** Stands still and faces the target. */
		STATIC_DUMMY,
		/** Client-only: runs, strafes and jumps around the player (tracking drill). */
		TRACKER
	}

	protected Behavior behavior = Behavior.STATIC_DUMMY;
	protected Difficulty difficulty = Difficulty.MEDIUM;
	protected BotSkill skill = BotSkill.of(Difficulty.MEDIUM);
	protected @Nullable LivingEntity target;
	protected @Nullable BotListener listener;
	private boolean clientOnly;
	private @Nullable Vec3 anchor;

	// --- AI state ---
	private int ticksSinceAttack = 100;
	private int nextAttackDelay = 12;
	private int reaction;
	private int strafeDir = 1;
	private int strafeTimer;
	private int wTapTimer;
	private boolean planCrit;
	private int shieldUpTimer;
	private int shieldCooldown;
	private int shieldDisabledTimer;
	private int healCooldown;
	private int healItems;
	private ItemStack healItem = ItemStack.EMPTY;
	private ItemStack storedMainHand = ItemStack.EMPTY;
	private boolean eating;
	private boolean jumpReset;
	private float noiseYaw;
	private float noisePitch;
	private int noiseTimer;
	private int jumpTimer;
	private float moveSpeedScale = 1.0F;

	public TrainingBot(EntityType<? extends TrainingBot> type, Level level) {
		super(type, level);
		this.setMainArm(Avatar.DEFAULT_MAIN_HAND);
		this.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return LivingEntity.createLivingAttributes()
			.add(Attributes.MAX_HEALTH, 20.0)
			.add(Attributes.ATTACK_DAMAGE, 1.0)
			.add(Attributes.MOVEMENT_SPEED, 0.1F)
			.add(Attributes.ATTACK_SPEED, 4.0)
			.add(Attributes.ENTITY_INTERACTION_RANGE, 3.0);
	}

	// ------------------------------------------------------------------ setup

	public TrainingBot configure(Behavior behavior, Difficulty difficulty) {
		this.behavior = behavior;
		this.difficulty = difficulty;
		this.skill = BotSkill.of(difficulty);
		this.reaction = this.skill.reactionTicks() + 20;
		return this;
	}

	public void setTarget(@Nullable LivingEntity target) {
		this.target = target;
	}

	public @Nullable LivingEntity getTarget() {
		return this.target;
	}

	public void setListener(@Nullable BotListener listener) {
		this.listener = listener;
	}

	public void setAnchor(@Nullable Vec3 anchor) {
		this.anchor = anchor;
	}

	public void setHealItems(ItemStack item, int count) {
		this.healItem = item.copyWithCount(1);
		this.healItems = count;
	}

	public void setMoveSpeedScale(float scale) {
		this.moveSpeedScale = scale;
	}

	public Behavior getBehavior() {
		return this.behavior;
	}

	public Difficulty getDifficulty() {
		return this.difficulty;
	}

	public void setSkin(int skin) {
		this.entityData.set(DATA_SKIN, skin);
	}

	public int getSkinIndex() {
		return this.entityData.get(DATA_SKIN);
	}

	/** Accent colour of the bot (name tag, outline in the HUD). */
	public void setAccentColor(int argb) {
		this.entityData.set(DATA_COLOR, argb);
	}

	public int getAccentColor() {
		return this.entityData.get(DATA_COLOR);
	}

	public void setClientOnly(boolean clientOnly) {
		this.clientOnly = clientOnly;
	}

	public boolean isClientOnly() {
		return this.clientOnly;
	}

	public boolean isShieldDisabled() {
		return this.shieldDisabledTimer > 0;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(DATA_SKIN, 0);
		entityData.define(DATA_COLOR, 0xFFF43F5E);
	}

	@Override
	public ResolvableProfile getProfile() {
		return Mannequin.DEFAULT_PROFILE;
	}

	@Override
	protected boolean isLocalClientAuthoritative() {
		return this.clientOnly || super.isLocalClientAuthoritative();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return !this.clientOnly && super.isPickable();
	}

	@Override
	public boolean isPushable() {
		return !this.clientOnly && super.isPushable();
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
	}

	// ------------------------------------------------------------------ combat plumbing

	@Override
	public DamageSource createDamageSource() {
		return new DamageSource(this.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BOT_DAMAGE), this);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt) {
			if (this.listener != null) {
				this.listener.onBotHurt(this, source, damage);
			}
			if (source.getEntity() == this.target && this.onGround() && this.random.nextFloat() < this.skill.jumpReset()) {
				this.jumpReset = true;
			}
			// react faster once the fight is on
			this.reaction = Math.min(this.reaction, this.skill.reactionTicks());
		}
		return hurt;
	}

	@Override
	protected void blockUsingItem(ServerLevel level, LivingEntity attacker, DamageSource source, float damage, boolean fullyBlocked) {
		super.blockUsingItem(level, attacker, source, damage, fullyBlocked);
		ItemStack blocking = this.getItemBlockingWith();
		BlocksAttacks blocksAttacks = blocking != null ? blocking.get(DataComponents.BLOCKS_ATTACKS) : null;
		float seconds = attacker.getSecondsToDisableBlocking();
		if (seconds > 0.0F && blocksAttacks != null && blocking != null) {
			blocksAttacks.disable(level, this, seconds, blocking);
			this.shieldDisabledTimer = Math.round(seconds * 20.0F);
			this.shieldUpTimer = 0;
			if (this.listener != null) {
				this.listener.onBotShieldDisabled(this, attacker);
			}
		} else if (this.listener != null) {
			this.listener.onBotBlocked(this, attacker);
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.listener != null && !this.level().isClientSide()) {
			this.listener.onBotDeath(this, source);
		}
	}

	@Override
	protected boolean shouldDropLoot(ServerLevel level) {
		return false;
	}

	@Override
	protected void dropEquipment(ServerLevel level) {
	}

	@Override
	protected int getBaseExperienceReward(ServerLevel level) {
		return 0;
	}

	@Override
	protected @Nullable SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	@Override
	public LivingEntity.Fallsounds getFallSounds() {
		return new LivingEntity.Fallsounds(SoundEvents.PLAYER_SMALL_FALL, SoundEvents.PLAYER_BIG_FALL);
	}

	@Override
	protected float getFlyingSpeed() {
		return this.isSprinting() ? 0.026F : 0.02F;
	}

	@Override
	public @Nullable Component belowNameDisplay() {
		float hp = this.getHealth() + this.getAbsorptionAmount();
		return Component.literal(String.format(java.util.Locale.ROOT, "\u2764 %.1f", hp / 2.0F)).withColor(0xFFFF5E6C);
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void aiStep() {
		if (this.clientOnly && this.level().isClientSide()) {
			this.runAi();
		}
		super.aiStep();
	}

	@Override
	protected void serverAiStep() {
		super.serverAiStep();
		this.runAi();
	}

	@Override
	public void tick() {
		super.tick();
		if (this.shieldDisabledTimer > 0) {
			this.shieldDisabledTimer--;
		}
		if (this.eating && !this.isUsingItem()) {
			this.eating = false;
			if (!this.storedMainHand.isEmpty()) {
				this.setItemSlot(EquipmentSlot.MAINHAND, this.storedMainHand);
				this.storedMainHand = ItemStack.EMPTY;
			}
		}
	}

	private void runAi() {
		this.xxa = 0.0F;
		this.zza = 0.0F;
		this.setJumping(false);
		float base = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.skill.speed() * this.moveSpeedScale;
		this.setSpeed(this.isUsingItem() ? base * 0.35F : base);
		this.ticksSinceAttack++;
		if (this.reaction > 0) {
			this.reaction--;
		}
		if (this.healCooldown > 0) {
			this.healCooldown--;
		}
		if (this.shieldCooldown > 0) {
			this.shieldCooldown--;
		}
		this.updateAimNoise();

		switch (this.behavior) {
			case FIGHTER -> this.fighterAi();
			case SHIELD_WALL -> this.shieldWallAi();
			case MOVING_TARGET -> this.movingTargetAi();
			case STATIC_DUMMY -> this.staticAi();
			case TRACKER -> this.trackerAi();
		}

		if (this.jumpReset) {
			this.jumpReset = false;
			this.setJumping(true);
		}
		if (this.horizontalCollision && this.onGround() && (this.zza != 0.0F || this.xxa != 0.0F)) {
			this.setJumping(true);
		}
	}

	private void updateAimNoise() {
		if (--this.noiseTimer <= 0) {
			this.noiseTimer = 6 + this.random.nextInt(10);
			float err = this.skill.aimError();
			this.noiseYaw = (this.random.nextFloat() * 2.0F - 1.0F) * err;
			this.noisePitch = (this.random.nextFloat() * 2.0F - 1.0F) * err * 0.6F;
		}
	}

	/** Rotates the head/body towards a point with the bot's turn speed and aim error. */
	protected void lookTowards(Vec3 point, float maxTurn, boolean noisy) {
		Vec3 eye = this.getEyePosition();
		double dx = point.x - eye.x;
		double dy = point.y - eye.y;
		double dz = point.z - eye.z;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		float wantYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
		float wantPitch = (float) (-(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG));
		if (noisy) {
			wantYaw += this.noiseYaw;
			wantPitch += this.noisePitch;
		}
		float yaw = Mth.approachDegrees(this.getYRot(), wantYaw, maxTurn);
		float pitch = Mth.approachDegrees(this.getXRot(), Math.clamp(wantPitch, -90.0F, 90.0F), maxTurn);
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.setYHeadRot(yaw);
	}

	private boolean validTarget() {
		return this.target != null && this.target.isAlive() && !this.target.isSpectator()
			&& this.target.level() == this.level() && this.distanceToSqr(this.target) < 64.0 * 64.0;
	}

	// --- FIGHTER --------------------------------------------------------------------------------

	private void fighterAi() {
		if (!this.validTarget()) {
			this.lowerShield();
			return;
		}
		LivingEntity t = this.target;
		Vec3 aimPoint = t.position().add(0.0, t.getBbHeight() * 0.62, 0.0);
		this.lookTowards(aimPoint, this.skill.turnSpeed(), true);
		if (this.reaction > 0) {
			return;
		}

		double dist = Math.sqrt(this.distanceToSqr(t));

		// healing has priority when low and safe-ish
		if (!this.eating && this.healItems > 0 && this.healCooldown <= 0 && this.getHealth() <= this.skill.healAt()) {
			this.heal();
		}
		if (this.eating) {
			this.zza = -0.6F;
			this.xxa = this.strafeDir * 0.8F;
			this.tickStrafe();
			return;
		}

		// shield handling
		boolean hasShield = this.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
		if (hasShield) {
			this.updateShield(t, dist);
		}
		if (this.isUsingItem() && this.isBlocking()) {
			// strafe slowly behind the shield
			this.zza = dist > 3.2 ? 0.7F : 0.0F;
			this.xxa = this.strafeDir * 0.6F;
			this.tickStrafe();
			return;
		}

		// movement: chase, keep spacing, strafe
		boolean wTapping = this.wTapTimer > 0;
		if (wTapping) {
			this.wTapTimer--;
			this.zza = 0.0F;
			this.setSprinting(false);
		} else if (dist > this.skill.spacing() + 0.15) {
			this.zza = 1.0F;
			this.setSprinting(!this.planCrit);
		} else if (dist < this.skill.spacing() - 0.6) {
			this.zza = -0.4F;
			this.setSprinting(false);
		} else {
			this.zza = 0.35F;
			this.setSprinting(!this.planCrit);
		}
		if (dist < 6.0) {
			this.xxa = this.strafeDir * this.skill.strafe();
			this.tickStrafe();
		}

		// jump when the target is above us or when we go for a crit
		if (t.getY() > this.getY() + 0.6 && dist < 4.0 && this.onGround()) {
			this.setJumping(true);
		}
		float attackDelay = this.attackDelayTicks();
		if (this.onGround() && !this.planCrit && dist < 3.6 && this.ticksSinceAttack >= attackDelay - 7
			&& this.random.nextFloat() < this.skill.critChance()) {
			this.planCrit = true;
			this.setSprinting(false);
			this.setJumping(true);
		}

		// attack
		if (this.ticksSinceAttack >= this.nextAttackDelay) {
			boolean critWindow = !this.planCrit || (!this.onGround() && this.getDeltaMovement().y < -0.05);
			if (critWindow && this.canHit(t)) {
				this.lowerShield();
				if (this.level() instanceof ServerLevel serverLevel) {
					this.attackTarget(serverLevel, t);
				}
				this.planCrit = false;
			} else if (this.planCrit && this.onGround() && this.getDeltaMovement().y <= 0.0) {
				this.planCrit = false;
			}
		}
	}

	private void tickStrafe() {
		if (--this.strafeTimer <= 0) {
			int base = this.skill.strafeSwitch();
			this.strafeTimer = base / 2 + this.random.nextInt(Math.max(1, base));
			if (this.random.nextFloat() < 0.65F) {
				this.strafeDir = -this.strafeDir;
			}
		}
	}

	private float attackDelayTicks() {
		double speed = this.getAttributeValue(Attributes.ATTACK_SPEED);
		return (float) (20.0 / Math.max(0.5, speed));
	}

	private float attackStrength() {
		return Math.clamp((this.ticksSinceAttack + 0.5F) / this.attackDelayTicks(), 0.0F, 1.0F);
	}

	private void rollNextAttackDelay() {
		float delay = this.attackDelayTicks();
		float fraction = this.skill.cooldownMin() + this.random.nextFloat() * (this.skill.cooldownMax() - this.skill.cooldownMin());
		this.nextAttackDelay = Math.max(1, Math.round(delay * fraction));
	}

	protected boolean canHit(LivingEntity t) {
		Vec3 eye = this.getEyePosition();
		AABB box = t.getBoundingBox();
		double reach = this.skill.reach();
		if (box.distanceToSqr(eye) > reach * reach) {
			return false;
		}
		if (!this.hasLineOfSight(t)) {
			return false;
		}
		Vec3 end = eye.add(this.getViewVector(1.0F).scale(reach + 0.6));
		return box.inflate(0.12).clip(eye, end).isPresent() || box.contains(eye);
	}

	private void attackTarget(ServerLevel level, LivingEntity t) {
		this.swing(InteractionHand.MAIN_HAND, this.getMainHandItem().getAttackAnimation(), false);
		ItemStack weapon = this.getWeaponItem();
		DamageSource source = weapon.getDamageSource(this);
		float strength = this.attackStrength();
		float base = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
		float magic = strength * (EnchantmentHelper.modifyDamage(level, weapon, t, source, base) - base);
		base *= 0.2F + strength * strength * 0.8F;
		boolean full = strength > 0.9F;
		boolean sprintHit = this.isSprinting() && full;
		base += weapon.getItem().getAttackDamageBonus(t, base, source);
		boolean crit = full && this.fallDistance > 0.0 && !this.onGround() && !this.onClimbable() && !this.isInWater() && !this.isSprinting();
		if (crit) {
			base *= 1.5F;
		}
		float total = base + magic;
		Vec3 oldMovement = t.getDeltaMovement();
		boolean hurt = t.hurtServer(level, source, total);
		if (hurt) {
			this.causeExtraKnockback(t, this.getKnockback(t, source) + (sprintHit ? 0.5F : 0.0F), oldMovement, source, total, true);
			if (crit) {
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 1.0F, 1.0F);
				level.getChunkSource().sendToTrackingPlayersAndSelf(t, new ClientboundAnimatePacket(t, ClientboundAnimatePacket.CRITICAL_HIT));
			} else {
				level.playSound(null, this.getX(), this.getY(), this.getZ(),
					full ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.HOSTILE, 1.0F, 1.0F);
			}
			if (sprintHit) {
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.0F, 1.0F);
				this.setSprinting(false);
				if (this.random.nextFloat() < this.skill.wTapChance()) {
					this.wTapTimer = 2 + this.random.nextInt(3);
				}
			}
			weapon.hurtEnemy(t, this);
			EnchantmentHelper.doPostAttackEffects(level, t, source);
			this.setLastHurtMob(t);
			if (this.listener != null) {
				this.listener.onBotHitTarget(this, t, total);
			}
		} else {
			level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.HOSTILE, 1.0F, 1.0F);
		}
		this.ticksSinceAttack = 0;
		this.rollNextAttackDelay();
	}

	private void updateShield(LivingEntity t, double dist) {
		if (this.shieldDisabledTimer > 0) {
			return;
		}
		if (this.isBlocking() || this.isUsingItem()) {
			if (--this.shieldUpTimer <= 0) {
				this.lowerShield();
				this.shieldCooldown = 8 + this.random.nextInt(14);
			}
			return;
		}
		boolean threatened = dist < 3.8 && t instanceof Player player && player.getAttackStrengthScale(0.5F) > 0.85F;
		if (threatened && this.shieldCooldown <= 0 && this.ticksSinceAttack > 4 && this.random.nextFloat() < this.skill.blockChance() * 0.35F) {
			this.startUsingItem(InteractionHand.OFF_HAND);
			this.shieldUpTimer = 10 + this.random.nextInt(18);
		}
	}

	private void lowerShield() {
		if (this.isUsingItem() && this.getUsedItemHand() == InteractionHand.OFF_HAND) {
			this.stopUsingItem();
		}
	}

	private void heal() {
		if (this.healItem.isEmpty() || this.healItems <= 0) {
			return;
		}
		this.healItems--;
		this.healCooldown = 60 + this.random.nextInt(40);
		this.lowerShield();
		if (this.healItem.is(Items.SPLASH_POTION)) {
			if (this.level() instanceof ServerLevel serverLevel) {
				this.setXRot(85.0F);
				ThrownSplashPotion potion = new ThrownSplashPotion(serverLevel, this, this.healItem.copy());
				potion.shootFromRotation(this, 88.0F, this.getYRot(), -20.0F, 0.5F, 0.5F);
				serverLevel.addFreshEntity(potion);
				serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.HOSTILE, 0.5F, 0.6F);
				this.swing(InteractionHand.MAIN_HAND, this.getMainHandItem().getAttackAnimation(), false);
			}
			return;
		}
		this.storedMainHand = this.getMainHandItem().copy();
		this.setItemSlot(EquipmentSlot.MAINHAND, this.healItem.copy());
		this.startUsingItem(InteractionHand.MAIN_HAND);
		this.eating = true;
	}

	// --- SHIELD WALL ------------------------------------------------------------------------------

	private void shieldWallAi() {
		if (!this.validTarget()) {
			return;
		}
		LivingEntity t = this.target;
		this.lookTowards(t.getEyePosition(), 25.0F, false);
		double dist = Math.sqrt(this.distanceToSqr(t));
		if (this.anchor != null && this.position().distanceToSqr(this.anchor) > 9.0) {
			this.moveTowards(this.anchor, 0.8F);
		} else {
			this.xxa = this.strafeDir * 0.35F * (0.3F + this.difficulty.t());
			this.tickStrafe();
		}
		if (this.shieldDisabledTimer > 0) {
			return;
		}
		if (!this.isUsingItem()) {
			if (this.shieldCooldown <= 0) {
				this.startUsingItem(InteractionHand.OFF_HAND);
				this.shieldUpTimer = 40 + this.random.nextInt(80);
			}
		} else if (--this.shieldUpTimer <= 0) {
			this.lowerShield();
			this.shieldCooldown = 6 + this.random.nextInt(10);
			// higher levels counter-attack while the shield is down
			if (this.difficulty.ordinal() >= Difficulty.HARD.ordinal() && dist < 3.0 && this.canHit(t)
				&& this.level() instanceof ServerLevel serverLevel) {
				this.attackTarget(serverLevel, t);
			}
		}
	}

	// --- MOVING TARGET ----------------------------------------------------------------------------

	private void movingTargetAi() {
		if (this.target != null) {
			this.lookTowards(this.target.getEyePosition(), 20.0F, false);
		}
		Vec3 home = this.anchor != null ? this.anchor : this.position();
		Vec3 offset = this.position().subtract(home);
		double maxOffset = 2.0 + this.difficulty.t() * 4.0;
		if (Math.abs(offset.x) + Math.abs(offset.z) > maxOffset) {
			this.moveTowards(home, 1.0F);
			this.setSprinting(this.difficulty.ordinal() >= Difficulty.HARD.ordinal());
			return;
		}
		this.xxa = this.strafeDir;
		this.setSprinting(this.difficulty.ordinal() >= Difficulty.MEDIUM.ordinal());
		if (--this.strafeTimer <= 0) {
			this.strafeTimer = Math.round(this.difficulty.lerp(40.0F, 8.0F)) + this.random.nextInt(12);
			this.strafeDir = -this.strafeDir;
		}
		if (this.difficulty.ordinal() >= Difficulty.ULTRA.ordinal() && this.onGround() && this.random.nextFloat() < 0.04F) {
			this.setJumping(true);
		}
	}

	// --- STATIC ---------------------------------------------------------------------------------

	private void staticAi() {
		if (this.target != null && this.target.isAlive()) {
			this.lookTowards(this.target.getEyePosition(), 15.0F, false);
		}
		if (this.anchor != null && this.position().distanceToSqr(this.anchor) > 2.25) {
			this.moveTowards(this.anchor, 0.6F);
		}
	}

	// --- TRACKER (client only) ------------------------------------------------------------------

	private void trackerAi() {
		Player player = this.level().getNearestPlayer(this, 48.0);
		if (player == null) {
			return;
		}
		this.target = player;
		this.lookTowards(player.getEyePosition(), 30.0F, false);
		double dist = Math.sqrt(this.distanceToSqr(player));
		float t = this.difficulty.t();
		double near = 3.5 + (1.0 - t) * 2.0;
		double far = 8.0 + (1.0 - t) * 3.0;
		if (dist > far) {
			this.zza = 1.0F;
		} else if (dist < near) {
			this.zza = -1.0F;
		} else {
			this.zza = (this.random.nextFloat() - 0.5F) * 0.6F;
		}
		this.xxa = this.strafeDir;
		this.setSprinting(t > 0.3F);
		if (--this.strafeTimer <= 0) {
			int min = Math.round(this.difficulty.lerp(30.0F, 5.0F));
			this.strafeTimer = min + this.random.nextInt(Math.max(2, min));
			if (this.random.nextFloat() < 0.75F) {
				this.strafeDir = -this.strafeDir;
			}
		}
		if (--this.jumpTimer <= 0) {
			this.jumpTimer = 10 + this.random.nextInt(40);
			if (this.onGround() && this.random.nextFloat() < 0.15F + t * 0.6F) {
				this.setJumping(true);
			}
		}
	}

	private void moveTowards(Vec3 point, float speed) {
		Vec3 delta = point.subtract(this.position());
		double horizontal = delta.horizontalDistance();
		if (horizontal < 0.2) {
			return;
		}
		// project the wanted world direction onto the bot's forward/left axes
		double nx = delta.x / horizontal;
		double nz = delta.z / horizontal;
		float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
		float sin = Mth.sin(yawRad);
		float cos = Mth.cos(yawRad);
		this.zza = (float) (-nx * sin + nz * cos) * speed;
		this.xxa = (float) (nx * cos + nz * sin) * speed;
	}

	@Override
	public boolean hasLineOfSight(Entity entity) {
		return super.hasLineOfSight(entity);
	}
}
