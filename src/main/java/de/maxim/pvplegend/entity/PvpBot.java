package de.maxim.pvplegend.entity;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.common.PvpMode;
import de.maxim.pvplegend.training.Kits;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A player-like training bot. Bots move with player physics (sprint, sprint-jump, 0.6x slowdown after a knockback
 * hit), aim with a limited turn speed plus a wandering aim error, react with a delay and use the same attack
 * formula as players: attack charge, sprint knockback hits, jump crits, shields, axes that disable shields,
 * golden apples, splash potions, totems and mace smashes.
 */
public class PvpBot extends PathfinderMob {
	public static final ResourceKey<DamageType> BOT_ATTACK = ResourceKey.create(Registries.DAMAGE_TYPE, PvpLegend.id("bot_attack"));
	public static final String[] NAMES = {"Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Steve", "Sunny", "Zuri"};

	private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(PvpBot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(PvpBot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> DATA_ROLE = SynchedEntityData.defineId(PvpBot.class, EntityDataSerializers.BYTE);
	private static final int HISTORY_SIZE = 16;

	private final BotMoveControl botMove;
	private @Nullable UUID ownerId;
	private BotRole role = BotRole.DUMMY;
	private BotPattern pattern = BotPattern.STILL;
	private BotProfile profile = BotProfile.of(Difficulty.MEDIUM);
	private @Nullable BotListener listener;
	private String displayName = "Bot";
	private int groupIndex;
	private int groupSize = 1;
	private int frozenTicks;
	private Vec3 anchor = Vec3.ZERO;
	private double roamRadius = 12.0;

	// Inputs collected during one AI tick, applied at the end (like a keyboard).
	private float inForward;
	private float inStrafe;
	private boolean inSprint;
	private boolean inJump;

	// Aim and reaction.
	private final Vec3[] history = new Vec3[HISTORY_SIZE];
	private int historyHead;
	private int historyCount;
	private float errYaw;
	private float errPitch;
	private boolean targetInReach;
	private int reactionTimer;

	// Combat state.
	private int ticksSinceSwing = 40;
	private float requiredCharge = 0.8F;
	private int strafeDir = 1;
	private int strafeTimer;
	private int wtapTicks;
	private int stapTicks;
	private boolean critJump;
	private int airTicks;
	private int lastHurtTick = -100;
	private int lastDamageTick = -100;
	private int shieldTicks;
	private int shieldCooldown;
	private int eatCooldown;
	private int potCooldown;
	private int windCooldown;
	private boolean eating;
	private boolean maceDive;
	private boolean allowDeath;
	private ItemStack primaryWeapon = ItemStack.EMPTY;
	private ItemStack axe = ItemStack.EMPTY;
	private ItemStack mace = ItemStack.EMPTY;
	private ItemStack gapples = ItemStack.EMPTY;
	private ItemStack healPot = ItemStack.EMPTY;
	private int potCount;
	private int spareTotems;
	private int totemSwapTimer = -1;
	private boolean hadTotem;
	private float shownHealth = -1.0F;
	private int waypointTimer;
	private Vec3 waypoint = Vec3.ZERO;
	private int patternTicks;
	private double preferredDistance = -1.0;

	public PvpBot(EntityType<? extends PvpBot> type, Level level) {
		super(type, level);
		this.botMove = new BotMoveControl(this);
		this.moveControl = this.botMove;
		this.lookControl = new BotLookControl();
		this.setPersistenceRequired();
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			this.setDropChance(slot, 0.0F);
		}
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.1)
				.add(Attributes.ATTACK_DAMAGE, 1.0)
				.add(Attributes.ATTACK_SPEED, 4.0)
				.add(Attributes.ATTACK_KNOCKBACK, 0.0)
				.add(Attributes.FOLLOW_RANGE, 64.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_SKIN, 0);
		builder.define(DATA_OWNER, -1);
		builder.define(DATA_ROLE, (byte) BotRole.DUMMY.ordinal());
	}

	// ------------------------------------------------------------------------------------------------------------
	// Setup (server)
	// ------------------------------------------------------------------------------------------------------------

	/** Configures a freshly created bot. Call before adding it to the level. */
	public void setup(Player owner, BotRole role, Difficulty difficulty, BotPattern pattern, int index, int groupSize, Vec3 anchor,
			double roamRadius, @Nullable BotListener listener) {
		this.ownerId = owner.getUUID();
		this.role = role;
		this.profile = BotProfile.of(difficulty);
		this.pattern = pattern;
		this.groupIndex = index;
		this.groupSize = Math.max(1, groupSize);
		this.anchor = anchor;
		this.roamRadius = roamRadius;
		this.listener = listener;
		int skin = Math.floorMod(index * 4 + this.random.nextInt(3), NAMES.length);
		this.displayName = switch (role) {
			case FIGHTER -> NAMES[skin];
			case TARGET -> "Ziel";
			case DUMMY -> "Dummy";
			case SHIELD -> "Schild-Dummy";
		};
		this.entityData.set(DATA_SKIN, skin);
		this.entityData.set(DATA_OWNER, owner.getId());
		this.entityData.set(DATA_ROLE, (byte) role.ordinal());
		this.strafeDir = this.random.nextBoolean() ? 1 : -1;
		this.requiredCharge = this.profile.minCharge();
		if (role == BotRole.TARGET) {
			int speed = switch (difficulty) {
				case HARD -> 0;
				case ULTRA, LEGEND -> 1;
				default -> -1;
			};
			if (speed >= 0) {
				this.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, speed, false, false));
			}
		}
		this.updateNameTag(true);
	}

	/** Gives the bot the same kit the player gets for this mode (unbreakable, never dropped). */
	public void equipFor(PvpMode mode) {
		Kits.Kit kit = Kits.create(mode, this.level().registryAccess());
		this.setItemSlot(EquipmentSlot.HEAD, unbreakable(kit.head()));
		this.setItemSlot(EquipmentSlot.CHEST, unbreakable(kit.chest()));
		this.setItemSlot(EquipmentSlot.LEGS, unbreakable(kit.legs()));
		this.setItemSlot(EquipmentSlot.FEET, unbreakable(kit.feet()));
		this.primaryWeapon = ItemStack.EMPTY;
		this.axe = ItemStack.EMPTY;
		this.mace = ItemStack.EMPTY;
		this.gapples = ItemStack.EMPTY;
		this.healPot = ItemStack.EMPTY;
		this.potCount = 0;
		this.spareTotems = 0;
		List<ItemStack> all = new ArrayList<>(kit.hotbar());
		all.addAll(kit.inventory());
		for (ItemStack stack : all) {
			if (stack.isEmpty()) {
				continue;
			}
			boolean weapon = stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.MACE);
			if (weapon && this.primaryWeapon.isEmpty() && !stack.is(Items.MACE)) {
				this.primaryWeapon = unbreakable(stack);
			}
			if (stack.is(ItemTags.AXES) && this.axe.isEmpty()) {
				this.axe = unbreakable(stack);
			} else if (stack.is(Items.MACE) && this.mace.isEmpty()) {
				this.mace = unbreakable(stack);
			} else if (stack.is(Items.GOLDEN_APPLE)) {
				if (this.gapples.isEmpty()) {
					this.gapples = stack.copy();
				} else {
					this.gapples.grow(stack.getCount());
				}
			} else if (stack.is(Items.SPLASH_POTION)) {
				this.healPot = stack.copyWithCount(1);
				this.potCount++;
			} else if (stack.is(Items.TOTEM_OF_UNDYING)) {
				this.spareTotems++;
			}
		}
		this.setItemSlot(EquipmentSlot.MAINHAND, this.primaryWeapon.isEmpty() ? ItemStack.EMPTY : this.primaryWeapon);
		ItemStack offhand = kit.offhand().is(Items.SHIELD) ? unbreakable(kit.offhand()) : kit.offhand().copy();
		this.setItemSlot(EquipmentSlot.OFFHAND, offhand);
		this.hadTotem = offhand.is(Items.TOTEM_OF_UNDYING);
	}

	/** Equips only a shield (used by shield dummies). */
	public void equipShieldOnly() {
		this.setItemSlot(EquipmentSlot.OFFHAND, unbreakable(new ItemStack(Items.SHIELD)));
		this.setItemSlot(EquipmentSlot.CHEST, unbreakable(new ItemStack(Items.IRON_CHESTPLATE)));
	}

	private static ItemStack unbreakable(ItemStack stack) {
		ItemStack copy = stack.copy();
		if (!copy.isEmpty() && copy.isDamageableItem()) {
			copy.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		}
		return copy;
	}

	/** Changes the name shown above the bot (for example "Ziel  30 m"). */
	public void setBotName(String name) {
		this.displayName = name;
		this.updateNameTag(true);
	}

	/** Distance a moving target tries to keep to the player (default: close range for aim training). */
	public void setPreferredDistance(double distance) {
		this.preferredDistance = distance;
	}

	public void freeze(int ticks) {
		this.frozenTicks = Math.max(this.frozenTicks, ticks);
	}

	public void detachListener() {
		this.listener = null;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Accessors (both sides)
	// ------------------------------------------------------------------------------------------------------------

	public int getSkinIndex() {
		return Math.floorMod(this.entityData.get(DATA_SKIN), NAMES.length);
	}

	/** Entity id of the owning player (valid on the client too). */
	public int getOwnerEntityId() {
		return this.entityData.get(DATA_OWNER);
	}

	public @Nullable UUID getOwnerId() {
		return this.ownerId;
	}

	public BotRole getRole() {
		return BotRole.byId(this.entityData.get(DATA_ROLE));
	}

	public BotProfile getProfile() {
		return this.profile;
	}

	public String getBotName() {
		return this.displayName;
	}

	public boolean isOwnedBy(Player player) {
		return player.getUUID().equals(this.ownerId);
	}

	// ------------------------------------------------------------------------------------------------------------
	// AI
	// ------------------------------------------------------------------------------------------------------------

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		this.ticksSinceSwing++;
		this.airTicks = this.onGround() ? 0 : this.airTicks + 1;
		if (this.shieldCooldown > 0) {
			this.shieldCooldown--;
		}
		if (this.eatCooldown > 0) {
			this.eatCooldown--;
		}
		if (this.potCooldown > 0) {
			this.potCooldown--;
		}
		if (this.windCooldown > 0) {
			this.windCooldown--;
		}
		this.inForward = 0.0F;
		this.inStrafe = 0.0F;
		this.inSprint = false;
		this.inJump = false;

		LivingEntity target = this.findTarget(level);
		if (this.frozenTicks > 0) {
			this.frozenTicks--;
			if (target != null) {
				this.aimAt(target.getEyePosition(), 12.0F, 0.35F, false);
			}
		} else {
			switch (this.role) {
				case FIGHTER -> this.tickFighter(level, target);
				case TARGET -> this.tickTarget(target);
				case DUMMY -> this.tickDummy(target, false);
				case SHIELD -> this.tickDummy(target, true);
			}
			this.stayInArena();
		}
		this.tickTotem();
		this.applyInputs();
		this.updateNameTag(false);
		if (this.listener != null) {
			this.listener.onBotTick(this);
		}
	}

	private @Nullable LivingEntity findTarget(ServerLevel level) {
		if (this.ownerId == null) {
			return null;
		}
		Player player = level.getPlayerByUUID(this.ownerId);
		if (player == null || !player.isAlive() || player.isSpectator() || player.distanceToSqr(this) > 96.0 * 96.0) {
			return null;
		}
		return player;
	}

	private void tickFighter(ServerLevel level, @Nullable LivingEntity target) {
		if (target == null) {
			this.idle();
			return;
		}
		this.recordHistory(target);
		double dist = this.hitboxDistance(target);
		boolean inReach = dist <= this.profile.reach() + 0.4;
		if (inReach && !this.targetInReach) {
			this.reactionTimer = this.profile.reactionTicks();
		}
		this.targetInReach = inReach;
		if (this.reactionTimer > 0) {
			this.reactionTimer--;
		}

		this.aimAt(this.predictAimPoint(target), this.profile.aimSpeed(), this.profile.aimSmooth(), true);

		if (this.tickHealing(level, dist)) {
			return;
		}
		boolean blocking = this.tickShield(target, dist);
		this.tickWeapons(level, target, dist);
		this.tickMovement(target, dist);
		if (!blocking && !this.isUsingItem()) {
			this.tryAttack(level, target, dist);
		}
	}

	private void tickTarget(@Nullable LivingEntity target) {
		if (target == null) {
			this.idle();
			return;
		}
		this.aimAt(target.getEyePosition(), 25.0F, 0.5F, false);
		float t = this.profile.difficulty().t();
		double dist = this.horizontalDistanceTo(target);
		this.patternTicks++;
		switch (this.pattern) {
			case STILL -> {
			}
			case STRAFE, JUMP -> {
				if (--this.strafeTimer <= 0) {
					this.strafeDir = -this.strafeDir;
					this.strafeTimer = this.randomBetween(Mth.lerp(t, 40.0F, 5.0F), Mth.lerp(t, 70.0F, 16.0F));
				}
				this.inStrafe = this.strafeDir;
				this.inForward = this.keepDistance(dist, this.preferredDistance > 0.0 ? this.preferredDistance : 5.5);
				if (this.pattern == BotPattern.JUMP && this.onGround() && this.random.nextFloat() < Mth.lerp(t, 0.04F, 0.25F)) {
					this.inJump = true;
				}
			}
			case CIRCLE -> {
				if (--this.strafeTimer <= 0) {
					if (this.random.nextFloat() < Mth.lerp(t, 0.15F, 0.5F)) {
						this.strafeDir = -this.strafeDir;
					}
					this.strafeTimer = this.randomBetween(30.0F, 80.0F);
				}
				this.inStrafe = this.strafeDir;
				this.inForward = this.keepDistance(dist, this.preferredDistance > 0.0 ? this.preferredDistance : 4.5);
			}
			case ZIGZAG -> {
				if (--this.strafeTimer <= 0) {
					this.strafeDir = -this.strafeDir;
					this.strafeTimer = this.randomBetween(Mth.lerp(t, 24.0F, 5.0F), Mth.lerp(t, 40.0F, 14.0F));
				}
				this.inStrafe = this.strafeDir;
				float wave = Mth.sin(this.patternTicks * 0.045F);
				this.inForward = this.preferredDistance > 0.0
						? Math.clamp(this.keepDistance(dist, this.preferredDistance) + wave * 0.6F, -1.0F, 1.0F)
						: dist < 2.5 ? -1.0F : dist > 9.0 ? 1.0F : wave;
			}
			case RANDOM -> {
				if (--this.waypointTimer <= 0 || this.position().distanceToSqr(this.waypoint) < 1.5) {
					double angle = this.random.nextDouble() * Math.PI * 2.0;
					double radius = this.roamRadius * (0.3 + this.random.nextDouble() * 0.5);
					this.waypoint = this.anchor.add(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
					this.waypointTimer = this.randomBetween(40.0F, 90.0F);
				}
				Vec3 dir = this.waypoint.subtract(this.position());
				this.steerWorld(new Vec3(dir.x, 0.0, dir.z).normalize(), 1.0F);
				if (this.onGround() && this.horizontalCollision) {
					this.inJump = true;
				}
			}
		}
	}

	private void tickDummy(@Nullable LivingEntity target, boolean shield) {
		if (target != null) {
			this.aimAt(target.getEyePosition(), 20.0F, 0.5F, false);
		}
		if (this.tickCount - this.lastDamageTick > 60 && this.getHealth() < this.getMaxHealth()) {
			this.setHealth(this.getMaxHealth());
		}
		if (this.pattern == BotPattern.STRAFE && target != null) {
			if (--this.strafeTimer <= 0) {
				this.strafeDir = -this.strafeDir;
				this.strafeTimer = this.randomBetween(10.0F, 30.0F);
			}
			this.inStrafe = this.strafeDir * 0.6F;
		}
		Vec3 back = this.anchor.subtract(this.position());
		double away = Math.sqrt(back.x * back.x + back.z * back.z);
		if (away > (this.pattern == BotPattern.STRAFE ? 2.5 : 0.7)) {
			this.steerWorld(new Vec3(back.x, 0.0, back.z).normalize(), (float) Math.min(1.0, away * 0.5));
		}
		if (shield && this.shieldCooldown <= 0 && this.getOffhandItem().is(Items.SHIELD) && !this.isUsingItem()) {
			this.startUsingItem(InteractionHand.OFF_HAND);
		}
	}

	private void idle() {
		if (this.isUsingItem() && !this.eating) {
			this.stopUsingItem();
		}
		if (this.tickCount % 40 == 0) {
			this.setYRot(this.getYRot() + (this.random.nextFloat() - 0.5F) * 60.0F);
			this.setYHeadRot(this.getYRot());
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Fighter behaviour
	// ------------------------------------------------------------------------------------------------------------

	private void tickMovement(LivingEntity target, double dist) {
		float skill = this.profile.strafeSkill();
		if (--this.strafeTimer <= 0) {
			if (this.random.nextFloat() < 0.35F + 0.5F * skill) {
				this.strafeDir = -this.strafeDir;
			}
			this.strafeTimer = this.randomBetween(Mth.lerp(skill, 30.0F, 5.0F), Mth.lerp(skill, 60.0F, 18.0F));
		}
		float strafe = this.strafeDir * Math.min(1.0F, skill * 1.1F);
		if (this.groupSize > 1) {
			strafe = Math.clamp(strafe * 0.6F + this.flankBias(target), -1.0F, 1.0F);
		}

		if (this.wtapTicks > 0) {
			this.wtapTicks--;
			this.inStrafe = strafe;
			return;
		}
		if (this.stapTicks > 0) {
			this.stapTicks--;
			this.inForward = -1.0F;
			this.inStrafe = strafe;
			return;
		}

		double engage = this.profile.reach() - 0.45;
		if (dist > engage + 0.5) {
			this.inForward = 1.0F;
			this.inSprint = dist > 4.0 || this.random.nextFloat() < this.profile.sprintChance();
			this.inStrafe = dist < 6.0 ? strafe * 0.5F : 0.0F;
		} else if (dist < 1.1) {
			this.inForward = -0.8F;
			this.inStrafe = strafe;
		} else {
			this.inForward = 0.6F;
			this.inSprint = true;
			this.inStrafe = strafe;
		}

		if (this.horizontalCollision && this.onGround()) {
			this.inJump = true;
		}
		// Jump reset: jump right after being hit to take less knockback.
		if (this.tickCount - this.lastHurtTick <= 1 && this.onGround() && this.random.nextFloat() < this.profile.jumpResetChance()) {
			this.inJump = true;
			this.inForward = 1.0F;
			this.inSprint = true;
		}
		// Jump crit: jump when the next hit is almost ready, hit while falling.
		if (!this.critJump && this.onGround() && !this.maceDive && dist < this.profile.reach() + 0.6 && dist > 1.0
				&& this.attackCharge() > 0.7F && this.random.nextFloat() < this.profile.critChance() * 0.3F) {
			this.critJump = true;
			this.inJump = true;
		}
		if (this.critJump && !this.onGround()) {
			this.inSprint = false;
		}
		if (this.critJump && this.onGround() && this.airTicks == 0 && this.getDeltaMovement().y <= 0.0 && !this.inJump) {
			this.critJump = false;
		}
	}

	/** Strafe direction that spreads several bots around the player (left, right, behind). */
	private float flankBias(LivingEntity target) {
		double current = Math.atan2(this.getZ() - target.getZ(), this.getX() - target.getX());
		double facing = Math.toRadians(target.getYRot() + 90.0F);
		double wanted = facing + this.groupIndex * (Math.PI * 2.0 / this.groupSize);
		double diff = Mth.wrapDegrees(Math.toDegrees(wanted - current));
		return (float) Math.clamp(diff / 60.0, -0.8, 0.8);
	}

	private void tryAttack(ServerLevel level, LivingEntity target, double dist) {
		if (this.reactionTimer > 0 || dist > this.profile.reach() + 0.05) {
			return;
		}
		boolean holdingAxe = this.getMainHandItem().is(ItemTags.AXES);
		boolean shieldBreak = holdingAxe && target.isBlocking();
		boolean smash = this.maceDive && this.getMainHandItem().is(Items.MACE) && this.fallDistance > 1.5;
		if (!shieldBreak && !smash) {
			if (this.attackCharge() < this.requiredCharge) {
				return;
			}
			if (this.critJump && !(this.getDeltaMovement().y < -0.03 && this.fallDistance > 0.0)) {
				return;
			}
		}
		if (!this.crosshairOn(target, this.profile.reach())) {
			return;
		}
		this.attackTarget(level, target);
	}

	/** Mirrors {@code Player.attack}: charge scaling, sprint knockback, jump crits, enchantments, mace smash. */
	private void attackTarget(ServerLevel level, LivingEntity target) {
		ItemStack weapon = this.getMainHandItem();
		DamageSource source = this.botDamageSource();
		float strength = this.attackCharge();
		float base = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
		float magic = strength * (EnchantmentHelper.modifyDamage(level, weapon, target, source, base) - base);
		base *= 0.2F + strength * strength * 0.8F;
		this.swingForAttack(InteractionHand.MAIN_HAND);
		this.ticksSinceSwing = 0;
		this.requiredCharge = Math.clamp(this.profile.minCharge() + this.random.nextFloat() * this.profile.chargeJitter(), 0.3F, 1.0F);

		boolean fullStrength = strength > 0.9F;
		boolean knockbackHit = this.isSprinting() && fullStrength;
		if (knockbackHit) {
			this.playAttackSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK);
		}
		base += weapon.getItem().getAttackDamageBonus(target, base, source);
		boolean crit = fullStrength && this.fallDistance > 0.0 && !this.onGround() && !this.onClimbable() && !this.isInWater()
				&& !this.isPassenger() && !this.isSprinting();
		if (crit) {
			base *= 1.5F;
		}
		float total = base + magic;
		Vec3 oldMovement = target.getDeltaMovement();
		boolean hurt = target.hurtServer(level, source, total);
		if (hurt) {
			float knockback = this.getKnockback(target, source) + (knockbackHit ? 0.5F : 0.0F);
			if (knockback > 0.0F) {
				this.causeExtraKnockback(target, knockback, oldMovement, source, total, true);
				this.setSprinting(false);
			}
			if (crit) {
				this.playAttackSound(SoundEvents.PLAYER_ATTACK_CRIT);
				level.getChunkSource().sendToTrackingPlayersAndSelf(this, new ClientboundAnimatePacket(target, ClientboundAnimatePacket.CRITICAL_HIT));
			} else {
				this.playAttackSound(fullStrength ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_WEAK);
			}
			if (magic > 0.0F) {
				level.getChunkSource().sendToTrackingPlayersAndSelf(this, new ClientboundAnimatePacket(target, ClientboundAnimatePacket.MAGIC_CRITICAL_HIT));
			}
			this.setLastHurtMob(target);
			boolean itemHurt = weapon.hurtEnemy(target, this);
			EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, weapon);
			if (itemHurt) {
				weapon.postHurtEnemy(target, this);
			}
			if (this.listener != null) {
				this.listener.onBotHitTarget(this, target, total, crit);
			}
			if (knockbackHit && this.random.nextFloat() < this.profile.wtapChance()) {
				this.wtapTicks = 2 + this.random.nextInt(3);
			} else if (this.random.nextFloat() < this.profile.stapChance()) {
				this.stapTicks = 2 + this.random.nextInt(3);
			}
		} else {
			this.playAttackSound(SoundEvents.PLAYER_ATTACK_NODAMAGE);
		}
		this.critJump = false;
		if (this.getMainHandItem().is(ItemTags.AXES) && this.primaryWeapon != this.axe) {
			this.holdItem(this.primaryWeapon);
		}
		if (this.maceDive) {
			this.maceDive = false;
			this.holdItem(this.primaryWeapon);
		}
	}

	/** Raises the shield against charged hits, lowers it to counter-attack. */
	private boolean tickShield(LivingEntity target, double dist) {
		boolean hasShield = this.getOffhandItem().is(Items.SHIELD);
		boolean usingShield = this.isUsingItem() && this.getUsedItemHand() == InteractionHand.OFF_HAND;
		if (!hasShield || this.shieldCooldown > 0 || this.eating) {
			if (usingShield) {
				this.stopUsingItem();
			}
			return false;
		}
		if (usingShield) {
			this.shieldTicks--;
			boolean axeThreat = target.getMainHandItem().is(ItemTags.AXES) && this.profile.blockSkill() > 0.5F;
			if (this.shieldTicks <= 0 || dist > 5.5 || axeThreat) {
				this.stopUsingItem();
				return false;
			}
			return true;
		}
		if (this.profile.blockSkill() <= 0.0F || dist > 4.2 || this.attackCharge() > 0.9F) {
			return false;
		}
		boolean charged = !(target instanceof Player player) || player.getAttackStrengthScale(0.5F) > 0.8F;
		boolean axe = target.getMainHandItem().is(ItemTags.AXES);
		if (charged && !(axe && this.random.nextFloat() < this.profile.blockSkill()) && this.random.nextFloat() < this.profile.blockSkill() * 0.3F) {
			this.startUsingItem(InteractionHand.OFF_HAND);
			this.shieldTicks = 8 + this.random.nextInt(12);
			return true;
		}
		return false;
	}

	/** Axe against shields, wind-charge jumps for mace smashes. */
	private void tickWeapons(ServerLevel level, LivingEntity target, double dist) {
		float t = this.profile.difficulty().t();
		if (!this.axe.isEmpty() && this.primaryWeapon != this.axe && target.isBlocking() && dist < this.profile.reach() + 0.6
				&& !this.getMainHandItem().is(ItemTags.AXES) && this.random.nextFloat() < Mth.lerp(t, 0.03F, 0.5F)) {
			this.holdItem(this.axe);
		} else if (this.getMainHandItem().is(ItemTags.AXES) && this.primaryWeapon != this.axe && !target.isBlocking() && this.ticksSinceSwing > 6) {
			this.holdItem(this.primaryWeapon);
		}

		if (!this.mace.isEmpty()) {
			if (!this.maceDive && this.onGround() && this.windCooldown == 0 && dist > 1.8 && dist < 6.5
					&& this.random.nextFloat() < this.profile.maceSkill() * 0.06F) {
				Vec3 toTarget = target.position().subtract(this.position());
				Vec3 horizontal = new Vec3(toTarget.x, 0.0, toTarget.z);
				Vec3 push = horizontal.lengthSqr() > 1.0E-4 ? horizontal.normalize().scale(0.18) : Vec3.ZERO;
				this.setDeltaMovement(push.x, 1.15, push.z);
				this.needsSync = true;
				this.maceDive = true;
				this.windCooldown = this.randomBetween(60.0F, 110.0F);
				level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 1.0F, 1.0F);
				level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
			}
			if (this.maceDive && !this.onGround() && this.getDeltaMovement().y < 0.25 && !this.getMainHandItem().is(Items.MACE)) {
				this.holdItem(this.mace);
			}
			if (this.maceDive && this.onGround() && this.airTicks == 0 && this.getDeltaMovement().y <= 0.0 && this.fallDistance <= 0.0
					&& this.windCooldown < 55) {
				this.maceDive = false;
				this.holdItem(this.primaryWeapon);
			}
		}
	}

	/** Golden apples and splash potions. Returns true while the bot is busy eating. */
	private boolean tickHealing(ServerLevel level, double dist) {
		if (this.eating) {
			if (!this.isUsingItem()) {
				this.eating = false;
				ItemStack rest = this.getMainHandItem();
				this.gapples = rest.is(Items.GOLDEN_APPLE) ? rest : ItemStack.EMPTY;
				this.holdItem(this.primaryWeapon);
				this.eatCooldown = 25;
				return false;
			}
			this.inForward = -1.0F;
			this.inStrafe = this.strafeDir;
			return true;
		}
		float health = this.getHealth() + this.getAbsorptionAmount();
		if (health >= this.profile.healThreshold()) {
			return false;
		}
		if (this.potCount > 0 && this.potCooldown == 0) {
			this.throwHealPotion(level);
			return false;
		}
		if (!this.gapples.isEmpty() && this.eatCooldown == 0 && (dist > 3.2 || this.random.nextFloat() < 0.05F)) {
			if (this.isUsingItem()) {
				this.stopUsingItem();
			}
			this.holdItem(this.gapples);
			this.startUsingItem(InteractionHand.MAIN_HAND);
			this.eating = true;
			return true;
		}
		return false;
	}

	private void throwHealPotion(ServerLevel level) {
		this.setXRot(88.0F);
		Vec3 dir = new Vec3(0.0, -1.0, 0.0).add(this.getDeltaMovement().multiply(1.5, 0.0, 1.5));
		Projectile.spawnProjectileUsingShoot(ThrownSplashPotion::new, level, this.healPot.copy(), this, dir.x, dir.y, dir.z, 0.5F, 1.0F);
		this.swing(InteractionHand.MAIN_HAND, this.getMainHandItem().getAttackAnimation());
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.5F,
				0.4F / (this.random.nextFloat() * 0.4F + 0.8F));
		this.potCount--;
		this.potCooldown = this.randomBetween(Mth.lerp(this.profile.difficulty().t(), 24.0F, 6.0F), Mth.lerp(this.profile.difficulty().t(), 40.0F, 12.0F));
	}

	private void tickTotem() {
		ItemStack offhand = this.getOffhandItem();
		boolean hasTotem = offhand.is(Items.TOTEM_OF_UNDYING);
		if (this.hadTotem && !hasTotem && offhand.isEmpty()) {
			if (this.listener != null) {
				this.listener.onBotTotemPop(this);
			}
			this.totemSwapTimer = this.profile.totemSwapTicks();
		}
		this.hadTotem = hasTotem;
		if (this.totemSwapTimer > 0 && --this.totemSwapTimer == 0 && this.spareTotems > 0 && this.getOffhandItem().isEmpty()) {
			this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			this.spareTotems--;
			this.hadTotem = true;
		}
	}

	private void holdItem(ItemStack stack) {
		if (this.getMainHandItem() != stack) {
			this.setItemSlot(EquipmentSlot.MAINHAND, stack);
			this.ticksSinceSwing = 0;
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Aim and movement helpers
	// ------------------------------------------------------------------------------------------------------------

	private void recordHistory(LivingEntity target) {
		this.historyHead = (this.historyHead + 1) % HISTORY_SIZE;
		this.history[this.historyHead] = target.position();
		this.historyCount = Math.min(this.historyCount + 1, HISTORY_SIZE);
	}

	private Vec3 historyAt(int ticksAgo) {
		return this.history[Math.floorMod(this.historyHead - ticksAgo, HISTORY_SIZE)];
	}

	/** Where the bot thinks the target is: an old position (reaction time) plus predicted movement. */
	private Vec3 predictAimPoint(LivingEntity target) {
		if (this.historyCount == 0) {
			return target.getEyePosition();
		}
		int delay = Math.min(this.profile.reactionTicks(), this.historyCount - 1);
		Vec3 seen = this.historyAt(delay);
		Vec3 velocity = delay + 1 < this.historyCount ? seen.subtract(this.historyAt(delay + 1)) : Vec3.ZERO;
		Vec3 predicted = seen.add(velocity.x * this.profile.lead(), 0.0, velocity.z * this.profile.lead());
		return predicted.add(0.0, target.getBbHeight() * 0.62, 0.0);
	}

	/** Turns towards {@code point} with limited speed; optionally with a slowly wandering aim error. */
	private void aimAt(Vec3 point, float maxSpeed, float smooth, boolean withError) {
		Vec3 eye = this.getEyePosition();
		double dx = point.x - eye.x;
		double dy = point.y - eye.y;
		double dz = point.z - eye.z;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		float wantYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
		float wantPitch = (float) -(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG);
		if (withError) {
			float error = this.profile.aimError();
			this.errYaw = this.errYaw * 0.88F + (float) this.random.nextGaussian() * error * 0.32F;
			this.errPitch = this.errPitch * 0.88F + (float) this.random.nextGaussian() * error * 0.16F;
			wantYaw += this.errYaw;
			wantPitch += this.errPitch;
		}
		float yawDiff = Mth.wrapDegrees(wantYaw - this.getYRot());
		float yaw = this.getYRot() + Math.clamp(yawDiff * smooth, -maxSpeed, maxSpeed);
		float pitch = Math.clamp(this.getXRot() + Math.clamp((wantPitch - this.getXRot()) * smooth, -maxSpeed, maxSpeed), -90.0F, 90.0F);
		this.setYRot(yaw);
		this.setXRot(pitch);
		this.setYHeadRot(yaw);
	}

	/** True when the bot's crosshair ray hits the target's hitbox within {@code reach}. */
	private boolean crosshairOn(LivingEntity target, double reach) {
		Vec3 eye = this.getEyePosition();
		Vec3 end = eye.add(this.getViewVector(1.0F).scale(reach));
		AABB box = target.getBoundingBox().inflate(target.getPickRadius());
		return box.contains(eye) || box.clip(eye, end).isPresent();
	}

	/** Distance from the bot's eyes to the closest point of the target's hitbox (how reach is measured). */
	private double hitboxDistance(LivingEntity target) {
		Vec3 eye = this.getEyePosition();
		AABB box = target.getBoundingBox();
		double dx = Math.max(Math.max(box.minX - eye.x, 0.0), eye.x - box.maxX);
		double dy = Math.max(Math.max(box.minY - eye.y, 0.0), eye.y - box.maxY);
		double dz = Math.max(Math.max(box.minZ - eye.z, 0.0), eye.z - box.maxZ);
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private double horizontalDistanceTo(LivingEntity target) {
		double dx = target.getX() - this.getX();
		double dz = target.getZ() - this.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	private float keepDistance(double dist, double preferred) {
		return Math.clamp((float) (dist - preferred) * 0.6F, -1.0F, 1.0F);
	}

	/** Converts a world-space direction into forward/strafe inputs relative to where the bot is looking. */
	private void steerWorld(Vec3 dir, float magnitude) {
		float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
		float sin = Mth.sin(yawRad);
		float cos = Mth.cos(yawRad);
		this.inForward = Math.clamp((float) (-dir.x * sin + dir.z * cos) * magnitude, -1.0F, 1.0F);
		this.inStrafe = Math.clamp((float) (dir.x * cos + dir.z * sin) * magnitude, -1.0F, 1.0F);
	}

	private void stayInArena() {
		if (this.anchor == Vec3.ZERO) {
			return;
		}
		double dx = this.anchor.x - this.getX();
		double dz = this.anchor.z - this.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (distance > this.roamRadius) {
			this.steerWorld(new Vec3(dx / distance, 0.0, dz / distance), 1.0F);
			this.inSprint = false;
		}
	}

	private void applyInputs() {
		boolean sprint = this.inSprint && this.inForward > 0.5F && !this.isUsingItem() && !this.horizontalCollision;
		if (this.isSprinting() != sprint) {
			this.setSprinting(sprint);
		}
		this.botMove.setInput(this.inForward, this.inStrafe);
		if (this.inJump) {
			this.getJumpControl().jump();
		}
	}

	private float attackCharge() {
		float delay = (float) (20.0 / Math.max(0.1, this.getAttributeValue(Attributes.ATTACK_SPEED)));
		return Math.clamp((this.ticksSinceSwing + 0.5F) / delay, 0.0F, 1.0F);
	}

	private int randomBetween(float min, float max) {
		int lo = Math.round(Math.min(min, max));
		int hi = Math.round(Math.max(min, max));
		return lo + this.random.nextInt(hi - lo + 1);
	}

	private void playAttackSound(SoundEvent sound) {
		this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	private DamageSource botDamageSource() {
		return this.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).get(BOT_ATTACK)
				.map(type -> new DamageSource(type, this))
				.orElseGet(() -> this.damageSources().mobAttack(this));
	}

	private void updateNameTag(boolean force) {
		if (this.level().isClientSide() || (!force && this.tickCount % 4 != 0)) {
			return;
		}
		float health = this.getHealth() + this.getAbsorptionAmount();
		if (!force && Math.abs(health - this.shownHealth) < 0.01F) {
			return;
		}
		this.shownHealth = health;
		MutableComponent name = Component.literal(this.displayName).withStyle(ChatFormatting.WHITE);
		if (this.role != BotRole.TARGET) {
			int color = health > 14.0F ? 0x4ADE80 : health > 7.0F ? 0xFBBF24 : 0xF87171;
			float hearts = Math.round(health) / 2.0F;
			String text = hearts == Math.floor(hearts) ? String.valueOf((int) hearts) : String.valueOf(hearts);
			name.append(Component.literal("  " + text + " \u2764").withColor(color));
		}
		this.setCustomName(name);
		this.setCustomNameVisible(true);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Vanilla overrides
	// ------------------------------------------------------------------------------------------------------------

	@Override
	public DamageSource createDamageSource() {
		return this.botDamageSource();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean bypass = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (this.role == BotRole.TARGET && !bypass) {
			// Targets never take damage, but every hit still counts for the training.
			if (this.listener != null) {
				this.listener.onBotHurt(this, source, 0.0F);
			}
			return false;
		}
		float before = this.getHealth() + this.getAbsorptionAmount();
		this.allowDeath = bypass;
		boolean hurt = super.hurtServer(level, source, damage);
		this.allowDeath = false;
		if (hurt) {
			this.lastHurtTick = this.tickCount;
			this.lastDamageTick = this.tickCount;
			if (this.listener != null) {
				float after = this.getHealth() + this.getAbsorptionAmount();
				// Dummies reset to full health instead of dying: then the whole health was lost.
				float lost = after > before ? before : before - after;
				this.listener.onBotHurt(this, source, Math.max(0.0F, lost));
			}
		}
		return hurt;
	}

	@Override
	public void setHealth(float health) {
		// Dummies never die: they reset to full health instead (unless removed with /kill or by the void). A dummy that
		// holds a totem pops it first, like a real player would, so crystal drills can count pops.
		if (health <= 0.0F && (this.role == BotRole.DUMMY || this.role == BotRole.SHIELD) && !this.allowDeath && this.level() != null
				&& !this.level().isClientSide() && !this.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
				&& !this.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) {
			super.setHealth(this.getMaxHealth());
			return;
		}
		super.setHealth(health);
	}

	@Override
	protected void blockUsingItem(ServerLevel level, LivingEntity attacker, DamageSource source, float damage, boolean fullyBlocked) {
		super.blockUsingItem(level, attacker, source, damage, fullyBlocked);
		ItemStack blockingWith = this.getItemBlockingWith();
		BlocksAttacks blocks = blockingWith != null ? blockingWith.get(DataComponents.BLOCKS_ATTACKS) : null;
		float seconds = attacker.getSecondsToDisableBlocking();
		if (seconds > 0.0F && blocks != null) {
			blocks.disable(level, this, seconds, blockingWith);
			this.shieldCooldown = Math.max(1, Math.round(seconds * 20.0F * blocks.disableCooldownScale()));
			if (this.listener != null) {
				this.listener.onBotShieldDisabled(this, attacker);
			}
		} else {
			this.shieldTicks = Math.min(this.shieldTicks, 1 + this.random.nextInt(3));
		}
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!this.level().isClientSide() && this.listener != null) {
			this.listener.onBotDeath(this, source);
		}
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distSqr) {
		return false;
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	protected boolean shouldDropLoot(ServerLevel level) {
		return false;
	}

	@Override
	public boolean shouldDropExperience() {
		return false;
	}

	@Override
	protected int getBaseExperienceReward(ServerLevel level) {
		return 0;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
	}

	@Override
	public boolean canBeLeashed() {
		return false;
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
	protected float getFlyingSpeed() {
		return this.isSprinting() ? 0.025999999F : 0.02F;
	}
}
