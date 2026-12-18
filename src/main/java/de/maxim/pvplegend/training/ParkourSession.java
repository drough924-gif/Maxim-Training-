package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.net.SessionResult.Stat;
import de.maxim.pvplegend.net.TrainingRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * A generated jump course high in the sky. Only real, tested jump distances are used (up to a 4-block jump, a 3+1
 * and 3-wide diagonals), scaled by difficulty. Falls send the player back to the last checkpoint; when the training
 * ends every block disappears again.
 */
final class ParkourSession extends TrainingSession {
	enum Style {
		MIXED("Gemischt"),
		MOMENTUM("Momentum"),
		LADDER("Leitern"),
		DIAGONAL("Diagonal");

		final String label;

		Style(String label) {
			this.label = label;
		}

		static Style byName(String name) {
			for (Style style : values()) {
				if (style.name().equalsIgnoreCase(name)) {
					return style;
				}
			}
			return MIXED;
		}
	}

	/** One standing area of the course; the player "reaches" it by standing on any of its blocks. */
	private record Pad(List<BlockPos> blocks, BlockPos center, boolean checkpoint) {
	}

	private static final BlockState START = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState JUMP = Blocks.AMETHYST_BLOCK.defaultBlockState();
	private static final BlockState CHECKPOINT = Blocks.SEA_LANTERN.defaultBlockState();
	private static final BlockState FINISH = Blocks.GOLD_BLOCK.defaultBlockState();
	private static final BlockState PILLAR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState LADDER = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);

	private final Style style;
	private final Difficulty difficulty;
	private final int jumps;
	private final List<Pad> pads = new ArrayList<>();
	private final Map<BlockPos, Integer> padIndex = new HashMap<>();
	private int reached;
	private int checkpoint;
	private int falls;
	private int startTick = -1;
	private int finishTick = -1;

	ParkourSession(ServerPlayer player, TrainingRequest request) {
		super(player, request);
		this.style = Style.byName(request.variant());
		this.difficulty = Difficulty.byIndex(request.difficulty());
		this.jumps = Math.clamp(request.count() <= 0 ? 15 : request.count(), 5, 60);
	}

	@Override
	public String kind() {
		return "parkour";
	}

	// ------------------------------------------------------------------------------------------------------------
	// Course generation (relative to the start pad, course runs towards +Z)
	// ------------------------------------------------------------------------------------------------------------

	private final Map<BlockPos, BlockState> plan = new HashMap<>();
	private final List<Pad> planPads = new ArrayList<>();

	private void generate(RandomSource random) {
		int d = this.difficulty.ordinal();
		boolean widePads = d == 0;
		int maxFlat = d <= 1 ? 2 : 3;
		int maxUp = d <= 2 ? 1 : 2;
		int maxDown = d <= 1 ? 2 : 3;
		float hardChance = new float[]{0.2F, 0.3F, 0.45F, 0.6F, 0.75F, 0.9F}[d];
		int checkpointEvery = d <= 3 ? 5 : d == 4 ? 8 : 10;

		this.addPad(square(0, 0, 0), START, true);
		int x = 0;
		int y = 0;
		int frontZ = 1;
		boolean wide = true;
		boolean forceMax = false;
		int sinceCheckpoint = 0;
		for (int i = 0; i < this.jumps; i++) {
			boolean last = i == this.jumps - 1;
			String type = forceMax || last ? "flat" : this.pickType(random, d, y, wide);
			boolean landing = !type.equals("ladder") && !type.equals("momentum");
			boolean checkpointPad = landing && !last && ++sinceCheckpoint >= checkpointEvery;
			if (checkpointPad) {
				sinceCheckpoint = 0;
			}
			int nx = x;
			int ny = y;
			int nz;
			switch (type) {
				case "ladder" -> {
					int height = 3 + random.nextInt(d >= 3 ? 3 : 2);
					for (int h = 1; h <= height; h++) {
						this.plan.put(new BlockPos(x, y + h, frontZ + 1), LADDER);
						this.plan.put(new BlockPos(x, y + h, frontZ + 2), PILLAR);
					}
					BlockPos top = new BlockPos(x, y + height, frontZ + 2);
					this.addPad(List.of(top), JUMP, false);
					y += height;
					frontZ += 2;
					wide = false;
					continue;
				}
				case "momentum" -> {
					int run = 2 + random.nextInt(2);
					List<BlockPos> runway = new ArrayList<>();
					for (int r = 1; r <= run; r++) {
						runway.add(new BlockPos(x, y, frontZ + 1 + r));
					}
					this.addPad(runway, JUMP, false);
					frontZ += 1 + run;
					wide = false;
					forceMax = true;
					continue;
				}
				case "diag" -> {
					int[][] options = d == 0 ? new int[][]{{2, 2}} : d == 1 ? new int[][]{{2, 2}, {3, 2}} : d <= 3 ? new int[][]{{3, 2}, {3, 3}}
							: new int[][]{{3, 3}, {4, 2}};
					int[] pick = options[random.nextInt(options.length)];
					int side = x > 4 ? -1 : x < -4 ? 1 : random.nextBoolean() ? 1 : -1;
					nx = x + side * pick[0];
					nz = frontZ + pick[1];
				}
				case "up" -> {
					int gap = random.nextFloat() < hardChance ? maxUp : 1;
					ny = y + 1;
					nz = frontZ + gap + 1;
				}
				case "down" -> {
					int gap = random.nextFloat() < hardChance ? maxDown : 1 + random.nextInt(Math.max(1, maxDown - 1));
					ny = y - (d >= 2 && random.nextFloat() < 0.3F ? 2 : 1);
					nz = frontZ + gap + 1;
				}
				default -> {
					int gap = forceMax || random.nextFloat() < hardChance ? maxFlat : 1 + random.nextInt(Math.max(1, maxFlat - 1));
					if (forceMax && random.nextFloat() < 0.4F && d >= 3) {
						ny = y + 1;
						gap = maxUp;
					}
					boolean shift = gap < maxFlat && !forceMax && random.nextFloat() < 0.5F;
					nx = x + (shift ? (x > 3 ? -1 : x < -3 ? 1 : random.nextBoolean() ? 1 : -1) : 0);
					nz = frontZ + gap + 1;
				}
			}
			forceMax = false;
			if (last) {
				this.addPad(square(nx, ny, nz + 1), FINISH, true);
			} else if (checkpointPad) {
				this.addPad(square(nx, ny, nz + 1), CHECKPOINT, true);
				frontZ = nz + 2;
				x = nx;
				y = ny;
				wide = true;
				continue;
			} else if (widePads) {
				this.addPad(List.of(new BlockPos(nx - 1, ny, nz), new BlockPos(nx, ny, nz), new BlockPos(nx + 1, ny, nz)), JUMP, false);
			} else {
				this.addPad(List.of(new BlockPos(nx, ny, nz)), JUMP, false);
			}
			x = nx;
			y = ny;
			frontZ = nz;
			wide = widePads;
		}
	}

	private String pickType(RandomSource random, int d, int y, boolean wide) {
		if (y > 12) {
			return "down";
		}
		if (y < -6) {
			return "up";
		}
		String[] types;
		int[] weights;
		switch (this.style) {
			case MOMENTUM -> {
				types = new String[]{"momentum", "flat", "up", "down"};
				weights = new int[]{45, 25, 20, 10};
			}
			case LADDER -> {
				types = new String[]{"ladder", "flat", "up", "down"};
				weights = new int[]{40, 25, 20, 15};
			}
			case DIAGONAL -> {
				types = new String[]{"diag", "flat", "up", "down"};
				weights = new int[]{60, 15, 15, 10};
			}
			default -> {
				types = new String[]{"flat", "up", "down", "diag", "ladder", "momentum"};
				weights = new int[]{36, 22, 18, d >= 1 ? 12 : 0, d >= 2 ? 6 : 0, d >= 3 ? 6 : 0};
			}
		}
		int total = 0;
		for (int w : weights) {
			total += w;
		}
		int roll = random.nextInt(total);
		String type = types[types.length - 1];
		for (int i = 0; i < types.length; i++) {
			roll -= weights[i];
			if (roll < 0) {
				type = types[i];
				break;
			}
		}
		// Diagonals start from a single block's corner, so never from a wide pad.
		return wide && type.equals("diag") ? "flat" : type;
	}

	private static List<BlockPos> square(int cx, int y, int cz) {
		List<BlockPos> list = new ArrayList<>();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				list.add(new BlockPos(cx + dx, y, cz + dz));
			}
		}
		return list;
	}

	private void addPad(List<BlockPos> blocks, BlockState state, boolean checkpoint) {
		BlockPos center = blocks.get(blocks.size() / 2);
		for (BlockPos pos : blocks) {
			this.plan.put(pos, pos.equals(center) || state != CHECKPOINT ? state : JUMP);
		}
		this.planPads.add(new Pad(blocks, center, checkpoint));
	}

	// ------------------------------------------------------------------------------------------------------------
	// Session
	// ------------------------------------------------------------------------------------------------------------

	@Override
	protected boolean begin(ServerPlayer player) {
		ServerLevel level = player.level();
		this.generate(player.getRandom());
		BoundingBox shape = BoundingBox.encapsulatingPositions(this.plan.keySet()).orElseThrow();
		BlockPos origin = player.blockPosition();
		int below = -shape.minY() + 4;
		int above = shape.maxY() + 5;
		Integer floorY = Arena.findSkyFloor(level, origin.getX() + shape.minX() - 2, origin.getZ() + shape.minZ() - 2,
				origin.getX() + shape.maxX() + 2, origin.getZ() + shape.maxZ() + 2, origin.getY(), below, above);
		if (floorY == null) {
			this.noRoom(player);
			return false;
		}
		this.takeSnapshot(player);
		BlockPos offset = new BlockPos(origin.getX(), floorY, origin.getZ());
		TempBlocks temp = this.blocks(level);
		// Pillars and pads first, ladders last (they need their wall).
		this.plan.forEach((pos, state) -> {
			if (state != LADDER) {
				temp.set(pos.offset(offset), state);
			}
		});
		this.plan.forEach((pos, state) -> {
			if (state == LADDER) {
				temp.set(pos.offset(offset), state);
			}
		});
		for (Pad pad : this.planPads) {
			List<BlockPos> moved = pad.blocks().stream().map(pos -> pos.offset(offset)).toList();
			Pad placed = new Pad(moved, pad.center().offset(offset), pad.checkpoint());
			for (BlockPos pos : moved) {
				this.padIndex.put(pos, this.pads.size());
			}
			this.pads.add(placed);
		}
		temp.addWipeBox(shape.moved(offset.getX(), offset.getY(), offset.getZ()).inflatedBy(2));
		this.saveBlockJournal();

		prepare(player, GameType.ADVENTURE);
		player.getInventory().clearContent();
		player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false));
		this.respawnAt(player, 0);
		this.startCountdown(player, 3);
		return true;
	}

	private void respawnAt(ServerPlayer player, int index) {
		BlockPos center = this.pads.get(index).center();
		this.teleport(player, Vec3.atBottomCenterOf(center.above()), 0.0F, 15.0F);
	}

	@Override
	public boolean handleRequest(ServerPlayer player, TrainingRequest request) {
		if (request.kind() == TrainingRequest.Kind.PARKOUR && request.variant().equals("checkpoint")) {
			this.respawnAt(player, this.checkpoint);
			return true;
		}
		return false;
	}

	@Override
	public boolean allowPlayerDamage(ServerPlayer player, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void tickSession(ServerPlayer player) {
		if (!this.inCountdown() && this.finishTick < 0) {
			this.track(player);
		}
		int time = this.finishTick >= 0 ? this.finishTick - this.startTick : this.startTick >= 0 ? this.ticks - this.startTick : 0;
		List<String> lines = List.of(
				row("Zeit", String.format(Locale.ROOT, "%.1f s", time / 20.0)),
				row("Stürze", this.falls),
				row("Checkpoint", this.checkpoint == 0 ? "Start" : String.valueOf(this.checkpointNumber())));
		String subtitle = this.finishTick >= 0 ? "Im Ziel!" : this.inCountdown() ? "Lauf los, wenn es grün wird" : "Sprung " + this.reached + " von " + (this.pads.size() - 1);
		this.hud(player, "Parkour  " + this.style.label + "  " + this.difficulty.label, subtitle, lines,
				this.reached / (float) Math.max(1, this.pads.size() - 1), this.difficulty.color);
	}

	private int checkpointNumber() {
		int number = 0;
		for (int i = 1; i <= this.checkpoint; i++) {
			if (this.pads.get(i).checkpoint()) {
				number++;
			}
		}
		return number;
	}

	private void track(ServerPlayer player) {
		if (this.startTick < 0) {
			BlockPos start = this.pads.getFirst().center();
			if (Math.abs(player.getX() - (start.getX() + 0.5)) > 1.6 || player.getZ() - (start.getZ() + 0.5) > 1.6
					|| player.getY() > start.getY() + 2.5) {
				this.startTick = this.ticks;
			}
		}
		if (player.onGround()) {
			Integer index = this.padIndex.get(player.getOnPos());
			if (index != null && index > this.reached) {
				this.reached = index;
				Pad pad = this.pads.get(index);
				if (index == this.pads.size() - 1) {
					this.finish(player);
					return;
				}
				if (pad.checkpoint()) {
					this.checkpoint = index;
					flash(player, "Checkpoint", "Sprung " + index + " von " + (this.pads.size() - 1), CYAN);
				}
			}
		}
		int low = this.pads.get(this.reached).center().getY();
		if (this.reached + 1 < this.pads.size()) {
			low = Math.min(low, this.pads.get(this.reached + 1).center().getY());
		}
		if (player.getY() < low - 3.0) {
			this.falls++;
			this.reached = this.checkpoint;
			this.respawnAt(player, this.checkpoint);
		}
	}

	private void finish(ServerPlayer player) {
		if (this.startTick < 0) {
			this.startTick = this.ticks;
		}
		this.finishTick = this.ticks;
		double seconds = (this.finishTick - this.startTick) / 20.0;
		flash(player, "Im Ziel!", String.format(Locale.ROOT, "%.2f s", seconds), GOLD);
		String key = "parkour:" + this.style.name().toLowerCase(Locale.ROOT) + ":" + this.difficulty.ordinal() + ":" + this.jumps;
		List<Stat> stats = List.of(
				Stat.low("time", "Zeit", seconds, "sec"),
				Stat.low("falls", "Stürze", this.falls, "int"),
				Stat.info("jumps", "Sprünge", this.jumps, "int"));
		String tip = this.falls == 0
				? "Ohne Sturz durch! Probier die nächste Schwierigkeit oder einen längeren Kurs."
				: this.falls > this.jumps / 2
						? "Spring erst an der Blockkante ab und halte Sprint bis zur Landung. Bei weiten Sprüngen erst kurz anlaufen."
						: "Guter Lauf. Weniger Stürze: bei 4er-Sprüngen ganz an die Kante, und in der Luft nicht zur Seite lenken.";
		this.result(player, key, true, String.format(Locale.ROOT, "Ziel in %.2f s", seconds), tip, stats);
		this.finishLater(60);
	}

	@Override
	protected void onEnd(ServerPlayer player, EndReason reason) {
		player.removeEffect(MobEffects.NIGHT_VISION);
	}
}
