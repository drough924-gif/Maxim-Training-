package maxim.training.server;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Everything a drill changes on the player, captured before the drill starts and restored after.
 * Can be written to disk so a crash never costs Maxim his real inventory.
 */
public final class PlayerSnapshot {
	private final List<ItemStack> items;
	private final int selectedSlot;
	private final GameType gameMode;
	private final float health;
	private final int food;
	private final float saturation;
	private final List<MobEffectInstance> effects;
	private final ResourceKey<Level> dimension;
	private final Vec3 position;
	private final float yRot;
	private final float xRot;
	private final boolean flying;

	private PlayerSnapshot(List<ItemStack> items, int selectedSlot, GameType gameMode, float health, int food, float saturation,
		List<MobEffectInstance> effects, ResourceKey<Level> dimension, Vec3 position, float yRot, float xRot, boolean flying) {
		this.items = items;
		this.selectedSlot = selectedSlot;
		this.gameMode = gameMode;
		this.health = health;
		this.food = food;
		this.saturation = saturation;
		this.effects = effects;
		this.dimension = dimension;
		this.position = position;
		this.yRot = yRot;
		this.xRot = xRot;
		this.flying = flying;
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
		return new PlayerSnapshot(items, inventory.getSelectedSlot(), player.gameMode.getGameModeForPlayer(), player.getHealth(),
			player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel(), effects, player.level().dimension(),
			player.position(), player.getYRot(), player.getXRot(), player.getAbilities().flying);
	}

	public Vec3 position() {
		return this.position;
	}

	public ResourceKey<Level> dimension() {
		return this.dimension;
	}

	public void restore(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		player.stopUsingItem();
		player.containerMenu.setCarried(ItemStack.EMPTY);
		if (player.containerMenu != player.inventoryMenu) {
			// only real containers (chests, ...) need closing; the training menu may stay open
			player.closeContainer();
		}
		Inventory inventory = player.getInventory();
		inventory.clearContent();
		for (int i = 0; i < this.items.size() && i < inventory.getContainerSize(); i++) {
			inventory.setItem(i, this.items.get(i).copy());
		}
		inventory.setSelectedSlot(this.selectedSlot);
		player.removeAllEffects();
		for (MobEffectInstance effect : this.effects) {
			player.addEffect(new MobEffectInstance(effect));
		}
		player.setGameMode(this.gameMode);
		player.setHealth(Math.max(1.0F, Math.min(this.health, player.getMaxHealth())));
		player.getFoodData().setFoodLevel(this.food);
		player.getFoodData().setSaturation(this.saturation);
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
		ServerLevel level = server != null ? server.getLevel(this.dimension) : null;
		if (level == null) {
			level = player.level();
		}
		player.teleportTo(level, this.position.x, this.position.y, this.position.z, java.util.Set.of(), this.yRot, this.xRot, true);
		if (this.flying && player.getAbilities().mayfly) {
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		}
		player.inventoryMenu.broadcastChanges();
	}

	// ------------------------------------------------------------------ persistence

	public CompoundTag save(HolderLookup.Provider registries) {
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		CompoundTag tag = new CompoundTag();
		ListTag itemList = new ListTag();
		for (int i = 0; i < this.items.size(); i++) {
			ItemStack stack = this.items.get(i);
			if (stack.isEmpty()) {
				continue;
			}
			int slot = i;
			ItemStack.CODEC.encodeStart(ops, stack).result().ifPresent(encoded -> {
				CompoundTag entry = new CompoundTag();
				entry.putInt("slot", slot);
				entry.put("item", encoded);
				itemList.add(entry);
			});
		}
		tag.put("items", itemList);
		tag.putInt("size", this.items.size());
		tag.putInt("selected", this.selectedSlot);
		tag.putInt("gamemode", this.gameMode.getId());
		tag.putFloat("health", this.health);
		tag.putInt("food", this.food);
		tag.putFloat("saturation", this.saturation);
		ListTag effectList = new ListTag();
		for (MobEffectInstance effect : this.effects) {
			MobEffectInstance.CODEC.encodeStart(ops, effect).result().ifPresent(effectList::add);
		}
		tag.put("effects", effectList);
		tag.putString("dimension", this.dimension.identifier().toString());
		tag.putDouble("x", this.position.x);
		tag.putDouble("y", this.position.y);
		tag.putDouble("z", this.position.z);
		tag.putFloat("yRot", this.yRot);
		tag.putFloat("xRot", this.xRot);
		tag.putBoolean("flying", this.flying);
		return tag;
	}

	public static PlayerSnapshot load(CompoundTag tag, HolderLookup.Provider registries) {
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		int size = tag.getIntOr("size", 41);
		List<ItemStack> items = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			items.add(ItemStack.EMPTY);
		}
		tag.getListOrEmpty("items").compoundStream().forEach(entry -> {
			int slot = entry.getIntOr("slot", -1);
			Tag encoded = entry.get("item");
			if (slot >= 0 && slot < size && encoded != null) {
				ItemStack.CODEC.parse(ops, encoded).result().ifPresent(stack -> items.set(slot, stack));
			}
		});
		List<MobEffectInstance> effects = new ArrayList<>();
		for (Tag effectTag : tag.getListOrEmpty("effects")) {
			MobEffectInstance.CODEC.parse(ops, effectTag).result().ifPresent(effects::add);
		}
		ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION,
			Identifier.parse(tag.getStringOr("dimension", "minecraft:overworld")));
		Vec3 pos = new Vec3(tag.getDoubleOr("x", 0.0), tag.getDoubleOr("y", 100.0), tag.getDoubleOr("z", 0.0));
		return new PlayerSnapshot(items, tag.getIntOr("selected", 0), GameType.byId(tag.getIntOr("gamemode", 0)),
			tag.getFloatOr("health", 20.0F), tag.getIntOr("food", 20), tag.getFloatOr("saturation", 5.0F), effects, dimension, pos,
			tag.getFloatOr("yRot", 0.0F), tag.getFloatOr("xRot", 0.0F), tag.getBooleanOr("flying", false));
	}
}
