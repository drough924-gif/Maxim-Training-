package maxim.training.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Places temporary drill structures (arena, parkour, MLG towers) and puts every block back
 * exactly as it was when the drill ends. Never touches blocks with block entities.
 */
public final class BlockRestorer {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private final ServerLevel level;
	private final Map<BlockPos, BlockState> original = new LinkedHashMap<>();
	private final Map<BlockPos, BlockState> placed = new LinkedHashMap<>();

	public BlockRestorer(ServerLevel level) {
		this.level = level;
	}

	public ServerLevel level() {
		return this.level;
	}

	public boolean set(BlockPos pos, BlockState state) {
		BlockPos key = pos.immutable();
		if (!this.original.containsKey(key)) {
			if (this.level.getBlockEntity(key) != null || this.level.isOutsideBuildHeight(key)) {
				return false;
			}
			this.original.put(key, this.level.getBlockState(key));
		}
		this.placed.put(key, state);
		this.level.setBlock(key, state, FLAGS);
		return true;
	}

	public void fill(BlockPos from, BlockPos to, BlockState state) {
		for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
			this.set(pos, state);
		}
	}

	/** Re-applies the placed structure inside a box (e.g. removes water/cobwebs after an MLG). */
	public void reset(AABB box) {
		BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
		BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
		for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
			BlockState want = this.placed.get(pos);
			if (want == null) {
				want = this.original.containsKey(pos) ? this.original.get(pos) : null;
			}
			BlockState now = this.level.getBlockState(pos);
			if (want == null) {
				// a block the player placed on top of empty space
				if (!now.isAir() && this.level.getBlockEntity(pos) == null) {
					this.original.putIfAbsent(pos.immutable(), Blocks.AIR.defaultBlockState());
					this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
				}
			} else if (now != want) {
				this.level.setBlock(pos, want, FLAGS);
			}
		}
	}

	/** Remembers the current state of a box so blocks the player builds there get removed later. */
	public void track(AABB box) {
		BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
		BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
		for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
			if (!this.original.containsKey(pos) && this.level.getBlockEntity(pos) == null) {
				this.original.put(pos.immutable(), this.level.getBlockState(pos));
			}
		}
	}

	public void restoreAll() {
		List<Map.Entry<BlockPos, BlockState>> entries = new ArrayList<>(this.original.entrySet());
		for (int i = entries.size() - 1; i >= 0; i--) {
			Map.Entry<BlockPos, BlockState> entry = entries.get(i);
			if (this.level.getBlockState(entry.getKey()) != entry.getValue() && this.level.getBlockEntity(entry.getKey()) == null) {
				this.level.setBlock(entry.getKey(), entry.getValue(), FLAGS);
			}
		}
		this.original.clear();
		this.placed.clear();
	}

	/** True if the position belongs to the placed structure (not to the player's own blocks). */
	public boolean isStructure(BlockPos pos) {
		return this.placed.containsKey(pos);
	}

	public boolean isEmpty() {
		return this.original.isEmpty();
	}

	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putString("dimension", this.level.dimension().identifier().toString());
		ListTag list = new ListTag();
		for (Map.Entry<BlockPos, BlockState> entry : this.original.entrySet()) {
			CompoundTag e = new CompoundTag();
			e.putLong("pos", entry.getKey().asLong());
			e.put("state", NbtUtils.writeBlockState(entry.getValue()));
			list.add(e);
		}
		tag.put("blocks", list);
		return tag;
	}

	/** Restores a saved block list (used after a crash). */
	public static void restoreSaved(ServerLevel level, CompoundTag tag) {
		var blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
		tag.getListOrEmpty("blocks").compoundStream().forEach(e -> {
			BlockPos pos = BlockPos.of(e.getLongOr("pos", 0L));
			BlockState state = NbtUtils.readBlockState(blocks, e.getCompoundOrEmpty("state"));
			if (level.getBlockEntity(pos) == null) {
				level.setBlock(pos, state, FLAGS);
			}
		});
	}
}
