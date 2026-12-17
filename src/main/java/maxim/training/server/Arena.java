package maxim.training.server;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A clean floating arena above the clouds: concrete floor with a grid, an accent ring, lights and
 * invisible barrier walls. Built through a {@link BlockRestorer}, so it vanishes completely.
 */
public final class Arena {
	public final BlockPos center;
	public final int radius;

	private Arena(BlockPos center, int radius) {
		this.center = center;
		this.radius = radius;
	}

	/** Picks a height high above the player's area that stays inside the build limit. */
	public static int skyY(ServerLevel level, double playerY) {
		int wanted = Math.max(level.getSeaLevel() + 150, (int) playerY + 60);
		return Math.min(level.getMaxY() - 14, wanted);
	}

	public static Arena build(BlockRestorer blocks, BlockPos center, int radius, BlockState accent) {
		BlockState floor = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.GRAY).defaultBlockState();
		BlockState grid = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY).defaultBlockState();
		BlockState edge = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState();
		BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
		BlockState barrier = Blocks.BARRIER.defaultBlockState();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				BlockPos pos = center.offset(dx, 0, dz);
				boolean border = Math.abs(dx) == radius || Math.abs(dz) == radius;
				BlockState state;
				if (border) {
					state = edge;
				} else if (Math.abs(dx) == radius - 1 || Math.abs(dz) == radius - 1) {
					state = accent;
				} else if ((dx == 0 && dz == 0) || (Math.abs(dx) == radius / 2 && Math.abs(dz) == radius / 2)) {
					state = light;
				} else if (dx % 4 == 0 || dz % 4 == 0) {
					state = grid;
				} else {
					state = floor;
				}
				blocks.set(pos, state);
				// clear the space above the floor
				for (int y = 1; y <= 5; y++) {
					BlockPos above = pos.above(y);
					if (border) {
						blocks.set(above, barrier);
					} else if (!blocks.level().getBlockState(above).isAir()) {
						blocks.set(above, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
		// center marker
		blocks.set(center.offset(0, 0, -radius / 2), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState());
		blocks.set(center.offset(0, 0, radius / 2), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState());
		return new Arena(center, radius);
	}

	/** Spawn point of the player (south side, facing north). */
	public Vec3 playerSpawn() {
		return Vec3.atBottomCenterOf(this.center.offset(0, 1, this.radius / 2));
	}

	/** Spawn point of bot {@code index} of {@code count} (north side, spread out). */
	public Vec3 botSpawn(int index, int count) {
		int spread = Math.min(this.radius - 3, 3 + count);
		int x = count <= 1 ? 0 : Math.round(-spread + (2.0F * spread) * index / (count - 1));
		return Vec3.atBottomCenterOf(this.center.offset(x, 1, -this.radius / 2));
	}

	public AABB bounds() {
		return new AABB(this.center.getX() - this.radius, this.center.getY() - 2, this.center.getZ() - this.radius,
			this.center.getX() + this.radius + 1, this.center.getY() + 8, this.center.getZ() + this.radius + 1);
	}

	public boolean fellOff(Vec3 pos) {
		return pos.y < this.center.getY() - 6;
	}
}
