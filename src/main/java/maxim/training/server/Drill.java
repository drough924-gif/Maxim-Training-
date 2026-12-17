package maxim.training.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.core.Difficulty;
import maxim.training.entity.BotListener;
import maxim.training.net.DrillHudPayload;
import maxim.training.net.DrillResultPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Base class of every server side drill. Takes care of the snapshot, the temporary blocks,
 * spawned entities, the HUD and the result.
 */
public abstract class Drill implements BotListener {
	protected final ServerPlayer player;
	protected final ServerLevel level;
	protected final Difficulty difficulty;
	protected final String variant;
	protected final int count;
	protected final BlockRestorer blocks;
	protected final List<Entity> spawned = new ArrayList<>();
	protected int ticks;
	private @Nullable PlayerSnapshot snapshot;
	private boolean ended;
	private int closeTimer = -1;
	private boolean resultSent;

	protected Drill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		this.player = player;
		this.level = player.level();
		this.difficulty = difficulty;
		this.count = count;
		this.variant = variant;
		this.blocks = new BlockRestorer(this.level);
	}

	public abstract String id();

	public abstract String title();

	public int accentColor() {
		return this.difficulty.color;
	}

	/** Builds structures, gives items, spawns bots. */
	protected abstract void setup();

	protected abstract void onTick();

	/** HUD lines as "label|value". */
	protected abstract List<String> hudLines();

	protected float hudProgress() {
		return -1.0F;
	}

	protected String hudSubtitle() {
		return this.difficulty.label;
	}

	// ------------------------------------------------------------------ lifecycle

	public final void start() {
		this.snapshot = PlayerSnapshot.capture(this.player);
		Backups.write(this.player, this.snapshot, null);
		this.preparePlayer();
		this.setup();
		Backups.write(this.player, this.snapshot, this.blocks);
		this.sendHud();
	}

	protected void preparePlayer() {
		this.player.stopUsingItem();
		if (this.player.containerMenu != this.player.inventoryMenu) {
			this.player.closeContainer();
		}
		this.player.getInventory().clearContent();
		this.player.removeAllEffects();
		this.player.setGameMode(GameType.SURVIVAL);
		this.player.getAbilities().flying = false;
		this.player.onUpdateAbilities();
		this.player.setHealth(this.player.getMaxHealth());
		this.player.getFoodData().setFoodLevel(20);
		this.player.getFoodData().setSaturation(10.0F);
		this.player.clearFire();
		this.player.resetFallDistance();
		this.player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false, false));
	}

	public final void tick() {
		if (this.ended) {
			return;
		}
		this.ticks++;
		if (this.closeTimer >= 0) {
			if (--this.closeTimer <= 0) {
				TrainingServer.stop(this.player, false);
			}
			return;
		}
		this.onTick();
		if (this.ticks % 5 == 0) {
			this.sendHud();
		}
	}

	/** Ends the drill, cleans everything up and restores the player. */
	public final void end() {
		if (this.ended) {
			return;
		}
		this.ended = true;
		this.onEnd();
		for (Entity entity : this.spawned) {
			if (!entity.isRemoved()) {
				entity.discard();
			}
		}
		this.spawned.clear();
		this.clearDroppedItems();
		this.blocks.restoreAll();
		if (this.snapshot != null && !this.player.isRemoved()) {
			this.snapshot.restore(this.player);
		} else if (this.snapshot != null && this.player.hasDisconnected()) {
			this.snapshot.restore(this.player);
		}
		if (this.player.level().getServer() != null) {
			Backups.delete(this.player.level().getServer(), this.player.getUUID());
		}
		ServerPlayNetworking.send(this.player, DrillHudPayload.CLEAR);
	}

	protected void onEnd() {
	}

	private void clearDroppedItems() {
		AABB area = this.cleanupArea();
		if (area == null) {
			return;
		}
		for (Entity entity : this.level.getEntitiesOfClass(Entity.class, area,
			e -> e instanceof ItemEntity || e instanceof net.minecraft.world.entity.projectile.Projectile
				|| e instanceof net.minecraft.world.entity.vehicle.minecart.AbstractMinecart
				|| e instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal
				|| e instanceof net.minecraft.world.entity.item.PrimedTnt)) {
			entity.discard();
		}
	}

	/** Area in which dropped items/projectiles are removed at the end. */
	protected @Nullable AABB cleanupArea() {
		return null;
	}

	public boolean isEnded() {
		return this.ended;
	}

	/**
	 * Sends the result and closes the drill after a short moment.
	 *
	 * @param score 0..100
	 */
	protected void finish(boolean success, int score, List<String> stats) {
		if (this.resultSent) {
			return;
		}
		this.resultSent = true;
		ServerPlayNetworking.send(this.player, new DrillResultPayload(this.id(), this.variant, this.title(), this.difficulty.ordinal(),
			success, Math.clamp(score, 0, 100), stats));
		this.title(success ? "\u00a7aGeschafft!" : "\u00a7cVerloren", "\u00a77Score \u00a7f" + Math.clamp(score, 0, 100), 5, 50, 15);
		this.closeTimer = 60;
		this.sendHud();
	}

	public boolean isFinishing() {
		return this.closeTimer >= 0;
	}

	// ------------------------------------------------------------------ hooks

	/** Return false to cancel damage to the player. */
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		return !this.isFinishing();
	}

	/** Called instead of the player's death. Health is refilled afterwards. */
	public void onPlayerWouldDie(DamageSource source) {
	}

	public void onPlayerAttack(Entity target) {
	}

	/** Blocks of the structure can not be broken by the player. */
	public boolean canBreak(net.minecraft.core.BlockPos pos) {
		return !this.blocks.isStructure(pos);
	}

	// ------------------------------------------------------------------ helpers

	protected void sendHud() {
		ServerPlayNetworking.send(this.player, new DrillHudPayload(true, this.title(), this.hudSubtitle(), this.hudLines(),
			this.hudProgress(), this.accentColor()));
	}

	protected void title(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
		this.player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
		this.player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
		this.player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
	}

	protected void sound(SoundEvent sound, float volume, float pitch) {
		this.level.playSound(null, this.player.getX(), this.player.getY(), this.player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	protected void sound(net.minecraft.core.Holder<SoundEvent> sound, float volume, float pitch) {
		this.sound(sound.value(), volume, pitch);
	}

	protected void teleport(Vec3 pos, float yRot, float xRot) {
		this.player.teleportTo(this.level, pos.x, pos.y, pos.z, java.util.Set.of(), yRot, xRot, true);
		this.player.setDeltaMovement(Vec3.ZERO);
		this.player.resetFallDistance();
	}

	protected <T extends Entity> T spawn(T entity) {
		this.level.addFreshEntity(entity);
		this.spawned.add(entity);
		return entity;
	}

	protected void healPlayerFully() {
		this.player.setHealth(this.player.getMaxHealth());
		this.player.getFoodData().setFoodLevel(20);
		this.player.getFoodData().setSaturation(10.0F);
		this.player.clearFire();
		this.player.resetFallDistance();
	}

	protected static String fmt(String pattern, Object... args) {
		return String.format(Locale.ROOT, pattern, args);
	}

	protected static String line(String label, Object value) {
		return label + "|" + value;
	}

	protected static String seconds(int ticks) {
		return fmt("%.1fs", ticks / 20.0F);
	}
}
