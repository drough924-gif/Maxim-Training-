package de.maxim.pvplegend.common;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The competitive PvP game modes (the "Sektoren"), named the way the PvP community and tier lists name them.
 * Kits for each mode live in {@code de.maxim.pvplegend.training.Kits}.
 */
public enum PvpMode {
	SWORD("Sword", "Reines Schwert-PvP: Timing, W-Tap und Combos.", 0xFF38BDF8, true),
	AXE("Axe", "Axt & Schild: Schilde brechen, Crits und kluge Trades.", 0xFFF97316, true),
	MACE("Mace", "Streitkolben & Windkugeln: Smash-Combos und Stun-Slams.", 0xFFA78BFA, true),
	CRYSTAL("Crystal", "Endkristalle, Obsidian, Anker und Totems in Höchstgeschwindigkeit.", 0xFFF472B6, false),
	CART("Cart", "TNT-Loren mit Schienen und Flammenbogen.", 0xFFEF4444, false),
	UHC("UHC", "Kein Auto-Heilen: Goldäpfel, Eimer, Angel und Bogen.", 0xFFFBBF24, true),
	POT("Pot", "Diamant-Ausrüstung mit Heil- und Stärketränken.", 0xFFF43F5E, true),
	NETHPOT("NethPot", "Netherite, Tränke und Totems: der Endgegner-Modus.", 0xFF94A3B8, true),
	SMP("SMP", "Survival-PvP: Perlen, Goldäpfel, Totems und Schild.", 0xFF34D399, true);

	public final String label;
	public final String tagline;
	public final int color;
	/** Whether the bots can play this mode (crystal and cart are trained with drills instead). */
	public final boolean botFights;

	PvpMode(String label, String tagline, int color, boolean botFights) {
		this.label = label;
		this.tagline = tagline;
		this.color = color;
		this.botFights = botFights;
	}

	public Item icon() {
		return switch (this) {
			case SWORD -> Items.DIAMOND_SWORD;
			case AXE -> Items.DIAMOND_AXE;
			case MACE -> Items.MACE;
			case CRYSTAL -> Items.END_CRYSTAL;
			case CART -> Items.TNT_MINECART;
			case UHC -> Items.LAVA_BUCKET;
			case POT -> Items.SPLASH_POTION;
			case NETHPOT -> Items.NETHERITE_CHESTPLATE;
			case SMP -> Items.ENDER_PEARL;
		};
	}

	public static PvpMode byName(String name) {
		for (PvpMode mode : values()) {
			if (mode.name().equalsIgnoreCase(name)) {
				return mode;
			}
		}
		return SWORD;
	}
}
