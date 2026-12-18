package de.maxim.pvplegend.training;

import de.maxim.pvplegend.PvpLegend;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.entity.BotListener;
import de.maxim.pvplegend.entity.BotPattern;
import de.maxim.pvplegend.entity.BotRole;
import de.maxim.pvplegend.entity.ModEntities;
import de.maxim.pvplegend.entity.PvpBot;
import de.maxim.pvplegend.net.Notice;
import de.maxim.pvplegend.net.SessionHud;
import de.maxim.pvplegend.net.SessionResult;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Base class of every server-side training. A session owns everything it changes (bots, temporary blocks, the
 * player's inventory, health, game mode and position) and puts all of it back when it ends, however it ends.
 * Sessions live on the server thread only.
 */
public abstract class TrainingSession implements BotListener {
	public static final int GREEN = 0xFF3DDC84;
	public static final int RED = 0xFFFF4D5E;
	public static final int GOLD = 0xFFF5C542;
	public static final int CYAN = 0xFF4FE3E0;
	public static final int VIOLET = 0xFFA66BFF;
	public static final int WHITE = 0xFFEDE9F5;

	private static final Identifier FREEZE_ID = PvpLegend.id("countdown_freeze");
	private static final AttributeModifier FREEZE = new AttributeModifier(FREEZE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	protected final MinecraftServer server;
	protected final UUID playerId;
	protected final TrainingRequest request;
	protected final List<PvpBot> bots = new ArrayList<>();
	protected @Nullable PlayerSnapshot snapshot;
	protected @Nullable TempBlocks blocks;
	protected @Nullable Arena arena;
	/** Ticks since the session started. */
	protected int ticks;
	private int countdownTicks;
	private int finishTimer = -1;
	private boolean movedPlayer;
	private boolean ended;
	private @Nullable SessionHud lastHud;

	protected TrainingSession(ServerPlayer player, TrainingRequest request) {
		this.server = player.level().getServer();
		this.playerId = player.getUUID();
		this.request = request;
	}

	// ------------------------------------------------------------------------------------------------------------
	// What subclasses implement
	// ------------------------------------------------------------------------------------------------------------

	/** Short id shown to the client so it can pick icons and wording ("fight", "aim", "parkour", ...). */
	public abstract String kind();

	/** Prepares world and player. Returns false (after telling the player why) if the training cannot start. */
	protected abstract boolean begin(ServerPlayer player);

	/** Called every server tick while the session runs, the countdown included. */
	protected abstract void tickSession(ServerPlayer player);

	/** Called once when the session ends, before bots, blocks and the player are restored. */
	protected void onEnd(ServerPlayer player, EndReason reason) {
	}

	/** Called when the start countdown reaches zero. */
	protected void onCountdownDone(ServerPlayer player) {
	}

	/** The player would lose the round (health reached zero). The session already healed the player. */
	protected void onPlayerDefeated(ServerPlayer player, DamageSource source) {
	}

	/** May the player take this damage? Return false to cancel it (parkour falls, countdown). */
	public boolean allowPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return !this.inCountdown() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	/** The player took damage (after armor, absorption and blocking). */
	public void afterPlayerDamage(ServerPlayer player, DamageSource source, float dealt, float taken, boolean blocked) {
	}

	/** The player starts an attack on {@code target}; called before vanilla applies it. */
	public void beforePlayerAttack(ServerPlayer player, Entity target) {
	}

	/** An entity owned by the player appeared (arrows, potions, crystals, wind charges, minecarts). */
	public void onPlayerEntitySpawned(ServerPlayer player, Entity entity) {
	}

	/** A follow-up request while this session runs (add bots, change pattern). Return true if handled. */
	public boolean handleRequest(ServerPlayer player, TrainingRequest request) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Lifecycle (driven by ServerTraining)
	// ------------------------------------------------------------------------------------------------------------

	final boolean start(ServerPlayer player) {
		return this.begin(player);
	}

	final void tick(ServerPlayer player) {
		this.ticks++;
		this.bots.removeIf(Entity::isRemoved);
		if (this.countdownTicks > 0) {
			this.countdownTicks--;
			if (this.countdownTicks == 0) {
				setFrozen(player, false);
				this.onCountdownDone(player);
			}
		}
		this.tickSession(player);
		if (this.finishTimer > 0 && --this.finishTimer == 0) {
			ServerTraining.stop(player, EndReason.FINISHED);
		}
	}

	/** Cleans everything up. {@code player} is null if the player is not online any more. */
	final void end(@Nullable ServerPlayer player, EndReason reason) {
		if (this.ended) {
			return;
		}
		this.ended = true;
		if (player != null) {
			try {
				this.onEnd(player, reason);
			} catch (RuntimeException e) {
				PvpLegend.LOG.error("Training {} failed while ending", this.kind(), e);
			}
			setFrozen(player, false);
		}
		this.clearBots();
		if (this.blocks != null) {
			this.blocks.restore();
			ServerTraining.deleteBlockJournal(this.server, this.playerId);
		}
		if (player != null) {
			if (this.snapshot != null) {
				if (reason == EndReason.DEATH) {
					ServerTraining.restoreAfterRespawn(this.playerId, this.snapshot, this.movedPlayer);
				} else {
					this.snapshot.restore(player, this.movedPlayer);
					ServerTraining.deleteSnapshot(this.server, this.playerId);
				}
			}
			send(player, SessionHud.INACTIVE);
		}
	}

	public boolean hasEnded() {
		return this.ended;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Player death: a training never really kills the player
	// ------------------------------------------------------------------------------------------------------------

	/**
	 * Called when the player takes fatal damage. Totems still work like in a real fight; otherwise the player is
	 * healed and the session decides what a "death" means. Only damage that ignores invulnerability (/kill, the
	 * void) really kills, and then the kit is cleared first so nothing drops.
	 */
	public final boolean allowPlayerDeath(ServerPlayer player, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			player.getInventory().clearContent();
			ServerTraining.stopNextTick(player, EndReason.DEATH);
			return true;
		}
		if (player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.TOTEM_OF_UNDYING)
				|| player.getItemInHand(InteractionHand.OFF_HAND).is(Items.TOTEM_OF_UNDYING)) {
			return true;
		}
		heal(player);
		this.onPlayerDefeated(player, source);
		return false;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Helpers for subclasses
	// ------------------------------------------------------------------------------------------------------------

	/** Saves inventory, health, effects, game mode and position, both in memory and on disk (crash safe). */
	protected void takeSnapshot(ServerPlayer player) {
		if (this.snapshot == null) {
			this.snapshot = PlayerSnapshot.capture(player);
			ServerTraining.saveSnapshot(player, this.snapshot);
		}
	}

	protected TempBlocks blocks(ServerLevel level) {
		if (this.blocks == null) {
			this.blocks = new TempBlocks(level);
		}
		return this.blocks;
	}

	/** Writes the block journal, so a crash can never leave training blocks in the world. */
	protected void saveBlockJournal() {
		if (this.blocks != null) {
			ServerTraining.saveBlockJournal(this.server, this.playerId, this.blocks);
		}
	}

	/** Builds an arena high above the player. Tells the player and returns null if there is no free sky. */
	protected @Nullable Arena buildArena(ServerPlayer player, int radius) {
		return this.buildArena(player, radius, Arena.Style.GLASS);
	}

	protected @Nullable Arena buildArena(ServerPlayer player, int radius, Arena.Style style) {
		ServerLevel level = player.level();
		Arena built = Arena.build(level, player.blockPosition(), radius, style, this.blocks(level));
		if (built == null) {
			noRoom(player);
			return null;
		}
		this.arena = built;
		this.saveBlockJournal();
		return built;
	}

	protected void noRoom(ServerPlayer player) {
		toast(player, "Kein Platz am Himmel", "Über dir ist kein freier Himmel. Geh unter freien Himmel und starte noch einmal.", RED);
	}

	/** Teleports the player (velocity and fall distance reset) and remembers to bring them back afterwards. */
	protected void teleport(ServerPlayer player, Vec3 pos, float yaw, float pitch) {
		player.stopRiding();
		player.teleportTo(player.level(), pos.x, pos.y, pos.z, Set.of(), yaw, pitch, true);
		player.resetFallDistance();
		player.clearFire();
		this.movedPlayer = true;
	}

	protected static void heal(ServerPlayer player) {
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0F);
		player.clearFire();
		player.resetFallDistance();
	}

	/** Prepares the player for a fight: full health and hunger, no effects, chosen game mode. */
	protected static void prepare(ServerPlayer player, GameType mode) {
		player.removeAllEffects();
		player.setAbsorptionAmount(0.0F);
		heal(player);
		if (player.gameMode() != mode) {
			player.setGameMode(mode);
		}
		player.getAbilities().flying = false;
		player.onUpdateAbilities();
	}

	protected void startCountdown(ServerPlayer player, int seconds) {
		this.countdownTicks = seconds * 20;
		setFrozen(player, true);
		for (PvpBot bot : this.bots) {
			bot.freeze(this.countdownTicks);
		}
	}

	protected boolean inCountdown() {
		return this.countdownTicks > 0;
	}

	/** Ends the session after {@code delayTicks} (lets the player see the final moment). */
	protected void finishLater(int delayTicks) {
		if (this.finishTimer < 0) {
			this.finishTimer = Math.max(1, delayTicks);
		}
	}

	protected boolean isFinishing() {
		return this.finishTimer >= 0;
	}

	private static void setFrozen(ServerPlayer player, boolean frozen) {
		for (var attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
			AttributeInstance instance = player.getAttribute(attribute);
			if (instance != null) {
				instance.removeModifier(FREEZE_ID);
				if (frozen) {
					instance.addTransientModifier(FREEZE);
				}
			}
		}
	}

	protected PvpBot spawnBot(ServerPlayer player, BotRole role, Difficulty difficulty, BotPattern pattern, int index, int groupSize, Vec3 pos,
			float yaw, Vec3 anchor, double roamRadius) {
		ServerLevel level = player.level();
		PvpBot bot = ModEntities.BOT.create(level, EntitySpawnReason.COMMAND);
		if (bot == null) {
			throw new IllegalStateException("Could not create training bot");
		}
		bot.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);
		bot.setYHeadRot(yaw);
		bot.setYBodyRot(yaw);
		bot.setup(player, role, difficulty, pattern, index, groupSize, anchor, roamRadius, this);
		level.addFreshEntity(bot);
		this.bots.add(bot);
		return bot;
	}

	protected void clearBots() {
		for (PvpBot bot : this.bots) {
			bot.detachListener();
			bot.discard();
		}
		this.bots.clear();
	}

	/** Removes one bot of this session. Returns false if it does not belong to the session. */
	boolean removeBot(int entityId) {
		for (PvpBot bot : this.bots) {
			if (bot.getId() == entityId) {
				bot.detachListener();
				bot.discard();
				this.bots.remove(bot);
				return true;
			}
		}
		return false;
	}

	protected int aliveBots() {
		int alive = 0;
		for (PvpBot bot : this.bots) {
			if (bot.isAlive()) {
				alive++;
			}
		}
		return alive;
	}

	protected boolean isOwnBot(Entity entity) {
		return entity instanceof PvpBot bot && this.bots.contains(bot);
	}

	protected boolean isPlayer(@Nullable Entity entity) {
		return entity != null && entity.getUUID().equals(this.playerId);
	}

	protected int countdownSeconds() {
		return (this.countdownTicks + 19) / 20;
	}

	protected void hud(ServerPlayer player, String title, String subtitle, List<String> lines, float progress, int accent) {
		float rounded = progress < 0.0F ? -1.0F : Math.round(Math.min(1.0F, progress) * 400.0F) / 400.0F;
		SessionHud hud = new SessionHud(true, this.kind(), title, subtitle, List.copyOf(lines), rounded, accent, this.countdownSeconds());
		if (!hud.equals(this.lastHud)) {
			this.lastHud = hud;
			send(player, hud);
		}
	}

	protected static String row(String label, Object value) {
		return label + "\t" + value;
	}

	protected void result(ServerPlayer player, String key, boolean success, String headline, String detail, List<SessionResult.Stat> stats) {
		send(player, new SessionResult(this.kind(), key, success, headline, detail, List.copyOf(stats)));
	}

	protected static void toast(ServerPlayer player, String title, String text, int color) {
		send(player, Notice.toast(title, text, color));
	}

	protected static void flash(ServerPlayer player, String title, String text, int color) {
		send(player, Notice.flash(title, text, color));
	}

	public static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	protected static String seconds(int ticks) {
		int total = ticks / 20;
		return String.format("%d:%02d", total / 60, total % 60);
	}
}
