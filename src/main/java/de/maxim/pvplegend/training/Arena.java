package de.maxim.pvplegend.training;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A clean training arena built high in the sky above the player, only into empty air, and removed again when
 * the training ends. Dark deepslate floor with a lantern grid, a glowing crying-obsidian border and tinted glass
 * walls.
 */
public final class Arena {
	private static final int WALL_HEIGHT = 5;

	/** Look of the arena. Explosive drills get an obsidian floor that crystals and TNT cannot destroy. */
	public enum Style {
		/** Deepslate floor, lantern grid, tinted glass walls. */
		GLASS,
		/** Obsidian floor with a glowing crying-obsidian grid and invisible barrier walls: blast proof. */
		BLAST_PROOF
	}

	public final ServerLevel level;
	public final int centerX;
	public final int centerZ;
	public final int floorY;
	public final int radius;
	public final BoundingBox volume;
	private Style style = Style.GLASS;

	private Arena(ServerLevel level, int centerX, int centerZ, int floorY, int radius) {
		this.level = level;
		this.centerX = centerX;
		this.centerZ = centerZ;
		this.floorY = floorY;
		this.radius = radius;
		this.volume = new BoundingBox(centerX - radius - 1, floorY - 2, centerZ - radius - 1, centerX + radius + 1, floorY + WALL_HEIGHT + 3,
				centerZ + radius + 1);
	}

	/** Finds an empty spot high above {@code near} and builds the arena. Returns null if there is no room. */
	public static @Nullable Arena build(ServerLevel level, BlockPos near, int radius, TempBlocks blocks) {
		return build(level, near, radius, Style.GLASS, blocks);
	}

	public static @Nullable Arena build(ServerLevel level, BlockPos near, int radius, Style style, TempBlocks blocks) {
		int size = radius + 1;
		Integer floorY = findSkyFloor(level, near, size, size, 2, WALL_HEIGHT + 3);
		if (floorY == null) {
			return null;
		}
		Arena arena = new Arena(level, near.getX(), near.getZ(), floorY, radius);
		arena.style = style;
		arena.place(blocks);
		return arena;
	}

	/**
	 * Looks for a floor height high above {@code near} where the box {@code [x ± halfX, floorY - below, z ± halfZ]}
	 * to {@code floorY + above} is completely empty, so building there can never destroy anything. Prefers the
	 * highest spot. Returns null if the sky above the player is not free.
	 */
	public static @Nullable Integer findSkyFloor(ServerLevel level, BlockPos near, int halfX, int halfZ, int below, int above) {
		return findSkyFloor(level, near.getX() - halfX, near.getZ() - halfZ, near.getX() + halfX, near.getZ() + halfZ, near.getY(), below, above);
	}

	/** Like {@link #findSkyFloor(ServerLevel, BlockPos, int, int, int, int)} for any rectangular footprint. */
	public static @Nullable Integer findSkyFloor(ServerLevel level, int minX, int minZ, int maxX, int maxZ, int nearY, int below, int above) {
		int top = level.getMaxY() - above - 2;
		int[] candidates = {top, top - 24, nearY + 60 + below, top - 64, nearY + 30 + below};
		for (int floorY : candidates) {
			if (floorY - below <= level.getMinY() + 1 || floorY + above >= level.getMaxY()) {
				continue;
			}
			if (isEmpty(level, new BoundingBox(minX, floorY - below, minZ, maxX, floorY + above, maxZ))) {
				return floorY;
			}
		}
		return null;
	}

	public static boolean isEmpty(ServerLevel level, BoundingBox box) {
		for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			if (!level.getBlockState(pos).isAir()) {
				return false;
			}
		}
		return true;
	}

	private void place(TempBlocks blocks) {
		boolean blastProof = this.style == Style.BLAST_PROOF;
		BlockState floor = (blastProof ? Blocks.OBSIDIAN : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
		BlockState grid = (blastProof ? Blocks.CRYING_OBSIDIAN : Blocks.DEEPSLATE_TILES).defaultBlockState();
		BlockState lamp = (blastProof ? Blocks.CRYING_OBSIDIAN : Blocks.SEA_LANTERN).defaultBlockState();
		BlockState border = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		BlockState wall = (blastProof ? Blocks.BARRIER : Blocks.TINTED_GLASS).defaultBlockState();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -this.radius - 1; dx <= this.radius + 1; dx++) {
			for (int dz = -this.radius - 1; dz <= this.radius + 1; dz++) {
				int ring = Math.max(Math.abs(dx), Math.abs(dz));
				pos.set(this.centerX + dx, this.floorY, this.centerZ + dz);
				if (ring == this.radius + 1) {
					blocks.set(pos, border);
					for (int y = 1; y <= WALL_HEIGHT; y++) {
						blocks.set(pos.setY(this.floorY + y), wall);
					}
					continue;
				}
				boolean onGrid = dx % 5 == 0 || dz % 5 == 0;
				boolean isLamp = dx % 5 == 0 && dz % 5 == 0;
				blocks.set(pos, ring == this.radius ? border : isLamp ? lamp : onGrid ? grid : floor);
			}
		}
		blocks.addWipeBox(this.volume);
	}

	public Vec3 center() {
		return new Vec3(this.centerX + 0.5, this.floorY + 1, this.centerZ + 0.5);
	}

	/** Player start: south side of the arena, looking north... towards the bots. */
	public Vec3 playerSpawn() {
		return new Vec3(this.centerX + 0.5, this.floorY + 1, this.centerZ - this.radius + 4.5);
	}

	/** Yaw for the player at {@link #playerSpawn()} (facing +Z, towards the bots). */
	public float playerYaw() {
		return 0.0F;
	}

	public Vec3 botSpawn(int index, int count) {
		double offset = (index - (count - 1) / 2.0) * 3.0;
		return new Vec3(this.centerX + 0.5 + offset, this.floorY + 1, this.centerZ + this.radius - 4.5);
	}

	public float botYaw() {
		return 180.0F;
	}

	public double roamRadius() {
		return this.radius - 1.5;
	}

	public boolean contains(Vec3 position) {
		return position.x >= this.volume.minX() && position.x <= this.volume.maxX() + 1
				&& position.z >= this.volume.minZ() && position.z <= this.volume.maxZ() + 1
				&& position.y >= this.floorY - 1 && position.y <= this.volume.maxY() + 30;
	}
}
