package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.entity.BotPattern;
import de.maxim.pvplegend.entity.BotRole;
import de.maxim.pvplegend.entity.PvpBot;
import de.maxim.pvplegend.net.SessionResult.Stat;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Bow range in the sky: still, strafing and far targets on floating platforms. Counts shots, hits and distance. */
final class BowSession extends TrainingSession {
	enum Layout {
		STATIC("Stehende Ziele"),
		MOVING("Bewegte Ziele"),
		LONG("Weitschuss"),
		MIXED("Gemischt");

		final String label;

		Layout(String label) {
			this.label = label;
		}

		static Layout byName(String name) {
			for (Layout layout : values()) {
				if (layout.name().equalsIgnoreCase(name)) {
					return layout;
				}
			}
			return MIXED;
		}
	}

	/** A target platform: distance along +Z, sideways offset, half width (x) and whether the bot moves. */
	private record Lane(int distance, int offsetX, int halfWidth, boolean moving) {
	}

	private final Layout layout;
	private final Difficulty difficulty;
	private final int arrows;
	private final Set<UUID> arrowsThatHit = new HashSet<>();
	private int shots;
	private int hits;
	private double longestHit;
	private int lastShotTick = -1;
	private int rangeTicks;
	private boolean done;

	BowSession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.layout = Layout.byName(request.variant());
		this.difficulty = Difficulty.byIndex(request.difficulty());
		this.arrows = Math.clamp(request.count() <= 0 ? 20 : request.count(), 5, 64);
	}

	@Override
	public String kind() {
		return "bow";
	}

	private List<Lane> lanes() {
		return switch (this.layout) {
			case STATIC -> List.of(new Lane(15, -4, 1, false), new Lane(25, 3, 1, false), new Lane(35, -1, 1, false));
			case MOVING -> List.of(new Lane(18, 0, 4, true), new Lane(28, 0, 4, true));
			case LONG -> List.of(new Lane(42, -3, 3, true), new Lane(58, 3, 3, true));
			case MIXED -> List.of(new Lane(15, -3, 1, false), new Lane(26, 0, 4, true), new Lane(44, 2, 3, true));
		};
	}

	@Override
	protected boolean begin(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos origin = player.blockPosition();
		int far = 0;
		for (Lane lane : this.lanes()) {
			far = Math.max(far, lane.distance() + 2);
		}
		Integer floorY = Arena.findSkyFloor(level, origin.getX() - 7, origin.getZ() - 3, origin.getX() + 7, origin.getZ() + far + 1, origin.getY(), 2, 8);
		if (floorY == null) {
			this.noRoom(player);
			return false;
		}
		this.takeSnapshot(player);
		TempBlocks temp = this.blocks(level);
		BlockState floor = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState edge = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		BlockState barrier = Blocks.BARRIER.defaultBlockState();
		int ox = origin.getX();
		int oz = origin.getZ();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == 2;
				temp.set(new BlockPos(ox + dx, floorY, oz + dz), ring ? edge : floor);
				if (ring) {
					temp.set(new BlockPos(ox + dx, floorY + 1, oz + dz), barrier);
				}
			}
		}
		List<Lane> lanes = this.lanes();
		List<Vec3> spots = new ArrayList<>();
		for (Lane lane : lanes) {
			int cx = ox + lane.offsetX();
			int cz = oz + lane.distance();
			for (int dx = -lane.halfWidth() - 1; dx <= lane.halfWidth() + 1; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					boolean ring = Math.abs(dx) == lane.halfWidth() + 1 || Math.abs(dz) == 2;
					temp.set(new BlockPos(cx + dx, floorY, cz + dz), ring ? edge : floor);
					if (ring) {
						temp.set(new BlockPos(cx + dx, floorY + 1, cz + dz), barrier);
					}
				}
			}
			spots.add(new Vec3(cx + 0.5, floorY + 1, cz + 0.5));
		}
		temp.addWipeBox(new BoundingBox(ox - 7, floorY - 2, oz - 3, ox + 7, floorY + 8, oz + far + 1));
		this.saveBlockJournal();

		prepare(player, GameType.SURVIVAL);
		player.getInventory().clearContent();
		player.getInventory().setItem(0, new ItemStack(Items.BOW));
		player.getInventory().setItem(1, new ItemStack(Items.ARROW, this.arrows));
		player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		player.getInventory().setSelectedSlot(0);
		player.inventoryMenu.broadcastChanges();
		this.teleport(player, new Vec3(ox + 0.5, floorY + 1, oz + 0.5), 0.0F, 0.0F);

		for (int i = 0; i < lanes.size(); i++) {
			Lane lane = lanes.get(i);
			Vec3 spot = spots.get(i);
			BotPattern pattern = lane.moving() ? (this.difficulty.ordinal() >= 3 ? BotPattern.ZIGZAG : BotPattern.STRAFE) : BotPattern.STILL;
			PvpBot bot = this.spawnBot(player, BotRole.TARGET, this.difficulty, pattern, i, lanes.size(), spot, 180.0F, spot,
					Math.max(0.5, lane.halfWidth() - 0.3));
			bot.setPreferredDistance(lane.distance());
			bot.setBotName("Ziel  " + lane.distance() + " m");
		}
		this.startCountdown(player, 3);
		return true;
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		if (!this.inCountdown() && !this.done) {
			this.rangeTicks++;
			boolean outOfArrows = !player.getInventory().contains(stack -> stack.is(Items.ARROW));
			if ((outOfArrows && this.lastShotTick >= 0 && this.ticks - this.lastShotTick > 50) || this.rangeTicks > 20 * 180) {
				this.finish(player);
			}
		}
		List<String> lines = List.of(
				row("Pfeile", this.shots + " von " + this.arrows),
				row("Treffer", this.hits),
				row("Quote", this.shots == 0 ? "–" : Math.round(this.hits * 100.0F / this.shots) + " %"),
				row("Weitester", this.longestHit <= 0.0 ? "–" : String.format(Locale.ROOT, "%.0f m", this.longestHit)));
		String subtitle = this.done ? "Fertig" : this.inCountdown() ? "Spann schon mal den Bogen" : "Volle Spannung = gerader Flug";
		this.hud(player, "Bogen  " + this.layout.label + "  " + this.difficulty.label, subtitle, lines, this.shots / (float) this.arrows, GOLD);
	}

	@Override
	public void onPlayerEntitySpawned(ServerPlayer player, Entity entity) {
		if (!this.done && entity instanceof AbstractArrow arrow && this.isPlayer(arrow.getOwner())) {
			this.shots++;
			this.lastShotTick = this.ticks;
		}
	}

	@Override
	public void onBotHurt(PvpBot bot, DamageSource source, float healthLost) {
		if (this.done || !(source.getDirectEntity() instanceof AbstractArrow arrow) || !this.isPlayer(source.getEntity())
				|| !this.arrowsThatHit.add(arrow.getUUID())) {
			return;
		}
		ServerPlayer player = this.server.getPlayerList().getPlayer(this.playerId);
		if (player == null) {
			return;
		}
		this.hits++;
		double distance = player.position().distanceTo(bot.position());
		this.longestHit = Math.max(this.longestHit, distance);
		flash(player, "Treffer", String.format(Locale.ROOT, "%.0f m", distance), GREEN);
	}

	@Override
	public boolean allowPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return false;
	}

	private void finish(ServerPlayer player) {
		this.done = true;
		float accuracy = this.shots == 0 ? 0.0F : this.hits / (float) this.shots;
		String key = "bow:" + this.layout.name().toLowerCase(Locale.ROOT) + ":" + this.difficulty.ordinal();
		List<Stat> stats = List.of(
				Stat.high("accuracy", "Trefferquote", accuracy, "pct"),
				Stat.high("hits", "Treffer", this.hits, "int"),
				Stat.high("longest", "Weitester Treffer", this.longestHit, "meters"),
				Stat.info("shots", "Pfeile", this.shots, "int"));
		String tip = accuracy < 0.3F
				? "Spann den Bogen immer ganz (etwa 1 Sekunde) und halte bei weiten Zielen etwas über den Kopf."
				: this.layout != Layout.STATIC && accuracy < 0.6F
						? "Bei laufenden Zielen vorhalten: ziel dorthin, wo der Bot in einer halben Sekunde ist, nicht wo er jetzt steht."
						: "Sauber geschossen. Probier Weitschuss oder eine höhere Stufe mit Zickzack-Zielen.";
		this.result(player, key, accuracy >= 0.5F, Math.round(accuracy * 100) + " % Treffer", tip, stats);
		this.finishLater(40);
	}
}
