package maxim.training.core;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The PvP game modes known from the tier lists (MCTiers style). Every sector has its own kit,
 * bot behaviour and focus drills.
 */
public enum Sector {
	SWORD("sword", "Sword", Items.DIAMOND_SWORD, 0xFF38BDF8,
		"Klassisches Schwert-PvP. Combos, W-Tap, Crits und Strafen entscheiden."),
	AXE("axe", "Axe", Items.DIAMOND_AXE, 0xFFF97316,
		"Axt + Schild. Schild brechen, Stun-Hits und sauberes Blocken."),
	MACE("mace", "Mace", Items.MACE, 0xFF94A3B8,
		"Streitkolben + Windkugeln. Hoch boosten, Smash landen, Distanz halten."),
	CRYSTAL("crystal", "Crystal", Items.END_CRYSTAL, 0xFFE879F9,
		"Vanilla/Crystal-PvP. Obsidian, Kristalle, Anker und Totems."),
	CART("cart", "Cart", Items.TNT_MINECART, 0xFFEF4444,
		"TNT-Loren. Schiene legen, Lore setzen, mit Flame-Bogen zünden."),
	UHC("uhc", "UHC", Items.GOLDEN_APPLE, 0xFFFACC15,
		"Kein Regen. Bogen, Angel, Lava, Wasser und Goldäpfel."),
	POT("pot", "Pot", Items.SPLASH_POTION, 0xFFF43F5E,
		"Heiltränke werfen, Speed halten, Diamant-Gear."),
	NETH_POT("nethpot", "NethPot", Items.NETHERITE_CHESTPLATE, 0xFF7C3AED,
		"Netherite + Tränke. Lange Kämpfe, gutes Pot-Management."),
	SMP("smp", "SMP", Items.TOTEM_OF_UNDYING, 0xFF22C55E,
		"Netherite-SMP mit Schild, Perlen, Totems und Goldäpfeln."),
	DIA_SMP("diasmp", "Dia SMP", Items.DIAMOND_CHESTPLATE, 0xFF06B6D4,
		"Diamant-SMP mit Totems, Schild und Perlen.");

	private static final Sector[] VALUES = values();

	public final String id;
	public final String label;
	public final Item icon;
	public final int color;
	public final String description;

	Sector(String id, String label, Item icon, int color, String description) {
		this.id = id;
		this.label = label;
		this.icon = icon;
		this.color = color;
		this.description = description;
	}

	public boolean usesShield() {
		return this == AXE || this == SMP || this == DIA_SMP || this == MACE;
	}

	public boolean usesTotems() {
		return this == CRYSTAL || this == SMP || this == DIA_SMP || this == CART || this == NETH_POT;
	}

	public boolean usesPotions() {
		return this == POT || this == NETH_POT;
	}

	public boolean usesGapples() {
		return this == UHC || this == SMP || this == DIA_SMP || this == CRYSTAL || this == CART;
	}

	public static Sector byId(String id) {
		for (Sector sector : VALUES) {
			if (sector.id.equals(id)) {
				return sector;
			}
		}
		return SWORD;
	}

	public static Sector[] all() {
		return VALUES;
	}
}
