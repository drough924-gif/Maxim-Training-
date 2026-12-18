package de.maxim.pvplegend.training;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Remembers every block a training session places (arena, parkour, MLG platforms) and puts the world back exactly
 * as it was. "Wipe boxes" additionally clear everything the player placed inside the training area.
 */
public final class TempBlocks {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private final ServerLevel level;
	private final Map<BlockPos, BlockState> originals = new LinkedHashMap<>();
	private final List<BoundingBox> wipeBoxes = new ArrayList<>();

	public TempBlocks(ServerLevel level) {
		this.level = level;
	}

	public ServerLevel level() {
		return this.level;
	}

	public boolean isEmpty() {
		return this.originals.isEmpty() && this.wipeBoxes.isEmpty();
	}

	public void set(BlockPos pos, BlockState state) {
		BlockPos key = pos.immutable();
		this.originals.putIfAbsent(key, this.level.getBlockState(key));
		this.level.setBlock(key, state, FLAGS);
	}

	public boolean isTemp(BlockPos pos) {
		return this.originals.containsKey(pos);
	}

	public void addWipeBox(BoundingBox box) {
		this.wipeBoxes.add(box);
	}

	/** Clears what the player placed inside {@code box} (and loose entities), keeping the session's own blocks. */
	public void wipe(BoundingBox box) {
		BlockState air = Blocks.AIR.defaultBlockState();
		for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			if (!this.originals.containsKey(pos) && !this.level.getBlockState(pos).isAir()) {
				this.level.setBlock(pos, air, FLAGS);
			}
		}
		removeLooseEntities(this.level, AABB.of(box).inflate(1.0));
	}

	/** Removes everything this session built or the player placed and restores the original blocks. */
	public void restore() {
		BlockState air = Blocks.AIR.defaultBlockState();
		for (BoundingBox box : this.wipeBoxes) {
			for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
				if (!this.originals.containsKey(pos) && !this.level.getBlockState(pos).isAir()) {
					this.level.setBlock(pos, air, FLAGS);
				}
			}
			removeLooseEntities(this.level, AABB.of(box).inflate(2.0));
		}
		List<Map.Entry<BlockPos, BlockState>> entries = new ArrayList<>(this.originals.entrySet());
		Collections.reverse(entries);
		for (Map.Entry<BlockPos, BlockState> entry : entries) {
			this.level.setBlock(entry.getKey(), entry.getValue(), FLAGS);
		}
		this.originals.clear();
		this.wipeBoxes.clear();
	}

	/** Items, arrows, potions, crystals, TNT, boats and minecarts left over from training. */
	public static void removeLooseEntities(ServerLevel level, AABB area) {
		List<Entity> loose = level.getEntities((Entity) null, area, entity -> entity instanceof ItemEntity
				|| entity instanceof Projectile
				|| entity instanceof ExperienceOrb
				|| entity instanceof PrimedTnt
				|| entity instanceof AbstractMinecart
				|| entity instanceof AbstractBoat
				|| entity instanceof AreaEffectCloud
				|| entity instanceof FallingBlockEntity
				|| entity.getType() == EntityTypes.END_CRYSTAL);
		for (Entity entity : loose) {
			entity.discard();
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Crash-safe journal
	// ------------------------------------------------------------------------------------------------------------

	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putString("dimension", this.level.dimension().identifier().toString());
		ListTag list = new ListTag();
		for (Map.Entry<BlockPos, BlockState> entry : this.originals.entrySet()) {
			CompoundTag blockTag = new CompoundTag();
			blockTag.putInt("x", entry.getKey().getX());
			blockTag.putInt("y", entry.getKey().getY());
			blockTag.putInt("z", entry.getKey().getZ());
			blockTag.put("state", NbtUtils.writeBlockState(entry.getValue()));
			list.add(blockTag);
		}
		tag.put("blocks", list);
		ListTag boxes = new ListTag();
		for (BoundingBox box : this.wipeBoxes) {
			CompoundTag boxTag = new CompoundTag();
			boxTag.putIntArray("box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
			boxes.add(boxTag);
		}
		tag.put("wipe", boxes);
		return tag;
	}

	public static @Nullable TempBlocks load(MinecraftServer server, CompoundTag tag) {
		Identifier id = Identifier.tryParse(tag.getStringOr("dimension", ""));
		if (id == null) {
			return null;
		}
		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
		if (level == null) {
			return null;
		}
		TempBlocks blocks = new TempBlocks(level);
		for (Tag element : tag.getListOrEmpty("blocks")) {
			if (element instanceof CompoundTag blockTag) {
				BlockPos pos = new BlockPos(blockTag.getIntOr("x", 0), blockTag.getIntOr("y", 0), blockTag.getIntOr("z", 0));
				BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), blockTag.getCompoundOrEmpty("state"));
				blocks.originals.put(pos, state);
			}
		}
		for (Tag element : tag.getListOrEmpty("wipe")) {
			if (element instanceof CompoundTag boxTag) {
				int[] b = boxTag.getIntArray("box").orElse(new int[0]);
				if (b.length == 6) {
					blocks.wipeBoxes.add(new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
				}
			}
		}
		return blocks;
	}
}
