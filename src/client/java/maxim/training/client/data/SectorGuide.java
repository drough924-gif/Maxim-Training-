package maxim.training.client.data;

import java.util.List;
import maxim.training.client.data.Drills.Drill;
import maxim.training.core.Sector;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.jspecify.annotations.Nullable;

/**
 * Everything the sectors page shows about a game mode: the idea, the kit, tips from the tier-list players, the drills
 * that train it and the techniques it needs.
 */
public final class SectorGuide {
	private SectorGuide() {
	}

	/** One slot of the kit preview; {@link #EMPTY} for a free slot. */
	public record KitItem(Item item, int count, @Nullable Holder<Potion> potion) {
		public static final KitItem EMPTY = new KitItem(Items.AIR, 0, null);

		/** Only call once {@link maxim.training.client.ui.Gfx#itemsReady()} is true. */
		public ItemStack stack() {
			if (this.potion != null) {
				ItemStack stack = PotionContents.createItemStack(this.item, this.potion);
				stack.setCount(this.count);
				return stack;
			}
			return new ItemStack(this.item, this.count);
		}

		public boolean isEmpty() {
			return this.item == Items.AIR;
		}
	}

	/**
	 * @param about      what the mode is about, in two sentences
	 * @param armor      the armor of the kit
	 * @param hotbar     the nine hotbar slots of the kit, the same as {@code Kits.givePlayer} hands out
	 * @param offhand    the second hand
	 * @param tips       tips from the tier-list players
	 * @param drills     drills that train the mode, the most important first
	 * @param techniques ids of the techniques ({@link Techniques}) the mode needs
	 */
	public record Guide(Sector sector, String about, String armor, List<KitItem> hotbar, KitItem offhand, List<String> tips,
		List<Drill> drills, List<String> techniques) {
	}

	private static KitItem kit(Item item) {
		return new KitItem(item, 1, null);
	}

	private static KitItem kit(Item item, int count) {
		return new KitItem(item, count, null);
	}

	private static KitItem potion(Item item, Holder<Potion> potion) {
		return new KitItem(item, 1, potion);
	}

	private static final KitItem NONE = KitItem.EMPTY;

	private static List<KitItem> potHotbar(Item sword) {
		KitItem heal = potion(Items.SPLASH_POTION, Potions.STRONG_HEALING);
		return List.of(kit(sword), potion(Items.POTION, Potions.STRONG_SWIFTNESS), kit(Items.COOKED_BEEF, 64), heal, heal, heal, heal, heal, heal);
	}

	private static List<KitItem> smpHotbar(Item sword, Item axe) {
		return List.of(kit(sword), kit(axe), kit(Items.GOLDEN_APPLE, 32), kit(Items.ENDER_PEARL, 16), kit(Items.CROSSBOW),
			kit(Items.WIND_CHARGE, 32), kit(Items.COBWEB, 16), kit(Items.EXPERIENCE_BOTTLE, 64), kit(Items.TOTEM_OF_UNDYING));
	}

	private static final List<Guide> ALL = List.of(
		new Guide(Sector.SWORD,
			"Nur Schwert und Rüstung, sonst nichts. Hier zählen Timing, Rückstoß und Bewegung, also die reinen PvP-Basics.",
			"Diamant-Rüstung ohne Verzauberung",
			List.of(kit(Items.DIAMOND_SWORD), NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE), NONE,
			List.of(
				"Volle Schläge statt Spam: das Schwert lädt gut eine halbe Sekunde.",
				"Erster Treffer mit Sprint, danach W-Tap oder S-Tap für die Combo.",
				"Krits nur, wenn der Gegner nah bleibt: im Sprung sprintest du nicht.",
				"Strafe seitlich, damit er dich schwer trifft."),
			List.of(Drills.COMBO, Drills.STRAFE, Drills.PLACEMENT),
			List.of("timing", "wtap", "stap", "crit", "strafe", "hitselect", "jumpreset", "combo")),
		new Guide(Sector.AXE,
			"Axt, Schild und Fernkampf. Wer den Schild des Gegners bricht und selbst richtig blockt, gewinnt den Schlagabtausch.",
			"Diamant-Rüstung \u00b7 Schutz I",
			List.of(kit(Items.DIAMOND_AXE), kit(Items.DIAMOND_SWORD), kit(Items.CROSSBOW), kit(Items.BOW), NONE, NONE, NONE, NONE,
				kit(Items.ARROW, 16)), kit(Items.SHIELD),
			List.of(
				"Gegner blockt? Axt auf den Schild: dann kann er 5 Sekunden nicht blocken.",
				"Die Axt lädt etwa eine Sekunde: jeder Schlag muss sitzen.",
				"Schild hoch, wenn der Gegner mit voller Anzeige kommt.",
				"Nach dem Schildbruch sofort mit dem Schwert nachsetzen."),
			List.of(Drills.SHIELD, Drills.COMBO, Drills.HOTBAR),
			List.of("shield", "timing", "crit", "hitselect", "hotbar")),
		new Guide(Sector.MACE,
			"Streitkolben und Windkugeln: Höhe ist Schaden. Je tiefer du fällst, bevor du triffst, desto härter der Smash.",
			"Diamant-Rüstung \u00b7 Schutz I",
			List.of(kit(Items.DIAMOND_SWORD), kit(Items.MACE), kit(Items.WIND_CHARGE, 64), kit(Items.DIAMOND_AXE), kit(Items.GOLDEN_APPLE, 8),
				NONE, NONE, NONE, NONE), kit(Items.SHIELD),
			List.of(
				"Der Schaden kommt aus der Fallhöhe: Windkugel unter dich, hoch, runter, smashen.",
				"Stun-Slam: Axt auf den Schild und im selben Moment der Streitkolben.",
				"Eine Windkugel kurz vor dem Boden fängt auch deinen eigenen Fall ab.",
				"Bleib in Bewegung, damit dich der Gegner nicht von oben erwischt."),
			List.of(Drills.MACE, Drills.SHIELD, Drills.HOTBAR),
			List.of("stunslam", "shield", "hotbar", "crit")),
		new Guide(Sector.CRYSTAL,
			"Endkristalle, Obsidian, Anker und Totems in Höchstgeschwindigkeit. Wer schneller platziert und zündet, gewinnt.",
			"Netherite-Rüstung \u00b7 Schutz IV",
			List.of(kit(Items.NETHERITE_SWORD), kit(Items.OBSIDIAN, 64), kit(Items.END_CRYSTAL, 64), kit(Items.RESPAWN_ANCHOR, 16),
				kit(Items.GLOWSTONE, 32), kit(Items.GOLDEN_APPLE, 32), kit(Items.ENDER_PEARL, 16), kit(Items.EXPERIENCE_BOTTLE, 64),
				kit(Items.TOTEM_OF_UNDYING)), kit(Items.TOTEM_OF_UNDYING),
			List.of(
				"Immer ein Totem in der zweiten Hand und Ersatz in der Hotbar.",
				"Obsidian, Kristall, Schlag: so schnell wie möglich wiederholen.",
				"Der Anker ist deine zweite Waffe: laden, zünden, Abstand halten.",
				"Nie direkt neben dem eigenen Kristall stehen."),
			List.of(Drills.CRYSTAL, Drills.HOTBAR),
			List.of("crystal", "anchor", "totem", "hotbar")),
		new Guide(Sector.CART,
			"TNT-Loren mit Schienen und Flammenbogen: riesiger Schaden auf einen Schlag, wenn die Kombo sitzt.",
			"Netherite-Rüstung \u00b7 Schutz IV",
			List.of(kit(Items.NETHERITE_SWORD), kit(Items.RAIL, 64), kit(Items.TNT_MINECART, 32), kit(Items.BOW), kit(Items.FLINT_AND_STEEL),
				kit(Items.GOLDEN_APPLE, 32), kit(Items.ENDER_PEARL, 16), kit(Items.COBWEB, 16), kit(Items.TOTEM_OF_UNDYING)),
			kit(Items.TOTEM_OF_UNDYING),
			List.of(
				"Schiene, TNT-Lore, Flammenpfeil: das ist die Grundkombo.",
				"Schiene und Lore direkt nebeneinander in die Hotbar legen.",
				"Schieß aus Abstand, damit dich die Explosion nicht selbst trifft.",
				"Ein Totem in der zweiten Hand verzeiht Fehler."),
			List.of(Drills.CART, Drills.BOW, Drills.HOTBAR),
			List.of("cart", "bow", "hotbar", "totem")),
		new Guide(Sector.UHC,
			"Kein natürliches Heilen: Goldäpfel, Eimer, Angel und Bogen entscheiden. Jedes verlorene Herz bleibt weg.",
			"Diamant-Rüstung \u00b7 Schutz II",
			List.of(kit(Items.DIAMOND_SWORD), kit(Items.DIAMOND_AXE), kit(Items.BOW), kit(Items.FISHING_ROD), kit(Items.LAVA_BUCKET),
				kit(Items.WATER_BUCKET), kit(Items.GOLDEN_APPLE, 6), kit(Items.COBWEB, 8), kit(Items.OAK_PLANKS, 64)), kit(Items.SHIELD),
			List.of(
				"Goldäpfel sind dein Leben: iss sie, wenn du Abstand hast.",
				"Die Angel bringt den Gegner aus dem Rhythmus und öffnet Combos.",
				"Wasser und Lava blocken Wege und machen Druck.",
				"Bogen für den Abstand, Schwert für den Nahkampf."),
			List.of(Drills.UHC, Drills.BOW, Drills.MLG),
			List.of("wtap", "strafe", "bow", "mlg", "combo")),
		new Guide(Sector.POT,
			"Diamant-Ausrüstung mit Heil- und Speed-Tränken. Wer seine Tränke besser einteilt, steht am Ende noch.",
			"Diamant-Rüstung \u00b7 Schutz III",
			potHotbar(Items.DIAMOND_SWORD), NONE,
			List.of(
				"Heiltränke werfen, während du dich zurückziehst.",
				"Speed trinkst du schon vor dem Kampf.",
				"Zähl deine Tränke: wer zuerst leer ist, verliert meistens.",
				"Combos sind doppelt wichtig: jeder Treffer kostet den Gegner Tränke."),
			List.of(Drills.POT, Drills.COMBO, Drills.STRAFE),
			List.of("pot", "combo", "wtap", "hotbar")),
		new Guide(Sector.NETH_POT,
			"Netherite, Tränke und Totems: lange, harte Kämpfe. Geduld und sauberes Heilen schlagen wildes Draufhauen.",
			"Netherite-Rüstung \u00b7 Schutz IV",
			potHotbar(Items.NETHERITE_SWORD), NONE,
			List.of(
				"Netherite hält viel aus: Kämpfe dauern länger, Geduld zahlt sich aus.",
				"Heil dich früh, nicht erst bei einem Herz.",
				"Volle Schläge und Krits sind gegen Netherite besonders wichtig.",
				"Totem in die zweite Hand und sofort ein neues nachlegen."),
			List.of(Drills.POT, Drills.COMBO, Drills.STRAFE),
			List.of("pot", "totem", "crit", "combo")),
		new Guide(Sector.SMP,
			"Survival-PvP in Netherite: Perlen, Goldäpfel, Totems, Schild und alles, was die Welt hergibt.",
			"Netherite-Rüstung \u00b7 Schutz IV",
			smpHotbar(Items.NETHERITE_SWORD, Items.NETHERITE_AXE), kit(Items.SHIELD),
			List.of(
				"Perlen zum Fliehen und zum Angreifen.",
				"Goldäpfel im richtigen Moment, nicht mitten im Schlagabtausch.",
				"Schild nur kurz hoch: gegen Axt-Spieler bricht er sonst.",
				"Gegen mehrere Gegner: nie einen im Rücken haben."),
			List.of(Drills.SHIELD, Drills.COMBO, Drills.MLG),
			List.of("shield", "totem", "multi", "hitselect", "mlg")),
		new Guide(Sector.DIA_SMP,
			"Wie SMP, nur in Diamant. Die Rüstung hält weniger aus, deshalb sind die Kämpfe kürzer und Fehler kosten sofort.",
			"Diamant-Rüstung \u00b7 Schutz III",
			smpHotbar(Items.DIAMOND_SWORD, Items.DIAMOND_AXE), kit(Items.SHIELD),
			List.of(
				"Diamant hält weniger aus als Netherite: jeder volle Treffer zählt.",
				"Wird es eng, kommt das Totem in die zweite Hand, der Schild nur, wenn du sicher stehst.",
				"Mit einer Perle Abstand gewinnen und dann in Ruhe einen Goldapfel essen.",
				"Gegen die Axt den Schild nur kurz hochnehmen, sonst ist er 5 Sekunden weg."),
			List.of(Drills.SHIELD, Drills.COMBO, Drills.BOW),
			List.of("shield", "totem", "wtap", "crit", "mlg"))
	);

	public static Guide of(Sector sector) {
		for (Guide guide : ALL) {
			if (guide.sector() == sector) {
				return guide;
			}
		}
		throw new IllegalArgumentException("no guide for " + sector);
	}
}
