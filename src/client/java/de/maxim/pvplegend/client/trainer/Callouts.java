package de.maxim.pvplegend.client.trainer;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/** Short spoken names for hotbar items, the way PvP players call them out. */
public final class Callouts {
	private Callouts() {
	}

	public static String name(ItemStack stack) {
		if (stack.isEmpty()) {
			return "Leer";
		}
		if (stack.is(ItemTags.SWORDS)) {
			return "Schwert";
		}
		if (stack.is(ItemTags.AXES)) {
			return "Axt";
		}
		if (stack.is(ItemTags.SPEARS)) {
			return "Speer";
		}
		if (stack.is(ItemTags.PICKAXES)) {
			return "Spitzhacke";
		}
		if (stack.is(ItemTags.BOATS)) {
			return "Boot";
		}
		if (stack.is(Items.MACE)) {
			return "Streitkolben";
		}
		if (stack.is(Items.BOW)) {
			return "Bogen";
		}
		if (stack.is(Items.CROSSBOW)) {
			return "Armbrust";
		}
		if (stack.is(Items.TRIDENT)) {
			return "Dreizack";
		}
		if (stack.is(Items.SHIELD)) {
			return "Schild";
		}
		if (stack.is(Items.TOTEM_OF_UNDYING)) {
			return "Totem";
		}
		if (stack.is(Items.ENDER_PEARL)) {
			return "Perle";
		}
		if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
			return "Notch-Apfel";
		}
		if (stack.is(Items.GOLDEN_APPLE)) {
			return "Goldapfel";
		}
		if (stack.is(Items.WATER_BUCKET)) {
			return "Wasser";
		}
		if (stack.is(Items.LAVA_BUCKET)) {
			return "Lava";
		}
		if (stack.is(Items.POWDER_SNOW_BUCKET)) {
			return "Pulverschnee";
		}
		if (stack.is(Items.BUCKET)) {
			return "Eimer";
		}
		if (stack.is(Items.COBWEB)) {
			return "Netz";
		}
		if (stack.is(Items.END_CRYSTAL)) {
			return "Kristall";
		}
		if (stack.is(Items.OBSIDIAN)) {
			return "Obsidian";
		}
		if (stack.is(Items.RESPAWN_ANCHOR)) {
			return "Anker";
		}
		if (stack.is(Items.GLOWSTONE)) {
			return "Glowstone";
		}
		if (stack.is(Items.TNT_MINECART)) {
			return "Lore";
		}
		if (stack.is(Items.RAIL) || stack.is(Items.ACTIVATOR_RAIL) || stack.is(Items.POWERED_RAIL) || stack.is(Items.DETECTOR_RAIL)) {
			return "Schiene";
		}
		if (stack.is(Items.FLINT_AND_STEEL)) {
			return "Feuerzeug";
		}
		if (stack.is(Items.WIND_CHARGE)) {
			return "Windkugel";
		}
		if (stack.is(Items.FISHING_ROD)) {
			return "Angel";
		}
		if (stack.is(Items.SNOWBALL)) {
			return "Schneeball";
		}
		if (stack.is(Items.EGG)) {
			return "Ei";
		}
		if (stack.is(Items.ELYTRA)) {
			return "Elytra";
		}
		if (stack.is(Items.FIREWORK_ROCKET)) {
			return "Rakete";
		}
		if (stack.is(Items.LADDER)) {
			return "Leiter";
		}
		if (stack.is(Items.SLIME_BLOCK)) {
			return "Schleim";
		}
		if (stack.is(Items.HAY_BLOCK)) {
			return "Heu";
		}
		if (stack.is(Items.SCAFFOLDING)) {
			return "Gerüst";
		}
		if (stack.is(ItemTags.ARROWS)) {
			return "Pfeile";
		}
		if (stack.is(Items.EXPERIENCE_BOTTLE)) {
			return "XP";
		}
		PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
		if (potion != null) {
			return potionName(potion, stack);
		}
		if (stack.has(DataComponents.FOOD)) {
			return "Essen";
		}
		if (stack.getItem() instanceof BlockItem) {
			return "Blöcke";
		}
		return stack.getHoverName().getString();
	}

	private static String potionName(PotionContents potion, ItemStack stack) {
		String type = stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION) ? "" : "Trank ";
		for (MobEffectInstance effect : potion.getAllEffects()) {
			Holder<MobEffect> holder = effect.getEffect();
			if (holder.equals(MobEffects.INSTANT_HEALTH)) {
				return "Heiltrank";
			}
			if (holder.equals(MobEffects.STRENGTH)) {
				return "Stärke";
			}
			if (holder.equals(MobEffects.SPEED)) {
				return "Speed";
			}
			if (holder.equals(MobEffects.FIRE_RESISTANCE)) {
				return "Feuerschutz";
			}
			if (holder.equals(MobEffects.REGENERATION)) {
				return "Regeneration";
			}
			if (holder.equals(MobEffects.SLOW_FALLING)) {
				return "Sanfter Fall";
			}
			if (holder.equals(MobEffects.INSTANT_DAMAGE)) {
				return "Schadenstrank";
			}
			if (holder.equals(MobEffects.RESISTANCE)) {
				return "Resistenz";
			}
		}
		return type.isEmpty() ? "Wurftrank" : "Trank";
	}
}
