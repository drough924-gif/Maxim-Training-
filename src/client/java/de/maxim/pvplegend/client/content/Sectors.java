package de.maxim.pvplegend.client.content;

import de.maxim.pvplegend.common.PvpMode;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What each game mode (Sektor) is about: tips, matching drills and guides. */
public final class Sectors {
	/** A dummy drill the server can run. {@code id} is the server's drill name. */
	public enum Drill {
		COMBO("Combo-Drill", "Volle Schläge, Krits und Combos am Dummy.", Items.IRON_SWORD),
		STRAFE("Strafe-Drill", "Der Dummy weicht aus: bleib dran und triff trotzdem.", Items.RABBIT_FOOT),
		SHIELD("Schild brechen", "Axt auf den Schild, dann sofort nachsetzen.", Items.SHIELD),
		STUNSLAM("Stun-Slam", "Schild mit der Axt brechen und direkt mit dem Streitkolben slammen.", Items.MACE),
		CRYSTAL("Kristall-Speed", "Obsidian, Kristall, zünden: so schnell wie möglich.", Items.END_CRYSTAL),
		ANCHOR("Anker-Drill", "Anker setzen, mit Glowstone laden und zünden.", Items.RESPAWN_ANCHOR),
		CART("Cart-Drill", "Schiene, TNT-Lore und Flammenpfeil.", Items.TNT_MINECART),
		POT("Pot-Heilen", "Du verlierst ständig Leben: heil dich mit Wurftränken hoch.", Items.SPLASH_POTION);

		public final String label;
		public final String description;
		public final Item icon;

		Drill(String label, String description, Item icon) {
			this.label = label;
			this.description = description;
			this.icon = icon;
		}

		/** Whether the drill gives the sector's kit (combo and strafe work with any weapon). */
		public boolean usesKit() {
			return this == COMBO || this == STRAFE;
		}
	}

	public record Info(PvpMode mode, String about, List<String> tips, List<Drill> drills, List<String> guides) {
	}

	public static Info of(PvpMode mode) {
		return switch (mode) {
			case SWORD -> new Info(mode, "Nur Schwert und Rüstung: hier zählen Timing, Rückstoß und Bewegung.",
					List.of("Volle Schläge statt Spam: das Schwert lädt gut eine halbe Sekunde.",
							"Erster Treffer mit Sprint, danach W-Tap oder S-Tap für die Combo.",
							"Krits nur, wenn der Gegner nah bleibt: im Sprung nicht sprinten.",
							"Strafe seitlich, damit er dich schwer trifft."),
					List.of(Drill.COMBO, Drill.STRAFE), List.of("timing", "wtap", "stap", "crit", "strafe", "hitselect", "combo"));
			case AXE -> new Info(mode, "Axt und Schild: Schilde brechen, Treffer tauschen, Geduld haben.",
					List.of("Gegner blockt? Axt auf den Schild: 5 Sekunden kein Blocken.",
							"Die Axt lädt etwa eine Sekunde: jeder Schlag muss sitzen.",
							"Schild hoch, wenn der Gegner mit voller Anzeige kommt.",
							"Nach dem Schildbruch sofort nachsetzen."),
					List.of(Drill.SHIELD, Drill.COMBO), List.of("shield", "timing", "crit", "hitselect"));
			case MACE -> new Info(mode, "Streitkolben und Windkugeln: Höhe ist Schaden.",
					List.of("Der Schaden kommt aus der Fallhöhe: Windkugel unter dich, hoch, runter, slammen.",
							"Stun-Slam: Axt auf den Schild, im selben Moment der Streitkolben.",
							"Windkugeln bremsen auch deinen eigenen Fall: perfekt zum sicheren Landen.",
							"Bleib in Bewegung, damit dich der Gegner nicht von oben erwischt."),
					List.of(Drill.STUNSLAM, Drill.SHIELD), List.of("stunslam", "shield", "hotbar"));
			case CRYSTAL -> new Info(mode, "Endkristalle, Obsidian, Anker und Totems in Höchstgeschwindigkeit.",
					List.of("Immer ein Totem in der zweiten Hand, Ersatz in der Hotbar.",
							"Obsidian, Kristall, Schlag: so schnell wie möglich wiederholen.",
							"Anker als zweite Waffe: laden, zünden, Abstand halten.",
							"Nie direkt neben dem eigenen Kristall stehen."),
					List.of(Drill.CRYSTAL, Drill.ANCHOR), List.of("crystal", "anchor", "totem", "hotbar"));
			case CART -> new Info(mode, "TNT-Loren mit Schienen und Flammenbogen: riesiger Schaden auf einen Schlag.",
					List.of("Schiene, TNT-Lore, Flammenpfeil: das ist die Grundkombo.",
							"Schiene und Lore direkt nebeneinander in die Hotbar.",
							"Schieß aus Abstand, damit dich die Explosion nicht trifft.",
							"Ein Totem in der zweiten Hand verzeiht Fehler."),
					List.of(Drill.CART), List.of("cart", "bow", "hotbar", "totem"));
			case UHC -> new Info(mode, "Kein natürliches Heilen: Goldäpfel, Eimer, Angel und Bogen entscheiden.",
					List.of("Goldäpfel sind dein Leben: iss sie, wenn du Abstand hast.",
							"Die Angel bringt den Gegner aus dem Rhythmus und öffnet Combos.",
							"Wasser und Lava blocken Wege und machen Druck.",
							"Bogen für Abstand, Schwert für den Nahkampf."),
					List.of(Drill.COMBO, Drill.STRAFE), List.of("wtap", "strafe", "bow", "mlg", "combo"));
			case POT -> new Info(mode, "Diamant-Ausrüstung mit Heil-, Stärke- und Speed-Tränken.",
					List.of("Heiltränke werfen, während du dich zurückziehst.",
							"Stärke und Speed sind schon vor dem Kampf aktiv.",
							"Zähl deine Tränke: wer zuerst leer ist, verliert meistens.",
							"Combos sind doppelt wichtig: jeder Treffer kostet den Gegner Tränke."),
					List.of(Drill.POT, Drill.COMBO), List.of("pot", "combo", "wtap", "hotbar"));
			case NETHPOT -> new Info(mode, "Netherite, Tränke und Totems: lange, harte Kämpfe.",
					List.of("Netherite hält viel aus: Kämpfe dauern länger, Geduld zahlt sich aus.",
							"Heil dich früh, nicht erst bei einem Herz.",
							"Volle Schläge und Krits sind gegen Netherite besonders wichtig.",
							"Totem in der zweiten Hand und sofort nachlegen."),
					List.of(Drill.POT, Drill.COMBO), List.of("pot", "totem", "crit", "combo"));
			case SMP -> new Info(mode, "Survival-PvP: Perlen, Goldäpfel, Totems, Schild und alles, was die Welt hergibt.",
					List.of("Perlen zum Fliehen und zum Angreifen.",
							"Goldäpfel im richtigen Moment, nicht mitten im Schlagabtausch.",
							"Schild hoch nur kurz: gegen Axt-Spieler bricht er sonst.",
							"Gegen mehrere Gegner: nie einen im Rücken haben."),
					List.of(Drill.SHIELD, Drill.COMBO), List.of("shield", "totem", "multi", "hitselect", "mlg"));
		};
	}

	private Sectors() {
	}
}
