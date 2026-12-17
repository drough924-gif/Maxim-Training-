package maxim.training.server;

import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import maxim.training.entity.TrainingBot;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Kits for every sector. The hotbar layout follows what most tier-list players use, so the
 * hotbar trainer can drill the exact same slots.
 */
public final class Kits {
	private Kits() {
	}

	public static ItemStack ench(ServerLevel level, Item item, Object... enchantments) {
		ItemStack stack = new ItemStack(item);
		var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		for (int i = 0; i + 1 < enchantments.length; i += 2) {
			@SuppressWarnings("unchecked")
			ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) enchantments[i];
			int lvl = (Integer) enchantments[i + 1];
			Holder<Enchantment> holder = lookup.getOrThrow(key);
			stack.enchant(holder, lvl);
		}
		return stack;
	}

	private static ItemStack potion(Item item, Holder<net.minecraft.world.item.alchemy.Potion> potion, int count) {
		ItemStack stack = PotionContents.createItemStack(item, potion);
		stack.setCount(count);
		return stack;
	}

	private static ItemStack[] armor(ServerLevel l, boolean netherite, int prot) {
		if (netherite) {
			return new ItemStack[]{
				ench(l, Items.NETHERITE_HELMET, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3),
				ench(l, Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3),
				ench(l, Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3),
				ench(l, Items.NETHERITE_BOOTS, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3)};
		}
		if (prot <= 0) {
			return new ItemStack[]{new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
				new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
		}
		return new ItemStack[]{
			ench(l, Items.DIAMOND_HELMET, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3),
			ench(l, Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3),
			ench(l, Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3),
			ench(l, Items.DIAMOND_BOOTS, Enchantments.PROTECTION, prot, Enchantments.UNBREAKING, 3)};
	}

	private static boolean netherite(Sector s) {
		return s == Sector.CRYSTAL || s == Sector.NETH_POT || s == Sector.SMP || s == Sector.CART;
	}

	private static int protection(Sector s) {
		return switch (s) {
			case SWORD -> 0;
			case AXE, MACE -> 1;
			case UHC -> 2;
			case POT, DIA_SMP -> 3;
			default -> 4;
		};
	}

	public static ItemStack weapon(ServerLevel l, Sector s) {
		return switch (s) {
			case SWORD -> new ItemStack(Items.DIAMOND_SWORD);
			case AXE -> new ItemStack(Items.DIAMOND_AXE);
			case MACE -> ench(l, Items.MACE, Enchantments.DENSITY, 3);
			case UHC -> ench(l, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3);
			case POT -> ench(l, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3);
			case DIA_SMP -> ench(l, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 5);
			default -> ench(l, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5);
		};
	}

	/** Gives the full kit of a sector to the player. Inventory must already be cleared. */
	public static void givePlayer(ServerPlayer player, Sector s) {
		ServerLevel l = player.level();
		Inventory inv = player.getInventory();
		ItemStack[] armor = armor(l, netherite(s), protection(s));
		player.setItemSlot(EquipmentSlot.HEAD, armor[0]);
		player.setItemSlot(EquipmentSlot.CHEST, armor[1]);
		player.setItemSlot(EquipmentSlot.LEGS, armor[2]);
		player.setItemSlot(EquipmentSlot.FEET, armor[3]);
		switch (s) {
			case SWORD -> {
				inv.setItem(0, weapon(l, s));
			}
			case AXE -> {
				inv.setItem(0, new ItemStack(Items.DIAMOND_AXE));
				inv.setItem(1, new ItemStack(Items.DIAMOND_SWORD));
				inv.setItem(2, new ItemStack(Items.CROSSBOW));
				inv.setItem(3, new ItemStack(Items.BOW));
				inv.setItem(8, new ItemStack(Items.ARROW, 16));
				player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			}
			case MACE -> {
				inv.setItem(0, ench(l, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3));
				inv.setItem(1, weapon(l, s));
				inv.setItem(2, new ItemStack(Items.WIND_CHARGE, 64));
				inv.setItem(3, new ItemStack(Items.DIAMOND_AXE));
				inv.setItem(4, new ItemStack(Items.GOLDEN_APPLE, 8));
				player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			}
			case CRYSTAL -> {
				inv.setItem(0, weapon(l, s));
				inv.setItem(1, new ItemStack(Items.OBSIDIAN, 64));
				inv.setItem(2, new ItemStack(Items.END_CRYSTAL, 64));
				inv.setItem(3, new ItemStack(Items.RESPAWN_ANCHOR, 16));
				inv.setItem(4, new ItemStack(Items.GLOWSTONE, 32));
				inv.setItem(5, new ItemStack(Items.GOLDEN_APPLE, 32));
				inv.setItem(6, new ItemStack(Items.ENDER_PEARL, 16));
				inv.setItem(7, new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
				inv.setItem(8, new ItemStack(Items.TOTEM_OF_UNDYING));
				for (int i = 9; i < 15; i++) {
					inv.setItem(i, new ItemStack(Items.TOTEM_OF_UNDYING));
				}
				inv.setItem(15, new ItemStack(Items.END_CRYSTAL, 64));
				inv.setItem(16, new ItemStack(Items.OBSIDIAN, 64));
				player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			}
			case CART -> {
				inv.setItem(0, weapon(l, s));
				inv.setItem(1, new ItemStack(Items.RAIL, 64));
				inv.setItem(2, new ItemStack(Items.TNT_MINECART, 32));
				inv.setItem(3, ench(l, Items.BOW, Enchantments.FLAME, 1, Enchantments.POWER, 5));
				inv.setItem(4, new ItemStack(Items.FLINT_AND_STEEL));
				inv.setItem(5, new ItemStack(Items.GOLDEN_APPLE, 32));
				inv.setItem(6, new ItemStack(Items.ENDER_PEARL, 16));
				inv.setItem(7, new ItemStack(Items.COBWEB, 16));
				inv.setItem(8, new ItemStack(Items.TOTEM_OF_UNDYING));
				inv.setItem(9, new ItemStack(Items.ARROW, 64));
				inv.setItem(10, new ItemStack(Items.TNT_MINECART, 32));
				inv.setItem(11, new ItemStack(Items.RAIL, 64));
				player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
			}
			case UHC -> {
				inv.setItem(0, weapon(l, s));
				inv.setItem(1, ench(l, Items.DIAMOND_AXE, Enchantments.SHARPNESS, 1));
				inv.setItem(2, ench(l, Items.BOW, Enchantments.POWER, 3));
				inv.setItem(3, new ItemStack(Items.FISHING_ROD));
				inv.setItem(4, new ItemStack(Items.LAVA_BUCKET));
				inv.setItem(5, new ItemStack(Items.WATER_BUCKET));
				inv.setItem(6, new ItemStack(Items.GOLDEN_APPLE, 6));
				inv.setItem(7, new ItemStack(Items.COBWEB, 8));
				inv.setItem(8, new ItemStack(Items.OAK_PLANKS, 64));
				inv.setItem(9, new ItemStack(Items.ARROW, 32));
				inv.setItem(10, new ItemStack(Items.LAVA_BUCKET));
				inv.setItem(11, new ItemStack(Items.WATER_BUCKET));
				inv.setItem(12, new ItemStack(Items.COBBLESTONE, 64));
				player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			}
			case POT, NETH_POT -> {
				inv.setItem(0, weapon(l, s));
				inv.setItem(1, potion(Items.POTION, Potions.STRONG_SWIFTNESS, 1));
				inv.setItem(2, new ItemStack(Items.COOKED_BEEF, 64));
				for (int i = 3; i < 9; i++) {
					inv.setItem(i, potion(Items.SPLASH_POTION, Potions.STRONG_HEALING, 1));
				}
				for (int i = 9; i < 36; i++) {
					inv.setItem(i, potion(Items.SPLASH_POTION, Potions.STRONG_HEALING, 1));
				}
				inv.setItem(9, potion(Items.POTION, Potions.STRONG_SWIFTNESS, 1));
				inv.setItem(10, potion(Items.POTION, Potions.LONG_FIRE_RESISTANCE, 1));
				if (s == Sector.NETH_POT) {
					inv.setItem(11, potion(Items.POTION, Potions.STRONG_STRENGTH, 1));
					inv.setItem(12, new ItemStack(Items.TOTEM_OF_UNDYING));
				}
			}
			case SMP, DIA_SMP -> {
				inv.setItem(0, weapon(l, s));
				inv.setItem(1, s == Sector.SMP
					? ench(l, Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5)
					: ench(l, Items.DIAMOND_AXE, Enchantments.SHARPNESS, 5));
				inv.setItem(2, new ItemStack(Items.GOLDEN_APPLE, 32));
				inv.setItem(3, new ItemStack(Items.ENDER_PEARL, 16));
				inv.setItem(4, ench(l, Items.CROSSBOW, Enchantments.UNBREAKING, 3));
				inv.setItem(5, new ItemStack(Items.WIND_CHARGE, 32));
				inv.setItem(6, new ItemStack(Items.COBWEB, 16));
				inv.setItem(7, new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
				inv.setItem(8, new ItemStack(Items.TOTEM_OF_UNDYING));
				for (int i = 9; i < 13; i++) {
					inv.setItem(i, new ItemStack(Items.TOTEM_OF_UNDYING));
				}
				inv.setItem(13, new ItemStack(Items.ARROW, 64));
				player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
			}
		}
		inv.setSelectedSlot(0);
		player.inventoryMenu.broadcastChanges();
	}

	/** Equips a bot with the sector's weapon, armour, offhand and heal items. */
	public static void equipBot(TrainingBot bot, ServerLevel l, Sector s, Difficulty d) {
		ItemStack[] armor = armor(l, netherite(s), protection(s));
		bot.setItemSlot(EquipmentSlot.HEAD, armor[0]);
		bot.setItemSlot(EquipmentSlot.CHEST, armor[1]);
		bot.setItemSlot(EquipmentSlot.LEGS, armor[2]);
		bot.setItemSlot(EquipmentSlot.FEET, armor[3]);
		ItemStack weapon = switch (s) {
			case AXE -> new ItemStack(Items.DIAMOND_AXE);
			case MACE -> ench(l, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 3);
			case SMP -> ench(l, Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5);
			default -> weapon(l, s);
		};
		bot.setItemSlot(EquipmentSlot.MAINHAND, weapon);
		if (s.usesShield()) {
			bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		} else if (s.usesTotems() && d.ordinal() >= Difficulty.HARD.ordinal()) {
			bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		}
		int heals = d.pick(0, 1, 2, 3, 4, 6);
		if (s.usesPotions()) {
			bot.setHealItems(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_HEALING), heals * 2);
		} else if (s.usesGapples()) {
			bot.setHealItems(new ItemStack(Items.GOLDEN_APPLE), heals);
		}
	}
}
