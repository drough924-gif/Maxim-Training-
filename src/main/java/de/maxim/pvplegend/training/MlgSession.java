package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.net.SessionResult.Stat;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * MLG / clutch trainer: the player drops from a platform and has to save the landing with the clutch item. Higher
 * difficulties mean higher drops, the item in a random hotbar slot and a random view direction at the start.
 */
final class MlgSession extends TrainingSession {
	enum Clutch {
		WATER("Wasser", Items.WATER_BUCKET),
		COBWEB("Spinnennetz", Items.COBWEB),
		BOAT("Boot", Items.OAK_BOAT),
		LADDER("Leiter", Items.LADDER),
		SLIME("Schleimblock", Items.SLIME_BLOCK),
		HAY("Heuballen", Items.HAY_BLOCK),
		POWDER_SNOW("Pulverschnee", Items.POWDER_SNOW_BUCKET),
		WIND_CHARGE("Windkugel", Items.WIND_CHARGE),
		RANDOM("Zufall", Items.WATER_BUCKET);

		final String label;
		final Item item;

		Clutch(String label, Item item) {
			this.label = label;
			this.item = item;
		}

		static Clutch byName(String name) {
			for (Clutch clutch : values()) {
				if (clutch.name().equalsIgnoreCase(name) || clutch.name().replace("_", "").equalsIgnoreCase(name)) {
					return clutch;
				}
			}
			return WATER;
		}
	}

	private enum Phase {
		READY,
		FALLING,
		LANDED,
		PAUSE
	}

	private static final int[] HEIGHTS = {12, 20, 30, 45, 60, 80};
	private static final int HALF = 4;

	private final Clutch clutch;
	private final Difficulty difficulty;
	private final int rounds;
	private final int height;
	private Clutch current;
	private Phase phase = Phase.READY;
	private int phaseTicks;
	private int round;
	private int successes;
	private int streak;
	private int bestStreak;
	private float fallDamage;
	private boolean defeated;
	private double lastY;
	private int stillTicks;
	private String lastResult = "–";
	private int centerX;
	private int centerZ;
	private int floorY;

	MlgSession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.clutch = Clutch.byName(request.variant());
		this.difficulty = Difficulty.byIndex(request.difficulty());
		this.rounds = Math.clamp(request.count() <= 0 ? 5 : request.count(), 1, 20);
		this.height = HEIGHTS[this.difficulty.ordinal()];
		this.current = this.clutch == Clutch.RANDOM ? Clutch.WATER : this.clutch;
	}

	@Override
	public String kind() {
		return "mlg";
	}

	@Override
	protected boolean begin(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos origin = player.blockPosition();
		Integer found = Arena.findSkyFloor(level, origin, HALF + 1, HALF + 1, 1, this.height + 4);
		if (found == null) {
			this.noRoom(player);
			return false;
		}
		this.takeSnapshot(player);
		this.centerX = origin.getX();
		this.centerZ = origin.getZ();
		this.floorY = found;
		TempBlocks temp = this.blocks(level);
		BlockState floor = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		BlockState mark = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				boolean ring = Math.max(Math.abs(dx), Math.abs(dz)) == HALF;
				temp.set(new BlockPos(this.centerX + dx, this.floorY, this.centerZ + dz), ring || dx == 0 && dz == 0 ? mark : floor);
			}
		}
		// A wall right next to the drop line, for ladder clutches.
		for (int y = this.floorY + 1; y < this.floorY + this.height; y++) {
			temp.set(new BlockPos(this.centerX + 1, y, this.centerZ), floor);
		}
		temp.addWipeBox(this.box());
		this.saveBlockJournal();
		prepare(player, GameType.SURVIVAL);
		this.startRound(player);
		return true;
	}

	private BoundingBox box() {
		return new BoundingBox(this.centerX - HALF - 1, this.floorY - 1, this.centerZ - HALF - 1, this.centerX + HALF + 1,
				this.floorY + this.height + 3, this.centerZ + HALF + 1);
	}

	private void setPlatform(boolean present) {
		if (this.blocks == null) {
			return;
		}
		BlockState state = present ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.AIR.defaultBlockState();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				this.blocks.set(new BlockPos(this.centerX + dx, this.floorY + this.height, this.centerZ + dz), state);
			}
		}
	}

	private void startRound(ServerPlayer player) {
		this.round++;
		if (this.clutch == Clutch.RANDOM) {
			Clutch[] pool = {Clutch.WATER, Clutch.COBWEB, Clutch.BOAT, Clutch.LADDER, Clutch.SLIME, Clutch.HAY, Clutch.POWDER_SNOW, Clutch.WIND_CHARGE};
			this.current = pool[player.getRandom().nextInt(pool.length)];
		}
		this.setPlatform(true);
		heal(player);
		Inventory inventory = player.getInventory();
		inventory.clearContent();
		int d = this.difficulty.ordinal();
		int slot = d <= 1 ? 0 : 1 + player.getRandom().nextInt(8);
		if (d >= 2) {
			inventory.setItem(0, new ItemStack(Items.DIAMOND_SWORD));
			Item[] filler = {Items.COBBLESTONE, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.BOW, Items.COOKED_BEEF, Items.OAK_PLANKS, Items.ARROW};
			for (int i = 1; i < 9; i++) {
				if (i != slot && player.getRandom().nextFloat() < 0.5F + d * 0.08F) {
					inventory.setItem(i, new ItemStack(filler[player.getRandom().nextInt(filler.length)]));
				}
			}
		}
		inventory.setItem(slot, new ItemStack(this.current.item, this.current == Clutch.WIND_CHARGE ? 2 : 1));
		inventory.setSelectedSlot(0);
		player.inventoryMenu.broadcastChanges();
		float yaw = d >= 4 ? player.getRandom().nextFloat() * 360.0F : 0.0F;
		this.teleport(player, new Vec3(this.centerX + 0.5, this.floorY + this.height + 1, this.centerZ + 0.5), yaw, d >= 4 ? 0.0F : 60.0F);
		this.fallDamage = 0.0F;
		this.defeated = false;
		this.phase = Phase.READY;
		this.phaseTicks = 0;
		if (this.round == 1) {
			this.startCountdown(player, 3);
		}
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		this.phaseTicks++;
		switch (this.phase) {
			case READY -> {
				boolean walkedOff = player.getY() < this.floorY + this.height + 0.5;
				if (walkedOff || !this.inCountdown() && this.phaseTicks >= (this.round == 1 ? 1 : 30)) {
					this.setPlatform(false);
					this.phase = Phase.FALLING;
					this.phaseTicks = 0;
					this.lastY = player.getY();
					this.stillTicks = 0;
				}
			}
			case FALLING -> {
				double vy = player.getY() - this.lastY;
				this.lastY = player.getY();
				boolean resting = player.onGround() || player.isInWater() || player.isPassenger() || player.onClimbable() || player.isInPowderSnow
						|| player.level().getBlockState(player.blockPosition()).is(Blocks.COBWEB);
				this.stillTicks = resting && Math.abs(vy) < 0.15 ? this.stillTicks + 1 : 0;
				if (this.stillTicks >= 8 || this.defeated || this.phaseTicks > 20 * 15) {
					this.evaluate(player);
				}
			}
			case LANDED -> {
				if (this.phaseTicks >= 25) {
					if (this.blocks != null) {
						player.stopRiding();
						this.blocks.wipe(this.box());
					}
					if (this.round >= this.rounds) {
						this.finish(player);
					} else {
						this.phase = Phase.PAUSE;
						this.phaseTicks = 0;
					}
				}
			}
			case PAUSE -> {
				if (this.phaseTicks >= 5 && !this.isFinishing()) {
					this.startRound(player);
				}
			}
		}
		List<String> lines = List.of(
				row("Geschafft", this.successes + " von " + Math.max(0, this.round - (this.phase == Phase.READY || this.phase == Phase.FALLING ? 1 : 0))),
				row("Serie", this.streak + "  (beste " + this.bestStreak + ")"),
				row("Item", this.current.label),
				row("Letzte", this.lastResult));
		String subtitle = switch (this.phase) {
			case READY -> this.inCountdown() ? "Gleich fällst du" : "Runde " + this.round + " von " + this.rounds;
			case FALLING -> "Rette dich!";
			case LANDED, PAUSE -> this.lastResult;
		};
		this.hud(player, "MLG  " + (this.clutch == Clutch.RANDOM ? "Zufall" : this.current.label) + "  " + this.height + " Blöcke", subtitle, lines,
				this.round / (float) this.rounds, this.difficulty.color);
	}

	private void evaluate(ServerPlayer player) {
		boolean saved = !this.defeated && (this.fallDamage <= 0.0F || this.current == Clutch.HAY);
		boolean timeout = this.phaseTicks > 20 * 15 && !this.defeated;
		if (saved && !timeout) {
			this.successes++;
			this.streak++;
			this.bestStreak = Math.max(this.bestStreak, this.streak);
			boolean bucketBack = this.current == Clutch.WATER && player.getInventory().contains(stack -> stack.is(Items.WATER_BUCKET));
			this.lastResult = bucketBack ? "MLG + Eimer zurück" : "MLG!";
			flash(player, "MLG!", bucketBack ? "Sogar das Wasser wieder aufgehoben" : this.current.label + " hat dich gerettet", GREEN);
		} else {
			this.streak = 0;
			this.lastResult = this.defeated ? "Gestorben" : timeout ? "Zu lange" : "Fallschaden";
			flash(player, this.lastResult, this.defeated ? "Das wäre dein Ende gewesen" : String.format(Locale.ROOT, "%.1f Herzen verloren",
					this.fallDamage / 2.0F), RED);
		}
		heal(player);
		this.phase = Phase.LANDED;
		this.phaseTicks = 0;
	}

	@Override
	public boolean allowPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return super.allowPlayerDamage(player, source, amount) && this.phase == Phase.FALLING;
	}

	@Override
	public void afterPlayerDamage(ServerPlayer player, DamageSource source, float dealt, float taken, boolean blocked) {
		if (this.phase == Phase.FALLING && source.is(DamageTypeTags.IS_FALL)) {
			this.fallDamage += taken;
		}
	}

	@Override
	protected void onPlayerDefeated(ServerPlayer player, DamageSource source) {
		if (this.phase == Phase.FALLING) {
			this.defeated = true;
			this.fallDamage = Math.max(this.fallDamage, player.getMaxHealth());
		}
	}

	private void finish(ServerPlayer player) {
		float rate = this.successes / (float) this.rounds;
		String key = "mlg:" + this.clutch.name().toLowerCase(Locale.ROOT) + ":" + this.difficulty.ordinal();
		List<Stat> stats = List.of(
				Stat.high("rate", "Quote", rate, "pct"),
				Stat.high("streak", "Beste Serie", this.bestStreak, "int"),
				Stat.info("saved", "Gerettet", this.successes, "int"),
				Stat.info("height", "Fallhöhe", this.height, "blocks"));
		String tip = rate >= 0.8F
				? "Sehr sicher. Nächste Stufe: mehr Höhe, Item in zufälligem Slot und zufällige Blickrichtung."
				: switch (this.current) {
					case WATER -> "Schau senkrecht nach unten und setz das Wasser kurz vor dem Boden (etwa 3 Blöcke darüber). Danach sofort wieder aufheben.";
					case BOAT -> "Das Boot muss liegen, bevor du landest: früher setzen und dabei direkt auf den Boden zielen.";
					case WIND_CHARGE -> "Wirf die Windkugel knapp über dem Boden direkt unter dich. Zu früh geworfen bringt sie nichts.";
					case LADDER -> "Setz die Leiter an die Wand neben dir, nicht unter dich. Die Leiter fängt dich nur, wenn du an ihr vorbeifällst.";
					default -> "Erst Slot wechseln, dann nach unten schauen, dann knapp über dem Boden platzieren. Diese Reihenfolge immer gleich üben.";
				};
		this.result(player, key, rate >= 0.6F, this.successes + " von " + this.rounds + " gerettet", tip, stats);
		this.finishLater(40);
	}
}
