package maxim.training.client.ui;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Stand-in icons for items. Item components are only bound once a world's data was loaded, so while the hub is opened
 * from the title screen (Mod Menu) no item can be drawn; the matching UI icon is shown instead.
 */
public final class ItemGlyphs {
	private static final Map<Item, String> GLYPHS = new IdentityHashMap<>();

	static {
		put("sword", Items.WOODEN_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD);
		put("axe", Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE);
		put("hammer", Items.MACE);
		put("gem", Items.END_CRYSTAL);
		put("power", Items.RESPAWN_ANCHOR);
		put("rail", Items.TNT_MINECART, Items.MINECART);
		put("apple", Items.GOLDEN_APPLE);
		put("flask", Items.SPLASH_POTION, Items.POTION);
		put("flame", Items.NETHERITE_CHESTPLATE, Items.BLAZE_POWDER);
		put("sparkles", Items.ENDER_PEARL);
		put("drop", Items.WATER_BUCKET);
		put("droplet", Items.SLIME_BALL);
		put("bow", Items.BOW, Items.CROSSBOW);
		put("crosshair", Items.TARGET);
		put("gauge", Items.COMPARATOR);
		put("shield", Items.SHIELD);
		put("layers", Items.IRON_CHESTPLATE);
		put("heart", Items.TOTEM_OF_UNDYING);
		put("timer", Items.CLOCK);
		put("locate", Items.COMPASS);
		put("wind", Items.FEATHER);
		put("move", Items.GOLDEN_BOOTS, Items.LEATHER_BOOTS);
		put("zap", Items.RABBIT_FOOT);
		put("eye", Items.SPYGLASS);
		put("strafe", Items.STICK);
	}

	private ItemGlyphs() {
	}

	private static void put(String glyph, Item... items) {
		for (Item item : items) {
			GLYPHS.put(item, glyph);
		}
	}

	/** The UI icon that stands for an item. */
	public static String of(Item item) {
		return GLYPHS.getOrDefault(item, "sparkles");
	}
}
