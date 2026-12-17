package maxim.training.client.data;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * Short German PvP names for hotbar items: "Schwert" for every sword, "Goldapfel", "Enderperle",
 * ... so the hotbar trainer can call them out. Anything without a PvP name uses the game's own
 * item name.
 */
public final class ItemNames {
	private ItemNames() {
	}

	public static String of(ItemStack stack) {
		if (stack.isEmpty()) {
			return "Leer";
		}
		String name = pvpName(stack);
		return name != null ? name : stack.getHoverName().getString();
	}

	private static String pvpName(ItemStack s) {
		// weapons and tools
		if (s.is(ItemTags.SWORDS)) {
			return "Schwert";
		}
		if (s.is(ItemTags.AXES)) {
			return "Axt";
		}
		if (s.is(Items.MACE)) {
			return "Streitkolben";
		}
		if (s.is(ItemTags.SPEARS)) {
			return "Speer";
		}
		if (s.is(Items.TRIDENT)) {
			return "Dreizack";
		}
		if (s.is(ItemTags.PICKAXES)) {
			return "Spitzhacke";
		}
		if (s.is(ItemTags.SHOVELS)) {
			return "Schaufel";
		}
		if (s.is(ItemTags.HOES)) {
			return "Hacke";
		}
		if (s.is(Items.BOW)) {
			return "Bogen";
		}
		if (s.is(Items.CROSSBOW)) {
			return "Armbrust";
		}
		if (s.is(ItemTags.ARROWS)) {
			return "Pfeile";
		}
		if (s.is(Items.SHIELD)) {
			return "Schild";
		}
		if (s.is(Items.FISHING_ROD)) {
			return "Angel";
		}
		// healing and utility
		if (s.is(Items.ENCHANTED_GOLDEN_APPLE)) {
			return "Gott-Apfel";
		}
		if (s.is(Items.GOLDEN_APPLE)) {
			return "Goldapfel";
		}
		if (s.is(Items.TOTEM_OF_UNDYING)) {
			return "Totem";
		}
		if (s.is(Items.ENDER_PEARL)) {
			return "Enderperle";
		}
		if (s.is(Items.WIND_CHARGE)) {
			return "Windkugel";
		}
		if (s.is(Items.CHORUS_FRUIT)) {
			return "Chorusfrucht";
		}
		if (s.is(Items.EXPERIENCE_BOTTLE)) {
			return "XP-Flasche";
		}
		if (s.is(Items.SPLASH_POTION) || s.is(Items.POTION) || s.is(Items.LINGERING_POTION)) {
			return potionName(s);
		}
		if (s.is(Items.COOKED_BEEF)) {
			return "Steak";
		}
		if (s.is(Items.GOLDEN_CARROT)) {
			return "Goldkarotte";
		}
		// buckets and clutch blocks
		if (s.is(Items.WATER_BUCKET)) {
			return "Wassereimer";
		}
		if (s.is(Items.LAVA_BUCKET)) {
			return "Lavaeimer";
		}
		if (s.is(Items.POWDER_SNOW_BUCKET)) {
			return "Pulverschnee";
		}
		if (s.is(Items.MILK_BUCKET)) {
			return "Milch";
		}
		if (s.is(Items.BUCKET)) {
			return "Eimer";
		}
		if (s.is(Items.COBWEB)) {
			return "Spinnennetz";
		}
		if (s.is(Items.SLIME_BLOCK)) {
			return "Schleimblock";
		}
		if (s.is(Items.HAY_BLOCK)) {
			return "Heuballen";
		}
		if (s.is(Items.LADDER)) {
			return "Leiter";
		}
		if (s.is(Items.SCAFFOLDING)) {
			return "Gerüst";
		}
		if (s.is(Items.VINE) || s.is(Items.WEEPING_VINES) || s.is(Items.TWISTING_VINES)) {
			return "Ranken";
		}
		if (s.is(ItemTags.BOATS) || s.is(ItemTags.CHEST_BOATS)) {
			return "Boot";
		}
		// crystal and cart pvp
		if (s.is(Items.END_CRYSTAL)) {
			return "Endkristall";
		}
		if (s.is(Items.OBSIDIAN)) {
			return "Obsidian";
		}
		if (s.is(Items.RESPAWN_ANCHOR)) {
			return "Seelenanker";
		}
		if (s.is(Items.GLOWSTONE)) {
			return "Leuchtstein";
		}
		if (s.is(Items.TNT_MINECART)) {
			return "TNT-Lore";
		}
		if (s.is(ItemTags.RAILS)) {
			return "Schienen";
		}
		if (s.is(Items.TNT)) {
			return "TNT";
		}
		if (s.is(Items.FLINT_AND_STEEL)) {
			return "Feuerzeug";
		}
		if (s.is(Items.FIRE_CHARGE)) {
			return "Feuerkugel";
		}
		if (s.is(ItemTags.BEDS)) {
			return "Bett";
		}
		// throwables and movement
		if (s.is(Items.SNOWBALL)) {
			return "Schneeball";
		}
		if (s.is(ItemTags.EGGS)) {
			return "Ei";
		}
		if (s.is(Items.FIREWORK_ROCKET)) {
			return "Rakete";
		}
		if (s.is(Items.ELYTRA)) {
			return "Elytra";
		}
		// armor (swapping it on the hotbar is a real technique)
		if (s.is(ItemTags.HEAD_ARMOR)) {
			return "Helm";
		}
		if (s.is(ItemTags.CHEST_ARMOR)) {
			return "Brustpanzer";
		}
		if (s.is(ItemTags.LEG_ARMOR)) {
			return "Beinschutz";
		}
		if (s.is(ItemTags.FOOT_ARMOR)) {
			return "Stiefel";
		}
		// building blocks
		if (s.is(ItemTags.PLANKS)) {
			return "Bretter";
		}
		if (s.is(ItemTags.WOOL)) {
			return "Wolle";
		}
		if (s.is(ItemTags.LOGS)) {
			return "Holz";
		}
		if (s.is(ItemTags.CONCRETE)) {
			return "Beton";
		}
		if (s.is(Items.COBBLESTONE) || s.is(Items.STONE) || s.is(Items.COBBLED_DEEPSLATE)) {
			return "Steine";
		}
		if (s.is(ItemTags.SHULKER_BOXES)) {
			return "Shulker-Kiste";
		}
		return null;
	}

	private static String potionName(ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		Holder<MobEffect> effect = null;
		if (contents != null) {
			for (MobEffectInstance instance : contents.getAllEffects()) {
				effect = instance.getEffect();
				break;
			}
		}
		String base = effect == null ? "Wasser" : effectName(effect);
		boolean splash = stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
		return splash ? base + "-Wurftrank" : base + "-Trank";
	}

	private static String effectName(Holder<MobEffect> effect) {
		if (effect.is(MobEffects.INSTANT_HEALTH)) {
			return "Heil";
		}
		if (effect.is(MobEffects.STRENGTH)) {
			return "Stärke";
		}
		if (effect.is(MobEffects.SPEED)) {
			return "Speed";
		}
		if (effect.is(MobEffects.FIRE_RESISTANCE)) {
			return "Feuerschutz";
		}
		if (effect.is(MobEffects.REGENERATION)) {
			return "Regenerations";
		}
		if (effect.is(MobEffects.INSTANT_DAMAGE)) {
			return "Schadens";
		}
		if (effect.is(MobEffects.POISON)) {
			return "Gift";
		}
		if (effect.is(MobEffects.SLOWNESS)) {
			return "Langsamkeits";
		}
		if (effect.is(MobEffects.WEAKNESS)) {
			return "Schwäche";
		}
		if (effect.is(MobEffects.RESISTANCE)) {
			return "Resistenz";
		}
		if (effect.is(MobEffects.SLOW_FALLING)) {
			return "Sturzfeder";
		}
		if (effect.is(MobEffects.JUMP_BOOST)) {
			return "Sprung";
		}
		if (effect.is(MobEffects.INVISIBILITY)) {
			return "Unsichtbarkeits";
		}
		return "Effekt";
	}
}
