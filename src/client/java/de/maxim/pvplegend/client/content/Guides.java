package de.maxim.pvplegend.client.content;

import de.maxim.pvplegend.client.TrainingClient;
import de.maxim.pvplegend.client.trainer.AimEngine;
import de.maxim.pvplegend.client.trainer.AimTrainer;
import de.maxim.pvplegend.client.trainer.HotbarTrainer;
import de.maxim.pvplegend.client.trainer.SensFinder;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.common.Difficulty;
import de.maxim.pvplegend.common.PvpMode;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * The "Wissen" library: every technique explained the way a coach would, with the matching drill to practise it.
 * Facts follow the current (1.9+) combat system.
 */
public final class Guides {
	public enum Level {
		BEGINNER("Anfänger", 0xFF22C55E, Difficulty.EASY),
		ADVANCED("Fortgeschritten", 0xFF3B82F6, Difficulty.MEDIUM),
		PRO("Profi", 0xFFA855F7, Difficulty.HARD);

		public final String label;
		public final int color;
		/** Difficulty used when a guide starts its drill. */
		public final Difficulty practice;

		Level(String label, int color, Difficulty practice) {
			this.label = label;
			this.color = color;
			this.practice = practice;
		}
	}

	/** The trainer that practises a guide. */
	public enum Practice {
		COMBO_DRILL("Combo-Drill starten", true),
		STRAFE_DRILL("Strafe-Drill starten", true),
		SHIELD_DRILL("Schild-Drill starten", true),
		STUNSLAM_DRILL("Stun-Slam-Drill starten", true),
		CRYSTAL_DRILL("Kristall-Drill starten", true),
		ANCHOR_DRILL("Anker-Drill starten", true),
		CART_DRILL("Cart-Drill starten", true),
		POT_DRILL("Pot-Drill starten", true),
		AIM_TRACKING("Tracking üben", false),
		AIM_PLACEMENT("Kopfhöhe üben", false),
		SENS("Sensitivity-Finder starten", false),
		HOTBAR("Hotbar-Trainer starten", false),
		MLG_WATER("Wasser-MLG üben", true),
		PARKOUR("Momentum-Parkour starten", true),
		BOW("Bogen-Training starten", true),
		FIGHT_1V1("1 gegen 1 kämpfen", true),
		FIGHT_1V2("1 gegen 2 kämpfen", true);

		public final String label;
		/** Needs PvP Legend on the server (singleplayer is fine). */
		public final boolean server;

		Practice(String label, boolean server) {
			this.label = label;
			this.server = server;
		}

		public void start(Difficulty difficulty) {
			switch (this) {
				case COMBO_DRILL -> TrainingClient.drill("COMBO", "", difficulty);
				case STRAFE_DRILL -> TrainingClient.drill("STRAFE", "", difficulty);
				case SHIELD_DRILL -> TrainingClient.drill("SHIELD", "", difficulty);
				case STUNSLAM_DRILL -> TrainingClient.drill("STUNSLAM", "", difficulty);
				case CRYSTAL_DRILL -> TrainingClient.drill("CRYSTAL", "", difficulty);
				case ANCHOR_DRILL -> TrainingClient.drill("ANCHOR", "", difficulty);
				case CART_DRILL -> TrainingClient.drill("CART", "", difficulty);
				case POT_DRILL -> TrainingClient.drill("POT", "", difficulty);
				case AIM_TRACKING -> Trainers.start(new AimTrainer(AimEngine.Mode.TRACKING, difficulty, 60));
				case AIM_PLACEMENT -> Trainers.start(new AimTrainer(AimEngine.Mode.PLACEMENT, difficulty, 60));
				case SENS -> Trainers.start(new SensFinder());
				case HOTBAR -> Trainers.start(new HotbarTrainer(difficulty, 20));
				case MLG_WATER -> TrainingClient.mlg("WATER", 5, difficulty);
				case PARKOUR -> TrainingClient.parkour("MOMENTUM", 15, difficulty);
				case BOW -> TrainingClient.bow("MOVING", 20, difficulty);
				case FIGHT_1V1 -> TrainingClient.fight(PvpMode.SWORD, 1, difficulty);
				case FIGHT_1V2 -> TrainingClient.fight(PvpMode.SWORD, 2, difficulty);
			}
		}
	}

	public record Guide(String id, String title, Level level, Item icon, String summary, List<String> steps, List<String> mistakes,
			@Nullable Practice practice, List<String> videos) {
	}

	public static final List<Guide> ALL = List.of(
			// --------------------------------------------------------------------------------------------- Anfänger
			new Guide("timing", "Schlag-Timing", Level.BEGINNER, Items.IRON_SWORD,
					"Seit 1.9 lädt jede Waffe nach einem Schlag neu. Ein voller Schlag macht viel mehr Schaden als zwei halbe: Spam-Klicken verliert.",
					List.of("Schau auf die Schlag-Anzeige am Fadenkreuz oder neben der Hotbar.",
							"Schlag erst, wenn sie voll ist. Beim Schwert dauert das gut eine halbe Sekunde, bei der Axt etwa eine Sekunde.",
							"Nutze die Wartezeit zum Laufen, Strafen und Zielen.",
							"Finde einen Rhythmus: Schlag, warten, Schlag."),
					List.of("Dauerklicken: halbe Schläge machen nur einen Bruchteil des Schadens und keinen Sprint-Rückstoß.",
							"Schlagen, nur weil der Gegner in Reichweite ist, obwohl die Anzeige noch lädt."),
					Practice.COMBO_DRILL, List.of("fOvafhkcmzk", "rA_7wmPG_bg")),
			new Guide("wtap", "W-Tap", Level.BEGINNER, Items.FEATHER,
					"Ein Sprint-Treffer stößt den Gegner weit weg und beendet deinen Sprint. Lässt du danach kurz W los, sprintest du wieder und dein nächster Schlag hat wieder vollen Rückstoß.",
					List.of("Sprinte auf den Gegner zu und triff ihn mit voller Schlag-Anzeige.",
							"Lass direkt nach dem Treffer W ganz kurz los.",
							"Drück W sofort wieder: du sprintest erneut.",
							"Der nächste volle Schlag ist wieder ein Sprint-Treffer."),
					List.of("W zu lange loslassen: der Gegner kommt zurück und trifft zuerst.",
							"W-Tap mit halber Anzeige: Sprint-Rückstoß gibt es nur bei vollen Schlägen."),
					Practice.COMBO_DRILL, List.of("klNiH3YNUTw", "fOvafhkcmzk")),
			new Guide("stap", "S-Tap", Level.BEGINNER, Items.LEATHER_BOOTS,
					"Wie W-Tap, nur tippst du kurz S an. Du bremst ab, bekommst Abstand und der Gegner läuft dir direkt in den nächsten Schlag.",
					List.of("Triff mit einem vollen Sprint-Schlag.",
							"Tipp direkt danach kurz S an, nur einen Augenblick.",
							"Lass S los und lauf mit W wieder an.",
							"Schlag zu, sobald die Anzeige voll ist und der Gegner zurück in deine Reichweite kommt."),
					List.of("S zu lange halten: du läufst rückwärts und verlierst den Druck.",
							"S-Tap gegen Gegner, die nicht auf dich zulaufen: dann bringt der Abstand nichts."),
					Practice.COMBO_DRILL, List.of("C9CY7rnCLLs")),
			new Guide("crit", "Krits", Level.BEGINNER, Items.DIAMOND_SWORD,
					"Ein kritischer Treffer macht 50 % mehr Schaden. Er klappt nur, wenn du nach einem Sprung fällst, nicht sprintest und die Anzeige voll ist.",
					List.of("Hör auf zu sprinten (W kurz loslassen).",
							"Spring und warte, bis du wieder nach unten fällst.",
							"Schlag mit voller Anzeige zu: Sternchen-Partikel zeigen dir den Krit.",
							"Wechsle ab: Sprint-Treffer für Rückstoß, Krits für Schaden, wenn der Gegner nah bleibt."),
					List.of("Beim Sprinten springen: Sprint-Sprünge geben nie einen Krit.",
							"Auf dem Weg nach oben schlagen: nur im Fallen zählt der Krit."),
					Practice.COMBO_DRILL, List.of("96FUKq_IZFg")),
			new Guide("strafe", "Strafen", Level.BEGINNER, Items.RABBIT_FOOT,
					"Strafen heißt: im Kampf seitlich laufen. Du bist schwerer zu treffen und kommst an der Deckung des Gegners vorbei.",
					List.of("Halte W und zusätzlich A oder D, während du den Gegner anschaust.",
							"Wechsle die Richtung, sobald der Gegner dir folgt.",
							"Das Fadenkreuz bleibt dabei immer auf dem Gegner.",
							"Lauf aus seiner Schlagrichtung heraus, nicht in sie hinein."),
					List.of("Nur gerade auf den Gegner zulaufen.",
							"Beim Strafen das Ziel aus den Augen verlieren."),
					Practice.STRAFE_DRILL, List.of("reySHwbuKXk")),
			new Guide("hotbar", "Hotbar und Tasten", Level.BEGINNER, Items.CLOCK,
					"Wer jedes Item blind findet, reagiert schneller als der Gegner. Eine feste Hotbar und Zahlentasten statt Mausrad sind Pflicht.",
					List.of("Leg die Hauptwaffe immer auf denselben Platz, zum Beispiel 1.",
							"Lege, was du im Notfall brauchst (Perle, Goldapfel, Totem), nah an deine Finger.",
							"Wechsle mit Zahlentasten oder Maus-Seitentasten, nie mit dem Mausrad.",
							"Ändere die Reihenfolge danach nicht mehr, dein Gedächtnis gewöhnt sich daran.",
							"Trainier im Hotbar-Trainer, bis du die Items ohne Hinschauen triffst."),
					List.of("Jede Runde eine andere Hotbar.",
							"Mausrad scrollen: zu langsam und du landest oft auf dem falschen Platz."),
					Practice.HOTBAR, List.of("RVmQnDtNxKo", "471bVlFOpwY")),
			new Guide("placement", "Crosshair-Platzierung", Level.BEGINNER, Items.SPYGLASS,
					"Halte das Fadenkreuz dort, wo der Gegner gleich auftaucht: auf Kopfhöhe. Dann musst du nur noch zur Seite ziehen statt quer über den Bildschirm.",
					List.of("Schau beim Laufen geradeaus auf Kopfhöhe, nicht auf den Boden.",
							"Richte das Fadenkreuz auf Ecken und Durchgänge, aus denen Gegner kommen.",
							"Taucht ein Gegner auf, zieh nur noch waagerecht.",
							"Trainier im Aim-Tab den Modus „Kopfhöhe“."),
					List.of("Beim Laufen auf den Boden schauen.",
							"Riesige Flicks, weil das Fadenkreuz weit weg vom Gegner war."),
					Practice.AIM_PLACEMENT, List.of("EUTIBubvqlU", "YIRsRIlyPQE")),
			new Guide("sens", "Die richtige Sensitivity", Level.BEGINNER, Items.COMPASS,
					"Zu schnell und dein Aim zittert, zu langsam und deine Flicks kommen nicht an. Der Sensitivity-Finder testet mehrere Werte und nimmt den, mit dem du am besten triffst.",
					List.of("Starte den Sensitivity-Finder im Aim-Tab.",
							"Spiel jede Runde ganz normal, ohne nachzudenken.",
							"Übernimm den Wert und spiel damit mindestens eine Woche.",
							"Ändere die Sensitivity danach nur noch in kleinen Schritten."),
					List.of("Jeden Tag die Sensitivity ändern.",
							"Die Sensitivity eines Profis kopieren, ohne seine DPI und sein Mauspad zu kennen."),
					Practice.SENS, List.of("EUTIBubvqlU")),
			// --------------------------------------------------------------------------------------------- Fortgeschritten
			new Guide("hitselect", "Hit-Select", Level.ADVANCED, Items.GOLDEN_SWORD,
					"Nicht jeder mögliche Schlag ist ein guter. Beim Hit-Select schlägst du gezielt in dem Moment, in dem dein Treffer den Schlagabtausch gewinnt.",
					List.of("Lauf mit voller Schlag-Anzeige auf den Gegner zu, ohne blind zu klicken.",
							"Triff genau dann, wenn er in deine Reichweite läuft: wer zuerst trifft, startet die Combo.",
							"Hat der Gegner gerade geschlagen, ist seine Anzeige leer: jetzt ist dein Moment.",
							"Nach dem Treffer sofort W-Tap oder S-Tap."),
					List.of("Schlagen, sobald es irgendwie geht.",
							"So lange warten, dass der Gegner doch zuerst trifft."),
					Practice.FIGHT_1V1, List.of("JGmnKDC8dN4", "59zrvydQgAg")),
			new Guide("jumpreset", "Jump-Reset", Level.ADVANCED, Items.SLIME_BALL,
					"Springst du genau in dem Moment, in dem du getroffen wirst, fliegst du weniger weit zurück und bleibst im Kampf.",
					List.of("Lauf mit W auf den Gegner zu und bleib auf dem Boden.",
							"Achte auf seinen Schlag.",
							"Drück die Leertaste genau beim Treffer.",
							"Lande nah am Gegner und schlag sofort zurück."),
					List.of("Zu früh springen: in der Luft getroffen fliegst du sogar weiter.",
							"Rückwärts laufen, während du springst."),
					Practice.FIGHT_1V1, List.of("59zrvydQgAg")),
			new Guide("combo", "Combos halten", Level.ADVANCED, Items.BLAZE_POWDER,
					"Eine Combo heißt: du triffst immer wieder und der Gegner kommt nicht mehr zum Zurückschlagen.",
					List.of("Erster Treffer mit Sprint, am besten per Hit-Select.",
							"W-Tap oder S-Tap, um den Abstand zu steuern.",
							"Bleib knapp in Reichweite, etwa drei Blöcke.",
							"Schlag mit voller Anzeige, sobald der Gegner wieder auf dich zukommt.",
							"Strafe leicht zur Seite, damit er dich schwer trifft."),
					List.of("Zu nah dran: dann kann er zurückschlagen.",
							"Zu weit weg: dann kommst du nicht mehr hinterher."),
					Practice.COMBO_DRILL, List.of("fOvafhkcmzk", "OLQfk1ls3Nc")),
			new Guide("shield", "Schild und Axt", Level.ADVANCED, Items.SHIELD,
					"Ein Axt-Treffer auf einen blockenden Schild sperrt ihn für 5 Sekunden. Genau dann bist du dran.",
					List.of("Blockt der Gegner, wechsle zur Axt.",
							"Triff den Schild: er ist für 5 Sekunden gesperrt, du hörst und siehst es.",
							"Wechsle sofort zur Hauptwaffe und triff so oft wie möglich.",
							"Selbst blocken: Schild hoch, wenn der Gegner mit voller Anzeige kommt, und danach sofort zurückschlagen."),
					List.of("Mit dem Schwert auf einen Schild hauen.",
							"Nach dem Schildbruch zu lange warten: die 5 Sekunden sind schnell vorbei."),
					Practice.SHIELD_DRILL, List.of("mLZ5vtzO93Y", "PdoGB23Q5Ic")),
			new Guide("totem", "Totems und Offhand", Level.ADVANCED, Items.TOTEM_OF_UNDYING,
					"Ein Totem in der zweiten Hand rettet dich vor dem Tod. Gute Spieler legen nach einem Pop sofort das nächste nach.",
					List.of("Leg ein Totem in die zweite Hand: Totem in der Hotbar wählen und F drücken.",
							"Halte weitere Totems an festen Hotbar-Plätzen.",
							"Nach einem Pop: Totem-Platz wählen, F drücken, zurück zur Waffe.",
							"Übe das, bis es in unter einer Sekunde klappt."),
					List.of("Kein Ersatz-Totem in der Hotbar.",
							"Im Inventar suchen, während der Gegner weiter angreift."),
					Practice.HOTBAR, List.of("Knem3AZVLsk")),
			new Guide("mlg", "MLG: Wasser und Co.", Level.ADVANCED, Items.WATER_BUCKET,
					"Ein MLG rettet dich vor Fallschaden: im letzten Moment Wasser, Netz, Boot, Heu oder Schleim unter dir platzieren.",
					List.of("Nimm den Eimer schon im Fall in die Hand.",
							"Schau gerade nach unten.",
							"Klick rechts, sobald der Boden in Reichweite ist: kurz bevor du aufschlägst.",
							"Heb das Wasser direkt wieder auf."),
					List.of("Zu früh klicken: ist der Boden noch zu weit weg, passiert nichts.",
							"Schräg nach unten schauen: dann landet das Wasser neben dir."),
					Practice.MLG_WATER, List.of("oTbOF70i1XA", "6nKE-HDuS60")),
			new Guide("bow", "Bogen und Vorhalten", Level.ADVANCED, Items.BOW,
					"Pfeile fallen und brauchen Zeit bis zum Ziel. Gegen laufende Gegner musst du vorhalten.",
					List.of("Zieh den Bogen ganz auf, das dauert eine Sekunde, für volle Kraft und Reichweite.",
							"Ziele bei weiten Schüssen etwas über das Ziel.",
							"Bei laufenden Zielen in Laufrichtung vorhalten.",
							"Im Nahkampf: kurz schießen, dann zurück zur Nahkampfwaffe."),
					List.of("Halb aufgezogen auf große Entfernung schießen.",
							"Genau auf laufende Ziele zielen statt davor."),
					Practice.BOW, List.of("7ZUB3I4zcDw")),
			new Guide("multi", "1 gegen 2 und mehr", Level.ADVANCED, Items.IRON_CHESTPLATE,
					"Gegen mehrere Gegner gewinnt nicht, wer am meisten klickt, sondern wer sich am besten stellt.",
					List.of("Bewege dich so, dass alle Gegner vor dir sind, nie einer im Rücken.",
							"Greif den nächsten oder schwächsten Gegner zuerst an.",
							"Nutze Rückstoß, um einen Gegner in den anderen zu stoßen.",
							"Wirst du eingekesselt: raus, neu ordnen, wieder rein."),
					List.of("Mitten zwischen den Gegnern stehen.",
							"Ständig zwischen den Zielen wechseln."),
					Practice.FIGHT_1V2, List.of("oakkN7nESfs")),
			new Guide("parkour", "Momentum-Parkour", Level.ADVANCED, Items.LEATHER_BOOTS,
					"Weite Sprünge kommen aus Schwung. Wer richtig anläuft und an der Kante abspringt, schafft Lücken von vier Blöcken.",
					List.of("Sprinte an (Sprinttaste oder zweimal W).",
							"Spring an der äußersten Blockkante ab.",
							"Halte W in der Luft gedrückt.",
							"Bei Sprüngen um eine Wand herum: in der Luft mit A oder D und der Maus um die Ecke lenken."),
					List.of("Zu früh abspringen, mitten auf dem Block.",
							"In der Luft W loslassen."),
					Practice.PARKOUR, List.of("KLH5FNiJ0Po", "p2uUs6urV04")),
			// --------------------------------------------------------------------------------------------- Profi
			new Guide("stunslam", "Stun-Slam", Level.PRO, Items.MACE,
					"Die Axt bricht den Schild, der Streitkolben schlägt im selben Moment zu. Die stärkste Combo im Mace-PvP.",
					List.of("Gewinne Höhe, zum Beispiel mit einer Windkugel unter dir.",
							"Halte im Fall die Axt in der Hand.",
							"Kurz vor dem Gegner: Axt-Schlag auf den Schild.",
							"Sofort danach zum Streitkolben wechseln und zuschlagen, beides fast gleichzeitig.",
							"Je tiefer du fällst, desto mehr Schaden macht der Slam."),
					List.of("Zu langsam wechseln: der Schild blockt den Slam.",
							"Ohne Fallhöhe slammen: der Streitkolben braucht Höhe für seinen Schaden."),
					Practice.STUNSLAM_DRILL, List.of("ttkeMY68JwU", "ZHfS8Q8-OtQ")),
			new Guide("crystal", "Crystal-Speed", Level.PRO, Items.END_CRYSTAL,
					"Obsidian setzen, Endkristall drauf, zünden. Wer das am schnellsten wiederholt, gewinnt Crystal-PvP.",
					List.of("Setz Obsidian vor oder neben den Gegner.",
							"Setz einen Endkristall auf den Obsidian.",
							"Schlag sofort drauf: Explosion.",
							"Wiederholen: setzen, schlagen, setzen, schlagen.",
							"Halte immer ein Totem in der zweiten Hand."),
					List.of("Direkt neben dem eigenen Kristall stehen: die Explosion trifft auch dich.",
							"Ohne Totem in der zweiten Hand spielen."),
					Practice.CRYSTAL_DRILL, List.of("pERpMJMlTVU", "CcFT5KuQoZk")),
			new Guide("anchor", "Respawn-Anker", Level.PRO, Items.RESPAWN_ANCHOR,
					"In der Oberwelt explodiert ein geladener Respawn-Anker, sobald du ihn benutzt. Viel Schaden, aber gefährlich für dich selbst.",
					List.of("Setz den Anker nah an den Gegner.",
							"Lade ihn mit Glowstone (Rechtsklick).",
							"Rechtsklick mit einem anderen Item: der Anker explodiert.",
							"Ein Block zwischen dir und dem Anker fängt einen Teil des Schadens ab."),
					List.of("Im Nether benutzen: dort explodiert er nicht, sondern setzt deinen Spawn.",
							"Direkt neben dem eigenen Anker stehen."),
					Practice.ANCHOR_DRILL, List.of("pgr2v_E9vuw")),
			new Guide("cart", "Cart-PvP", Level.PRO, Items.TNT_MINECART,
					"TNT-Lore auf eine Schiene, Flammenpfeil drauf: sofortige Explosion mit riesigem Schaden.",
					List.of("Setz eine Schiene vor oder unter den Gegner.",
							"Setz eine TNT-Lore auf die Schiene.",
							"Schieß mit einem Flamme-Bogen auf die Lore.",
							"Die Lore explodiert sofort. Abstand halten!"),
					List.of("Ohne Flamme schießen: ein normaler Pfeil zündet die Lore nicht.",
							"Zu nah an der eigenen Lore stehen."),
					Practice.CART_DRILL, List.of("eMEid9sN2i4", "Nzw7sW5NIJg")),
			new Guide("pot", "Pot-Heilen", Level.PRO, Items.SPLASH_POTION,
					"Im Pot-PvP heilst du dich mit Wurftränken. Wer sauber und im richtigen Moment pottet, verliert weniger Leben.",
					List.of("Leg die Heiltränke auf feste Hotbar-Plätze.",
							"Zum Werfen kurz nach unten schauen, vor deine Füße.",
							"Wirf, während du dich zurückziehst oder seitlich läufst.",
							"Pott erst, wenn der Gegner gerade weit genug weg ist."),
					List.of("Mitten im Schlagabtausch potten: der Gegner trifft dich dabei.",
							"Zu weit vor dich werfen: der Trank heilt dich dann nicht voll."),
					Practice.POT_DRILL, List.of("2P6eEFEOwyg", "h4XrJPGVUDU")));

	private Guides() {
	}

	public static @Nullable Guide byId(String id) {
		for (Guide guide : ALL) {
			if (guide.id().equals(id)) {
				return guide;
			}
		}
		return null;
	}
}
