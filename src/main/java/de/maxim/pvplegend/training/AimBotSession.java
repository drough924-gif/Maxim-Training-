package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.entity.BotPattern;
import de.maxim.pvplegend.entity.BotRole;
import de.maxim.pvplegend.entity.PvpBot;
import de.maxim.pvplegend.net.SessionResult.Stat;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Tracking practice: bots run around the player in one of the movement patterns and the player keeps the
 * crosshair on them. Measures how much of the time the crosshair is on a bot, and how often at head height
 * (crosshair placement). Bots can be added and removed while it runs.
 */
final class AimBotSession extends TrainingSession {
	private static final int MAX_BOTS = 8;

	private BotPattern pattern;
	private Difficulty difficulty;
	private int measuredTicks;
	private int onTargetTicks;
	private int onHeadTicks;
	private int streak;
	private int bestStreak;
	private int clicks;
	private int spawned;

	AimBotSession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.pattern = BotPattern.byName(request.variant());
		this.difficulty = Difficulty.byIndex(request.difficulty());
	}

	@Override
	public String kind() {
		return "aim";
	}

	@Override
	protected boolean begin(ServerPlayer player) {
		this.takeSnapshot(player);
		Arena arena = this.buildArena(player, 12);
		if (arena == null) {
			return false;
		}
		prepare(player, GameType.ADVENTURE);
		player.getInventory().clearContent();
		player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SWORD));
		player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		player.getInventory().setSelectedSlot(0);
		this.teleport(player, arena.center(), 0.0F, 0.0F);
		this.addBots(player, Math.clamp(this.request.count(), 1, MAX_BOTS));
		this.startCountdown(player, 3);
		return true;
	}

	private void addBots(ServerPlayer player, int count) {
		if (this.arena == null) {
			return;
		}
		int room = MAX_BOTS - this.bots.size();
		for (int i = 0; i < Math.min(count, room); i++) {
			int index = this.spawned++;
			double angle = Math.PI / 2.0 + index * 2.39996; // golden angle: never two bots in the same spot
			Vec3 center = this.arena.center();
			Vec3 pos = center.add(Math.cos(angle) * 6.0, 0.0, Math.sin(angle) * 6.0);
			float yaw = yawTowards(pos, center);
			this.spawnBot(player, BotRole.TARGET, this.difficulty, this.pattern, index, 1, pos, yaw, center, this.arena.roamRadius());
		}
	}

	/** Minecraft yaw (0 = +Z) that looks from {@code from} towards {@code to}. */
	static float yawTowards(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
	}

	@Override
	public boolean handleRequest(ServerPlayer player, TrainingRequest request) {
		if (request.kind() != TrainingRequest.Kind.AIM_BOTS || !request.flag()) {
			return false;
		}
		this.pattern = BotPattern.byName(request.variant());
		this.difficulty = Difficulty.byIndex(request.difficulty());
		this.addBots(player, Math.max(1, request.count()));
		if (this.bots.size() >= MAX_BOTS) {
			toast(player, "Arena ist voll", "Mehr als " + MAX_BOTS + " Ziel-Bots gleichzeitig gehen nicht.", GOLD);
		}
		return true;
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		if (!this.inCountdown() && !this.bots.isEmpty()) {
			this.measure(player);
		}
		List<String> lines = new ArrayList<>();
		lines.add(row("Auf dem Ziel", percent(this.onTargetTicks, this.measuredTicks)));
		lines.add(row("Kopfhöhe", percent(this.onHeadTicks, this.measuredTicks)));
		lines.add(row("Beste Serie", String.format(Locale.ROOT, "%.1f s", this.bestStreak / 20.0)));
		lines.add(row("Bots", this.bots.size() + "  " + this.pattern.label));
		String subtitle = this.inCountdown() ? "Gleich geht's los" : this.bots.isEmpty() ? "Füge im Menü Bots hinzu" : "Fadenkreuz drauf halten";
		this.hud(player, "Aim-Bots  " + this.difficulty.label, subtitle, lines, -1.0F, CYAN);
	}

	private void measure(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(48.0));
		boolean onTarget = false;
		boolean onHead = false;
		for (PvpBot bot : this.bots) {
			AABB box = bot.getBoundingBox().inflate(0.05);
			if (box.clip(eye, end).isPresent()) {
				onTarget = true;
				AABB head = new AABB(box.minX, bot.getEyeY() - 0.3, box.minZ, box.maxX, box.maxY, box.maxZ);
				onHead |= head.clip(eye, end).isPresent();
			}
		}
		this.measuredTicks++;
		if (onTarget) {
			this.onTargetTicks++;
			this.streak++;
			this.bestStreak = Math.max(this.bestStreak, this.streak);
		} else {
			this.streak = 0;
		}
		if (onHead) {
			this.onHeadTicks++;
		}
	}

	private static String percent(int part, int whole) {
		return whole == 0 ? "–" : Math.round(part * 100.0F / whole) + " %";
	}

	@Override
	public void onBotHurt(PvpBot bot, DamageSource source, float healthLost) {
		if (this.isPlayer(source.getEntity())) {
			this.clicks++;
		}
	}

	@Override
	protected void onEnd(ServerPlayer player, EndReason reason) {
		if (this.measuredTicks < 200 || (reason != EndReason.STOPPED && reason != EndReason.FINISHED)) {
			return;
		}
		float tracking = this.onTargetTicks / (float) this.measuredTicks;
		List<Stat> stats = List.of(
				Stat.high("tracking", "Auf dem Ziel", tracking, "pct"),
				Stat.high("head", "Kopfhöhe", this.onHeadTicks / (float) this.measuredTicks, "pct"),
				Stat.high("streak", "Beste Serie", this.bestStreak / 20.0, "sec"),
				Stat.info("clicks", "Treffer", this.clicks, "int"),
				Stat.info("time", "Trainiert", this.measuredTicks / 20.0, "sec"));
		String key = "aimbots:" + this.pattern.name().toLowerCase(Locale.ROOT) + ":" + this.difficulty.ordinal();
		String tip = tracking < 0.4F
				? "Bewege die Maus gleichmäßig mit dem Bot mit, statt hinterherzuspringen. Ein ruhiger Arm schlägt eine schnelle Hand."
				: this.onHeadTicks < this.onTargetTicks / 3
						? "Du triffst den Körper, aber selten den Kopf. Halte das Fadenkreuz auf Kopfhöhe, dann musst du im Kampf weniger korrigieren."
						: "Starkes Tracking. Erhöhe die Schwierigkeit oder nimm ein schnelleres Muster.";
		this.result(player, key, tracking >= 0.5F, Math.round(tracking * 100) + " % auf dem Ziel", tip, stats);
	}
}
