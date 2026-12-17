package maxim.training.server.drill;

import java.util.ArrayList;
import java.util.List;
import maxim.training.core.Difficulty;
import maxim.training.server.Arena;
import maxim.training.server.Drill;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Procedural parkour course in the sky. Every jump is checked to be possible with a sprint jump;
 * difficulty controls gap sizes, height changes, diagonals and pad sizes. Checkpoints every few
 * jumps, everything disappears on "Beenden".
 */
public class ParkourDrill extends Drill {
	/** Jumps of a course per level. */
	public static final int[] JUMPS = {12, 14, 16, 18, 20, 24};

	private static final BlockState[] PALETTE = {
		Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.MAGENTA).defaultBlockState(), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.PURPLE).defaultBlockState(),
		Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLUE).defaultBlockState(), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState(),
		Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.CYAN).defaultBlockState()
	};

	private record Pad(BlockPos pos, int size, boolean checkpoint, boolean end) {
	}

	private final List<Pad> pads = new ArrayList<>();
	private @Nullable BlockPos start;
	private Vec3 checkpoint = Vec3.ZERO;
	private int checkpointIndex;
	private int lowestY;
	private int fails;
	private boolean running;
	private int runTicks;
	private int bestPad;
	private float yaw;
	private Direction forward = Direction.NORTH;

	public ParkourDrill(ServerPlayer player, Difficulty difficulty, int count, String variant) {
		super(player, difficulty, count, variant);
	}

	@Override
	public String id() {
		return "parkour";
	}

	@Override
	public String title() {
		return "Parkour";
	}

	@Override
	public int accentColor() {
		return 0xFF22D3EE;
	}

	@Override
	protected void setup() {
		RandomSource random = this.level.getRandom();
		this.forward = this.player.getDirection();
		this.yaw = this.forward.toYRot();
		int y = Arena.skyY(this.level, this.player.getY());
		BlockPos origin = BlockPos.containing(this.player.getX(), y, this.player.getZ());
		this.start = origin;
		this.lowestY = y;
		// start platform 5x5
		this.platform(origin, 2, Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState(), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.GRAY).defaultBlockState());
		int jumps = this.difficulty.pick(JUMPS);
		int[] cur = {0, 0, 2}; // local x (right), y, z (forward) of the current pad edge
		int curSize = 2;
		for (int i = 0; i < jumps; i++) {
			int[] jump = this.pickJump(random);
			int gap = jump[0];
			int dy = jump[1];
			int dx = jump[2];
			int size = this.difficulty.ordinal() <= Difficulty.BEGINNER.ordinal() ? 1 : 0; // half-size: 0 -> 1x1, 1 -> 3x3
			boolean checkpoint = (i + 1) % 6 == 0 && i + 1 < jumps;
			if (checkpoint) {
				size = 1;
			}
			// next pad center: gap blocks of air beyond the current pad edge
			int nz = cur[2] + gap + 1 + size;
			int nx = cur[0] + dx;
			int ny = cur[1] + dy;
			BlockPos world = this.local(origin, nx, ny, nz);
			BlockState state = checkpoint ? Blocks.SEA_LANTERN.defaultBlockState() : PALETTE[(i / 3) % PALETTE.length];
			if (size == 0) {
				this.blocks.set(world, state);
			} else {
				this.platform(world, size, state, checkpoint ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState() : state);
			}
			this.pads.add(new Pad(world, size, checkpoint, false));
			this.lowestY = Math.min(this.lowestY, world.getY());
			cur = new int[]{nx, ny, nz + size};
			curSize = size;
		}
		// finish
		BlockPos end = this.local(origin, cur[0], cur[1], cur[2] + 3 + 2);
		this.platform(end, 2, Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.YELLOW).defaultBlockState());
		this.pads.add(new Pad(end, 2, true, true));
		this.blocks.track(this.courseBox());

		this.checkpoint = net.minecraft.world.phys.Vec3.atBottomCenterOf(origin).add(0, 1, 0);
		this.teleport(this.checkpoint, this.yaw, 10.0F);
		this.title("\u00a7bParkour", "\u00a77" + jumps + " Sprünge \u00b7 " + this.difficulty.label + " \u00b7 Timer startet beim Losspringen", 5, 50, 10);
	}

	/** gap, dy, dx for the next jump, always within sprint jump limits. */
	private int[] pickJump(RandomSource r) {
		int d = this.difficulty.ordinal();
		int roll = r.nextInt(100);
		if (d <= 1) {
			if (roll < 25 && d == 1) {
				return new int[]{1, 1, 0};
			}
			return new int[]{1 + r.nextInt(2), 0, r.nextInt(3) - 1};
		}
		if (d == 2) {
			if (roll < 25) {
				return new int[]{1 + r.nextInt(2), 1, 0};
			}
			if (roll < 40) {
				return new int[]{3, -1, 0};
			}
			return new int[]{2 + r.nextInt(2), 0, r.nextInt(3) - 1};
		}
		if (d == 3) {
			if (roll < 25) {
				return new int[]{2, 1, r.nextInt(3) - 1};
			}
			if (roll < 45) {
				return new int[]{3 + r.nextInt(2), -1, 0};
			}
			return new int[]{3, 0, r.nextInt(5) - 2};
		}
		// ultra / legend: max-distance sprint jumps
		if (roll < 25) {
			return new int[]{d == 5 ? 3 : 2, 1, 0};
		}
		if (roll < 45) {
			return new int[]{4, -1, r.nextInt(3) - 1};
		}
		if (roll < 60 && d == 5) {
			return new int[]{4, 0, 0};
		}
		return new int[]{3, 0, r.nextInt(5) - 2};
	}

	private BlockPos local(BlockPos origin, int x, int y, int z) {
		Direction right = this.forward.getClockWise();
		return origin.offset(this.forward.getStepX() * z + right.getStepX() * x, y, this.forward.getStepZ() * z + right.getStepZ() * x);
	}

	private void platform(BlockPos center, int half, BlockState inner, BlockState edge) {
		for (int dx = -half; dx <= half; dx++) {
			for (int dz = -half; dz <= half; dz++) {
				boolean border = Math.abs(dx) == half || Math.abs(dz) == half;
				this.blocks.set(center.offset(dx, 0, dz), border ? edge : inner);
			}
		}
	}

	private AABB courseBox() {
		AABB box = new AABB(this.start).inflate(3);
		for (Pad pad : this.pads) {
			box = box.minmax(new AABB(pad.pos()).inflate(pad.size() + 1, 2, pad.size() + 1));
		}
		return box;
	}

	@Override
	protected @Nullable AABB cleanupArea() {
		return this.start == null ? null : this.courseBox().inflate(4);
	}

	@Override
	protected void onTick() {
		Vec3 pos = this.player.position();
		if (!this.running && this.start != null && pos.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(this.start).add(0, 1, 0)) > 3.5 * 3.5) {
			this.running = true;
		}
		if (this.running && !this.isFinishing()) {
			this.runTicks++;
		}
		if (pos.y < this.lowestY - 4) {
			this.fails++;
			this.teleport(this.checkpoint, this.yaw, 10.0F);
			this.sound(SoundEvents.NOTE_BLOCK_BASS, 0.6F, 0.7F);
			return;
		}
		if (!this.player.onGround()) {
			return;
		}
		BlockPos below = BlockPos.containing(pos.x, pos.y - 0.2, pos.z);
		for (int i = 0; i < this.pads.size(); i++) {
			Pad pad = this.pads.get(i);
			if (below.getY() != pad.pos().getY() || Math.abs(below.getX() - pad.pos().getX()) > pad.size()
				|| Math.abs(below.getZ() - pad.pos().getZ()) > pad.size()) {
				continue;
			}
			this.bestPad = Math.max(this.bestPad, i + 1);
			if (pad.end()) {
				this.complete();
			} else if (pad.checkpoint() && i > this.checkpointIndex - 1 && this.checkpointIndex != i + 1) {
				this.checkpointIndex = i + 1;
				this.checkpoint = net.minecraft.world.phys.Vec3.atBottomCenterOf(pad.pos()).add(0, 1, 0);
				this.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("\u00a7bCheckpoint erreicht!"));
				this.sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, 1.2F);
			}
			break;
		}
	}

	private void complete() {
		if (this.isFinishing()) {
			return;
		}
		this.sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7F, 1.0F);
		int jumps = this.pads.size() - 1;
		float seconds = this.runTicks / 20.0F;
		float target = jumps * this.difficulty.lerp(2.2F, 1.1F);
		int score = Math.round(Math.clamp(100 - this.fails * 6 - Math.max(0, seconds - target) * 2, 10, 100));
		List<String> lines = new ArrayList<>();
		lines.add(line("Zeit", fmt("%.2fs", seconds)));
		lines.add(line("Stürze", this.fails));
		lines.add(line("Sprünge", jumps));
		lines.add(line("Zielzeit", fmt("%.1fs", target)));
		this.finish(true, score, lines);
	}

	@Override
	public boolean allowPlayerDamage(DamageSource source, float amount) {
		return false;
	}

	@Override
	protected List<String> hudLines() {
		return List.of(line("Zeit", fmt("%.1fs", this.runTicks / 20.0F)), line("Fortschritt", this.bestPad + "/" + this.pads.size()),
			line("Stürze", String.valueOf(this.fails)));
	}

	@Override
	protected float hudProgress() {
		return this.pads.isEmpty() ? 0 : this.bestPad / (float) this.pads.size();
	}
}
