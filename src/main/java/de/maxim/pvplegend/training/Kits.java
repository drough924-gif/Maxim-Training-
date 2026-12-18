package de.maxim.pvplegend.training;

import de.maxim.pvplegend.common.PvpMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Training kits for every {@link PvpMode}. The layouts follow common community hotbars so that the hotbar trainer
 * and the bot fights train real muscle memory.
 */
public final class Kits {
	private Kits() {
	}

	/** A complete loadout: armor, offhand, hotbar (slots 0-8) and the rest of the inventory (slots 9-35). */
	public record Kit(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet, ItemStack offhand,
			List<ItemStack> hotbar, List<ItemStack> inventory) {
		public ItemStack hotbarSlot(int index) {
			return index < hotbar.size() ? hotbar.get(index) : ItemStack.EMPTY;
		}
	}

	/** Clears the inventory of {@code player} and gives the kit. Call {@link PlayerSnapshot} first! */
	public static void give(ServerPlayer player, PvpMode mode) {
		Kit kit = create(mode, player.level().registryAccess());
		Inventory inventory = player.getInventory();
		inventory.clearContent();
		for (int i = 0; i < kit.hotbar().size() && i < 9; i++) {
			inventory.setItem(i, kit.hotbar().get(i).copy());
		}
		for (int i = 0; i < kit.inventory().size() && i < 27; i++) {
			inventory.setItem(9 + i, kit.inventory().get(i).copy());
		}
		player.setItemSlot(EquipmentSlot.HEAD, kit.head().copy());
		player.setItemSlot(EquipmentSlot.CHEST, kit.chest().copy());
		player.setItemSlot(EquipmentSlot.LEGS, kit.legs().copy());
		player.setItemSlot(EquipmentSlot.FEET, kit.feet().copy());
		player.setItemSlot(EquipmentSlot.OFFHAND, kit.offhand().copy());
		inventory.setSelectedSlot(0);
		player.inventoryMenu.broadcastChanges();
	}

	public static Kit create(PvpMode mode, RegistryAccess access) {
		Factory f = new Factory(access);
		List<ItemStack> hotbar = new ArrayList<>();
		List<ItemStack> inv = new ArrayList<>();
		return switch (mode) {
			case SWORD -> {
				hotbar.add(f.of(Items.DIAMOND_SWORD).ench(Enchantments.SHARPNESS, 3).ench(Enchantments.UNBREAKING, 3).get());
				yield f.diamondArmor(3, hotbar, inv, ItemStack.EMPTY);
			}
			case AXE -> {
				hotbar.add(f.of(Items.DIAMOND_AXE).ench(Enchantments.SHARPNESS, 3).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(f.of(Items.DIAMOND_SWORD).ench(Enchantments.SHARPNESS, 3).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(f.of(Items.BOW).ench(Enchantments.POWER, 3).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(f.of(Items.CROSSBOW).ench(Enchantments.PIERCING, 1).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(ItemStack.EMPTY);
				hotbar.add(ItemStack.EMPTY);
				hotbar.add(ItemStack.EMPTY);
				hotbar.add(ItemStack.EMPTY);
				hotbar.add(new ItemStack(Items.ARROW, 16));
				yield f.diamondArmor(3, hotbar, inv, f.of(Items.SHIELD).ench(Enchantments.UNBREAKING, 3).get());
			}
			case MACE -> {
				hotbar.add(f.of(Items.DIAMOND_SWORD).ench(Enchantments.SHARPNESS, 3).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(f.of(Items.MACE).ench(Enchantments.DENSITY, 3).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(new ItemStack(Items.WIND_CHARGE, 64));
				hotbar.add(f.of(Items.DIAMOND_AXE).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(new ItemStack(Items.GOLDEN_APPLE, 8));
				hotbar.add(new ItemStack(Items.ENDER_PEARL, 8));
				inv.add(new ItemStack(Items.WIND_CHARGE, 64));
				inv.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				inv.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				Kit kit = f.diamondArmor(3, hotbar, inv, f.of(Items.SHIELD).ench(Enchantments.UNBREAKING, 3).get());
				yield new Kit(kit.head(), kit.chest(), kit.legs(),
						f.of(Items.DIAMOND_BOOTS).ench(Enchantments.PROTECTION, 3).ench(Enchantments.FEATHER_FALLING, 4).ench(Enchantments.UNBREAKING, 3).get(),
						kit.offhand(), kit.hotbar(), kit.inventory());
			}
			case CRYSTAL -> {
				hotbar.add(f.netheriteSword());
				hotbar.add(new ItemStack(Items.OBSIDIAN, 64));
				hotbar.add(new ItemStack(Items.END_CRYSTAL, 64));
				hotbar.add(new ItemStack(Items.RESPAWN_ANCHOR, 16));
				hotbar.add(new ItemStack(Items.GLOWSTONE, 64));
				hotbar.add(new ItemStack(Items.GOLDEN_APPLE, 64));
				hotbar.add(new ItemStack(Items.ENDER_PEARL, 16));
				hotbar.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				hotbar.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
				inv.add(new ItemStack(Items.END_CRYSTAL, 64));
				inv.add(new ItemStack(Items.OBSIDIAN, 64));
				inv.add(new ItemStack(Items.GLOWSTONE, 64));
				inv.add(f.of(Items.NETHERITE_PICKAXE).ench(Enchantments.EFFICIENCY, 5).ench(Enchantments.UNBREAKING, 3).get());
				for (int i = 0; i < 6; i++) {
					inv.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				}
				yield f.netheriteArmor(hotbar, inv, new ItemStack(Items.TOTEM_OF_UNDYING));
			}
			case CART -> {
				hotbar.add(f.netheriteSword());
				hotbar.add(new ItemStack(Items.RAIL, 64));
				hotbar.add(new ItemStack(Items.TNT_MINECART));
				hotbar.add(f.of(Items.BOW).ench(Enchantments.FLAME, 1).ench(Enchantments.POWER, 5).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(new ItemStack(Items.FLINT_AND_STEEL));
				hotbar.add(new ItemStack(Items.GOLDEN_APPLE, 64));
				hotbar.add(new ItemStack(Items.ENDER_PEARL, 16));
				hotbar.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				hotbar.add(new ItemStack(Items.ARROW, 64));
				for (int i = 0; i < 12; i++) {
					inv.add(new ItemStack(Items.TNT_MINECART));
				}
				inv.add(new ItemStack(Items.RAIL, 64));
				for (int i = 0; i < 6; i++) {
					inv.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				}
				yield f.netheriteArmor(hotbar, inv, new ItemStack(Items.TOTEM_OF_UNDYING));
			}
			case UHC -> {
				hotbar.add(f.of(Items.DIAMOND_SWORD).ench(Enchantments.SHARPNESS, 4).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(f.of(Items.DIAMOND_AXE).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(new ItemStack(Items.FISHING_ROD));
				hotbar.add(f.of(Items.BOW).ench(Enchantments.POWER, 2).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(new ItemStack(Items.WATER_BUCKET));
				hotbar.add(new ItemStack(Items.LAVA_BUCKET));
				hotbar.add(new ItemStack(Items.GOLDEN_APPLE, 6));
				hotbar.add(new ItemStack(Items.OAK_PLANKS, 64));
				hotbar.add(new ItemStack(Items.COBWEB, 8));
				inv.add(new ItemStack(Items.ARROW, 16));
				inv.add(new ItemStack(Items.WATER_BUCKET));
				inv.add(new ItemStack(Items.LAVA_BUCKET));
				inv.add(new ItemStack(Items.OAK_PLANKS, 64));
				inv.add(f.of(Items.CROSSBOW).ench(Enchantments.PIERCING, 1).get());
				yield f.diamondArmor(2, hotbar, inv, f.of(Items.SHIELD).ench(Enchantments.UNBREAKING, 3).get());
			}
			case POT -> {
				hotbar.add(f.of(Items.DIAMOND_SWORD).ench(Enchantments.SHARPNESS, 3).ench(Enchantments.FIRE_ASPECT, 2).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(f.potion(Items.POTION, Potions.STRONG_SWIFTNESS));
				for (int i = 2; i < 8; i++) {
					hotbar.add(f.potion(Items.SPLASH_POTION, Potions.STRONG_HEALING));
				}
				hotbar.add(new ItemStack(Items.COOKED_BEEF, 64));
				inv.add(f.potion(Items.POTION, Potions.STRONG_SWIFTNESS));
				inv.add(f.potion(Items.POTION, Potions.LONG_FIRE_RESISTANCE));
				for (int i = 0; i < 25; i++) {
					inv.add(f.potion(Items.SPLASH_POTION, Potions.STRONG_HEALING));
				}
				yield f.diamondArmor(3, hotbar, inv, ItemStack.EMPTY);
			}
			case NETHPOT -> {
				hotbar.add(f.netheriteSword());
				hotbar.add(f.potion(Items.POTION, Potions.STRONG_STRENGTH));
				hotbar.add(f.potion(Items.POTION, Potions.STRONG_SWIFTNESS));
				hotbar.add(f.potion(Items.POTION, Potions.LONG_FIRE_RESISTANCE));
				for (int i = 4; i < 8; i++) {
					hotbar.add(f.potion(Items.SPLASH_POTION, Potions.STRONG_HEALING));
				}
				hotbar.add(new ItemStack(Items.GOLDEN_APPLE, 16));
				for (int i = 0; i < 6; i++) {
					inv.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				}
				for (int i = 0; i < 18; i++) {
					inv.add(f.potion(Items.SPLASH_POTION, Potions.STRONG_HEALING));
				}
				yield f.netheriteArmor(hotbar, inv, new ItemStack(Items.TOTEM_OF_UNDYING));
			}
			case SMP -> {
				hotbar.add(f.netheriteSword());
				hotbar.add(f.of(Items.NETHERITE_AXE).ench(Enchantments.SHARPNESS, 5).ench(Enchantments.UNBREAKING, 3).get());
				hotbar.add(new ItemStack(Items.ENDER_PEARL, 16));
				hotbar.add(new ItemStack(Items.GOLDEN_APPLE, 32));
				hotbar.add(f.potion(Items.SPLASH_POTION, Potions.STRONG_HEALING));
				hotbar.add(f.potion(Items.POTION, Potions.STRONG_STRENGTH));
				hotbar.add(new ItemStack(Items.COBWEB, 16));
				hotbar.add(new ItemStack(Items.WATER_BUCKET));
				hotbar.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				for (int i = 0; i < 6; i++) {
					inv.add(new ItemStack(Items.TOTEM_OF_UNDYING));
				}
				for (int i = 0; i < 6; i++) {
					inv.add(f.potion(Items.SPLASH_POTION, Potions.STRONG_HEALING));
				}
				inv.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
				yield f.netheriteArmor(hotbar, inv, f.of(Items.SHIELD).ench(Enchantments.UNBREAKING, 3).get());
			}
		};
	}

	/** Tiny helper that creates enchanted items and potions from the registries of the current world. */
	static final class Factory {
		private final HolderLookup.RegistryLookup<Enchantment> enchantments;

		Factory(RegistryAccess access) {
			this.enchantments = access.lookupOrThrow(Registries.ENCHANTMENT);
		}

		Builder of(Item item) {
			return new Builder(new ItemStack(item));
		}

		ItemStack potion(Item item, Holder<Potion> potion) {
			return PotionContents.createItemStack(item, potion);
		}

		ItemStack netheriteSword() {
			return of(Items.NETHERITE_SWORD).ench(Enchantments.SHARPNESS, 5).ench(Enchantments.UNBREAKING, 3).get();
		}

		Kit diamondArmor(int protection, List<ItemStack> hotbar, List<ItemStack> inv, ItemStack offhand) {
			return new Kit(
					of(Items.DIAMOND_HELMET).ench(Enchantments.PROTECTION, protection).ench(Enchantments.UNBREAKING, 3).get(),
					of(Items.DIAMOND_CHESTPLATE).ench(Enchantments.PROTECTION, protection).ench(Enchantments.UNBREAKING, 3).get(),
					of(Items.DIAMOND_LEGGINGS).ench(Enchantments.PROTECTION, protection).ench(Enchantments.UNBREAKING, 3).get(),
					of(Items.DIAMOND_BOOTS).ench(Enchantments.PROTECTION, protection).ench(Enchantments.UNBREAKING, 3).get(),
					offhand, hotbar, inv);
		}

		Kit netheriteArmor(List<ItemStack> hotbar, List<ItemStack> inv, ItemStack offhand) {
			return new Kit(
					of(Items.NETHERITE_HELMET).ench(Enchantments.PROTECTION, 4).ench(Enchantments.UNBREAKING, 3).get(),
					of(Items.NETHERITE_CHESTPLATE).ench(Enchantments.PROTECTION, 4).ench(Enchantments.UNBREAKING, 3).get(),
					of(Items.NETHERITE_LEGGINGS).ench(Enchantments.BLAST_PROTECTION, 4).ench(Enchantments.UNBREAKING, 3).get(),
					of(Items.NETHERITE_BOOTS).ench(Enchantments.PROTECTION, 4).ench(Enchantments.FEATHER_FALLING, 4).ench(Enchantments.UNBREAKING, 3).get(),
					offhand, hotbar, inv);
		}

		final class Builder {
			private final ItemStack stack;

			Builder(ItemStack stack) {
				this.stack = stack;
			}

			Builder ench(ResourceKey<Enchantment> key, int level) {
				enchantments.get(key).ifPresent(holder -> stack.enchant(holder, level));
				return this;
			}

			ItemStack get() {
				return stack;
			}
		}
	}
}
