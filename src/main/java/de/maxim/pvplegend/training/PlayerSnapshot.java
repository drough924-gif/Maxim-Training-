package de.maxim.pvplegend.training;

import com.mojang.serialization.DynamicOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

/**
 * Everything a training session may change about a player: inventory, health, hunger, effects, game mode and
 * position. Saved to disk while a session runs so nothing is lost if the game crashes.
 */
public final class PlayerSnapshot {
	private final List<ItemStack> items;
	private final int selectedSlot;
	private final float health;
	private final float absorption;
	private final int food;
	private final float saturation;
	private final List<MobEffectInstance> effects;
	private final GameType gameType;
	private final ResourceKey<Level> dimension;
	private final double x;
	private final double y;
	private final double z;
	private final float yRot;
	private final float xRot;

	private PlayerSnapshot(List<ItemStack> items, int selectedSlot, float health, float absorption, int food, float saturation,
			List<MobEffectInstance> effects, GameType gameType, ResourceKey<Level> dimension, double x, double y, double z, float yRot,
			float xRot) {
		this.items = items;
		this.selectedSlot = selectedSlot;
		this.health = health;
		this.absorption = absorption;
		this.food = food;
		this.saturation = saturation;
		this.effects = effects;
		this.gameType = gameType;
		this.dimension = dimension;
		this.x = x;
		this.y = y;
		this.z = z;
		this.yRot = yRot;
		this.xRot = xRot;
	}

	public static PlayerSnapshot capture(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		List<ItemStack> items = new ArrayList<>(inventory.getContainerSize());
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			items.add(inventory.getItem(i).copy());
		}
		List<MobEffectInstance> effects = new ArrayList<>();
		for (MobEffectInstance effect : player.getActiveEffects()) {
			effects.add(new MobEffectInstance(effect));
		}
		return new PlayerSnapshot(items, inventory.getSelectedSlot(), player.getHealth(), player.getAbsorptionAmount(),
				player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel(), effects, player.gameMode(),
				player.level().dimension(), player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
	}

	/** Puts the player back exactly as they were. */
	public void restore(ServerPlayer player, boolean teleport) {
		this.restoreInventory(player);
		if (player.gameMode() != this.gameType) {
			player.setGameMode(this.gameType);
		}
		player.removeAllEffects();
		for (MobEffectInstance effect : this.effects) {
			player.addEffect(new MobEffectInstance(effect));
		}
		player.setHealth(Math.max(1.0F, this.health));
		player.setAbsorptionAmount(this.absorption);
		player.getFoodData().setFoodLevel(this.food);
		player.getFoodData().setSaturation(this.saturation);
		player.clearFire();
		player.resetFallDistance();
		if (teleport) {
			ServerLevel level = player.level().getServer().getLevel(this.dimension);
			if (level == null) {
				level = player.level();
			}
			player.teleportTo(level, this.x, this.y, this.z, Set.of(), this.yRot, this.xRot, true);
			player.setDeltaMovement(0.0, 0.0, 0.0);
			player.resetFallDistance();
		}
	}

	public void restoreInventory(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		inventory.clearContent();
		for (int i = 0; i < this.items.size() && i < inventory.getContainerSize(); i++) {
			inventory.setItem(i, this.items.get(i).copy());
		}
		inventory.setSelectedSlot(this.selectedSlot);
		player.containerMenu.broadcastChanges();
		player.inventoryMenu.broadcastChanges();
	}

	public ResourceKey<Level> dimension() {
		return this.dimension;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Disk format
	// ------------------------------------------------------------------------------------------------------------

	public CompoundTag save(RegistryAccess access) {
		DynamicOps<Tag> ops = access.createSerializationContext(NbtOps.INSTANCE);
		CompoundTag tag = new CompoundTag();
		ListTag itemList = new ListTag();
		for (ItemStack stack : this.items) {
			itemList.add(ItemStack.OPTIONAL_CODEC.encodeStart(ops, stack).result().orElseGet(CompoundTag::new));
		}
		tag.put("items", itemList);
		tag.putInt("selected", this.selectedSlot);
		tag.putFloat("health", this.health);
		tag.putFloat("absorption", this.absorption);
		tag.putInt("food", this.food);
		tag.putFloat("saturation", this.saturation);
		ListTag effectList = new ListTag();
		for (MobEffectInstance effect : this.effects) {
			MobEffectInstance.CODEC.encodeStart(ops, effect).result().ifPresent(effectList::add);
		}
		tag.put("effects", effectList);
		tag.putString("gamemode", this.gameType.getName());
		tag.putString("dimension", this.dimension.identifier().toString());
		tag.putDouble("x", this.x);
		tag.putDouble("y", this.y);
		tag.putDouble("z", this.z);
		tag.putFloat("yRot", this.yRot);
		tag.putFloat("xRot", this.xRot);
		return tag;
	}

	public static PlayerSnapshot load(CompoundTag tag, RegistryAccess access) {
		DynamicOps<Tag> ops = access.createSerializationContext(NbtOps.INSTANCE);
		List<ItemStack> items = new ArrayList<>();
		for (Tag itemTag : tag.getListOrEmpty("items")) {
			items.add(ItemStack.OPTIONAL_CODEC.parse(ops, itemTag).result().orElse(ItemStack.EMPTY));
		}
		List<MobEffectInstance> effects = new ArrayList<>();
		for (Tag effectTag : tag.getListOrEmpty("effects")) {
			MobEffectInstance.CODEC.parse(ops, effectTag).result().ifPresent(effects::add);
		}
		Identifier dimensionId = Identifier.tryParse(tag.getStringOr("dimension", "minecraft:overworld"));
		ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION,
				dimensionId != null ? dimensionId : Identifier.withDefaultNamespace("overworld"));
		return new PlayerSnapshot(items, tag.getIntOr("selected", 0), tag.getFloatOr("health", 20.0F), tag.getFloatOr("absorption", 0.0F),
				tag.getIntOr("food", 20), tag.getFloatOr("saturation", 5.0F), effects,
				GameType.byName(tag.getStringOr("gamemode", "survival"), GameType.SURVIVAL), dimension,
				tag.getDoubleOr("x", 0.0), tag.getDoubleOr("y", 100.0), tag.getDoubleOr("z", 0.0), tag.getFloatOr("yRot", 0.0F),
				tag.getFloatOr("xRot", 0.0F));
	}
}
