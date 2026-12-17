package maxim.training.client.data;

import java.util.List;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.train.HotbarSession;
import maxim.training.client.train.Sessions;
import maxim.training.client.train.aim.AimMode;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Every technique explained the way a coach would: what it is, the steps, the usual mistakes,
 * a drill to practise it and videos. Facts follow the current (1.9+) combat system.
 */
public final class Techniques {
	public enum Level {
		BEGINNER("Anfänger", Theme.SUCCESS, Difficulty.EASY),
		ADVANCED("Fortgeschritten", Theme.SKY, Difficulty.MEDIUM),
		PRO("Profi", 0xFFA855F7, Difficulty.HARD);

		public final String label;
		public final int color;
		/** Level a technique's drill starts on. */
		public final Difficulty practice;

		Level(String label, int color, Difficulty practice) {
			this.label = label;
			this.color = color;
			this.practice = practice;
		}
	}

	/** The training that practises a technique. */
	public enum Practice {
		COMBO("Combo-Drill starten", "swords", true),
		STRAFE("Strafe-Drill starten", "strafe", true),
		SHIELD("Schild-Stun üben", "shield", true),
		MACE("Mace-Drill starten", "hammer", true),
		CRYSTAL("Crystal-Drill starten", "gem", true),
		CART("Cart-Drill starten", "rail", true),
		POT("Pot-Drill starten", "flask", true),
		UHC("Angel & Bogen üben", "bow", true),
		TRACKING("Tracking üben", "target", false),
		PLACEMENT("Crosshair-Placement üben", "crosshair", false),
		SENS("Sens-Finder starten", "scan", false),
		HOTBAR("Hotbar-Trainer starten", "keyboard", false),
		MLG("Wasser-MLG üben", "drop", true),
		PARKOUR("Parkour starten", "mountain", true),
		BOW("Bogen-Training starten", "bow", true),
		FIGHT_1V1("1 gegen 1 kämpfen", "sword", true),
		FIGHT_1V2("1 gegen 2 kämpfen", "users", true);

		public final String label;
		public final String icon;
		/** Needs the mod on the server (singleplayer always works). */
		public final boolean server;

		Practice(String label, String icon, boolean server) {
			this.label = label;
			this.icon = icon;
			this.server = server;
		}

		/** Whether it can start right now. */
		public boolean available() {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null || mc.level == null) {
				return false;
			}
			return !this.server || MaximTrainingClient.serverDrills();
		}

		/** Starts the training; false when it cannot run here. */
		public boolean start(Difficulty level) {
			if (!this.available()) {
				return false;
			}
			int d = level.ordinal();
			return switch (this) {
				case COMBO -> MaximTrainingClient.startDrill("sector", d, 1, "combo");
				case STRAFE -> MaximTrainingClient.startDrill("sector", d, 1, "strafe");
				case SHIELD -> MaximTrainingClient.startDrill("shield", d, 8, "");
				case MACE -> MaximTrainingClient.startDrill("sector", d, 1, "mace");
				case CRYSTAL -> MaximTrainingClient.startDrill("sector", d, 1, "crystal");
				case CART -> MaximTrainingClient.startDrill("sector", d, 1, "cart");
				case POT -> MaximTrainingClient.startDrill("sector", d, 1, "pot");
				case UHC -> MaximTrainingClient.startDrill("sector", d, 1, "uhc");
				case MLG -> MaximTrainingClient.startDrill("mlg", d, 5, "water");
				case PARKOUR -> MaximTrainingClient.startDrill("parkour", d, 1, "");
				case BOW -> MaximTrainingClient.startDrill("bow", d, 2, "");
				case FIGHT_1V1 -> MaximTrainingClient.startDrill("fight", d, 1, "sword");
				case FIGHT_1V2 -> MaximTrainingClient.startDrill("fight", d, 2, "sword");
				case TRACKING -> client(AimMode.TRACKING.create(level, 1));
				case PLACEMENT -> client(AimMode.PLACEMENT.create(level, 1));
				case SENS -> client(AimMode.SENS.create(level, 1));
				case HOTBAR -> {
					ModConfig cfg = ModConfig.get();
					yield client(new HotbarSession(new HotbarSession.Settings(level.ordinal(), 20, Math.clamp(cfg.hotbarMode, 0, 2), cfg.hotbarVoice)));
				}
			};
		}

		private static boolean client(maxim.training.client.train.Session session) {
			Sessions.start(session);
			return true;
		}
	}

	/**
	 * @param steps    how to do it, in order
	 * @param mistakes what usually goes wrong
	 * @param videos   ids from {@link Videos}
	 */
	public record Technique(String id, String title, Level level, Item icon, String summary, List<String> steps, List<String> mistakes,
		@Nullable Practice practice, List<String> videos) {
	}

	public static final List<Technique> ALL = List.of(
		// ------------------------------------------------------------------ beginner
		new Technique("timing", "Schlag-Timing", Level.BEGINNER, Items.IRON_SWORD,
			"Seit 1.9 lädt jede Waffe nach einem Schlag neu. Ein voller Schlag macht viel mehr Schaden als zwei halbe: Spam-Klicken verliert.",
			List.of("Schau auf die Schlag-Anzeige am Fadenkreuz oder neben der Hotbar.",
				"Schlag erst, wenn sie voll ist. Beim Schwert dauert das gut eine halbe Sekunde, bei der Axt etwa eine Sekunde.",
				"Nutze die Wartezeit zum Laufen, Strafen und Zielen.",
				"Finde einen Rhythmus: Schlag, warten, Schlag."),
			List.of("Dauerklicken: halbe Schläge machen nur einen Bruchteil des Schadens und keinen Sprint-Rückstoß.",
				"Schlagen, nur weil der Gegner in Reichweite ist, obwohl die Anzeige noch lädt."),
			Practice.COMBO, List.of("fOvafhkcmzk", "rA_7wmPG_bg")),
		new Technique("wtap", "W-Tap", Level.BEGINNER, Items.FEATHER,
			"Ein Sprint-Treffer stößt den Gegner weit weg und beendet deinen Sprint. Lässt du danach kurz W los, sprintest du wieder und dein nächster Schlag hat wieder vollen Rückstoß.",
			List.of("Sprinte auf den Gegner zu und triff ihn mit voller Schlag-Anzeige.",
				"Lass direkt nach dem Treffer W ganz kurz los.",
				"Drück W sofort wieder: du sprintest erneut.",
				"Der nächste volle Schlag ist wieder ein Sprint-Treffer."),
			List.of("W zu lange loslassen: der Gegner kommt zurück und trifft zuerst.",
				"W-Tap mit halber Anzeige: Sprint-Rückstoß gibt es nur bei vollen Schlägen."),
			Practice.COMBO, List.of("klNiH3YNUTw", "fOvafhkcmzk")),
		new Technique("stap", "S-Tap", Level.BEGINNER, Items.LEATHER_BOOTS,
			"Wie W-Tap, nur tippst du kurz S an. Du bremst ab, bekommst Abstand und der Gegner läuft dir direkt in den nächsten Schlag.",
			List.of("Triff mit einem vollen Sprint-Schlag.",
				"Tipp direkt danach kurz S an, nur einen Augenblick.",
				"Lass S los und lauf mit W wieder an.",
				"Schlag zu, sobald die Anzeige voll ist und der Gegner zurück in deine Reichweite kommt."),
			List.of("S zu lange halten: du läufst rückwärts und verlierst den Druck.",
				"S-Tap gegen Gegner, die nicht auf dich zulaufen: dann bringt der Abstand nichts."),
			Practice.COMBO, List.of("C9CY7rnCLLs")),
		new Technique("crit", "Krits", Level.BEGINNER, Items.DIAMOND_SWORD,
			"Ein kritischer Treffer macht 50 % mehr Schaden. Er klappt nur, wenn du nach einem Sprung fällst, nicht sprintest und die Anzeige voll ist.",
			List.of("Hör auf zu sprinten (W kurz loslassen).",
				"Spring und warte, bis du wieder nach unten fällst.",
				"Schlag mit voller Anzeige zu: Sternchen-Partikel zeigen dir den Krit.",
				"Wechsle ab: Sprint-Treffer für Rückstoß, Krits für Schaden, wenn der Gegner nah bleibt."),
			List.of("Beim Sprinten springen: Sprint-Sprünge geben nie einen Krit.",
				"Auf dem Weg nach oben schlagen: nur im Fallen zählt der Krit."),
			Practice.COMBO, List.of("96FUKq_IZFg")),
		new Technique("strafe", "Strafen", Level.BEGINNER, Items.RABBIT_FOOT,
			"Strafen heißt: im Kampf seitlich laufen. Du bist schwerer zu treffen und kommst an der Deckung des Gegners vorbei.",
			List.of("Halte W und zusätzlich A oder D, während du den Gegner anschaust.",
				"Wechsle die Richtung, sobald der Gegner dir folgt.",
				"Das Fadenkreuz bleibt dabei immer auf dem Gegner.",
				"Lauf aus seiner Schlagrichtung heraus, nicht in sie hinein."),
			List.of("Nur gerade auf den Gegner zulaufen.",
				"Beim Strafen das Ziel aus den Augen verlieren."),
			Practice.STRAFE, List.of("reySHwbuKXk")),
		new Technique("spacing", "Abstand halten", Level.BEGINNER, Items.STICK,
			"Deine Reichweite ist 3 Blöcke, die des Gegners auch. Wer am Rand seiner Reichweite trifft, wird selbst seltener getroffen.",
			List.of("Lauf nicht in den Gegner hinein, bleib knapp an der Grenze deiner Reichweite.",
				"Schlag, sobald er in deine 3 Blöcke kommt, nicht erst, wenn er direkt vor dir steht.",
				"Nach deinem Treffer: kurz zurück oder zur Seite, damit er dich nicht direkt kontert.",
				"Achte auf Rückstoß: nach einem Treffer ist der Gegner weiter weg als vorher."),
			List.of("Zu nah dran: dann trifft der Gegner genauso leicht wie du.",
				"Rückwärts laufen und dabei den Druck verlieren."),
			Practice.FIGHT_1V1, List.of("OLQfk1ls3Nc", "HcCdtMfduRM")),
		new Technique("hotbar", "Hotbar und Tasten", Level.BEGINNER, Items.CLOCK,
			"Wer jedes Item blind findet, reagiert schneller als der Gegner. Eine feste Hotbar und Zahlentasten statt Mausrad sind Pflicht.",
			List.of("Leg die Hauptwaffe immer auf denselben Platz, zum Beispiel 1.",
				"Lege, was du im Notfall brauchst (Perle, Goldapfel, Totem), nah an deine Finger.",
				"Wechsle mit Zahlentasten oder Maus-Seitentasten, nie mit dem Mausrad.",
				"Ändere die Reihenfolge danach nicht mehr, dein Gedächtnis gewöhnt sich daran.",
				"Trainier im Hotbar-Trainer, bis du die Items ohne Hinschauen triffst."),
			List.of("Jede Runde eine andere Hotbar.",
				"Mausrad scrollen: zu langsam und du landest oft auf dem falschen Platz."),
			Practice.HOTBAR, List.of("RVmQnDtNxKo", "471bVlFOpwY")),
		new Technique("placement", "Crosshair-Placement", Level.BEGINNER, Items.SPYGLASS,
			"Halte das Fadenkreuz dort, wo der Gegner gleich auftaucht: auf Kopfhöhe. Dann musst du nur noch zur Seite ziehen statt quer über den Bildschirm.",
			List.of("Schau beim Laufen geradeaus auf Kopfhöhe, nicht auf den Boden.",
				"Richte das Fadenkreuz auf Ecken und Durchgänge, aus denen Gegner kommen.",
				"Taucht ein Gegner auf, zieh nur noch waagerecht.",
				"Trainier im Aim-Lab den Modus Crosshair-Placement."),
			List.of("Beim Laufen auf den Boden schauen.",
				"Riesige Flicks, weil das Fadenkreuz weit weg vom Gegner war."),
			Practice.PLACEMENT, List.of("EUTIBubvqlU", "YIRsRIlyPQE")),
		new Technique("sens", "Die richtige Sensitivity", Level.BEGINNER, Items.COMPASS,
			"Zu schnell und dein Aim zittert, zu langsam und deine Flicks kommen nicht an. Der Sens-Finder testet mehrere Werte und nimmt den, mit dem du am besten triffst.",
			List.of("Starte den Sens-Finder im Aim-Lab.",
				"Spiel jede Runde ganz normal, ohne nachzudenken.",
				"Übernimm den Wert und spiel damit mindestens eine Woche.",
				"Ändere die Sensitivity danach nur noch in kleinen Schritten."),
			List.of("Jeden Tag die Sensitivity ändern.",
				"Die Sensitivity eines Profis kopieren, ohne seine DPI und sein Mauspad zu kennen."),
			Practice.SENS, List.of("EUTIBubvqlU")),
		// ------------------------------------------------------------------ advanced
		new Technique("hitselect", "Hit-Select", Level.ADVANCED, Items.GOLDEN_SWORD,
			"Nicht jeder mögliche Schlag ist ein guter. Beim Hit-Select schlägst du gezielt in dem Moment, in dem dein Treffer den Schlagabtausch gewinnt.",
			List.of("Lauf mit voller Schlag-Anzeige auf den Gegner zu, ohne blind zu klicken.",
				"Triff genau dann, wenn er in deine Reichweite läuft: wer zuerst trifft, startet die Combo.",
				"Hat der Gegner gerade geschlagen, ist seine Anzeige leer: jetzt ist dein Moment.",
				"Nach dem Treffer sofort W-Tap oder S-Tap."),
			List.of("Schlagen, sobald es irgendwie geht.",
				"So lange warten, dass der Gegner doch zuerst trifft."),
			Practice.FIGHT_1V1, List.of("JGmnKDC8dN4", "59zrvydQgAg")),
		new Technique("jumpreset", "Jump-Reset", Level.ADVANCED, Items.SLIME_BALL,
			"Springst du genau in dem Moment, in dem du getroffen wirst, fliegst du weniger weit zurück und bleibst im Kampf.",
			List.of("Lauf mit W auf den Gegner zu und bleib auf dem Boden.",
				"Achte auf seinen Schlag.",
				"Drück die Leertaste genau beim Treffer.",
				"Lande nah am Gegner und schlag sofort zurück."),
			List.of("Zu früh springen: in der Luft getroffen fliegst du sogar weiter.",
				"Rückwärts laufen, während du springst."),
			Practice.FIGHT_1V1, List.of("59zrvydQgAg")),
		new Technique("combo", "Combos halten", Level.ADVANCED, Items.BLAZE_POWDER,
			"Eine Combo heißt: du triffst immer wieder und der Gegner kommt nicht mehr zum Zurückschlagen.",
			List.of("Erster Treffer mit Sprint, am besten per Hit-Select.",
				"W-Tap oder S-Tap, um den Abstand zu steuern.",
				"Bleib knapp in Reichweite, etwa drei Blöcke.",
				"Schlag mit voller Anzeige, sobald der Gegner wieder auf dich zukommt.",
				"Strafe leicht zur Seite, damit er dich schwer trifft."),
			List.of("Zu nah dran: dann kann er zurückschlagen.",
				"Zu weit weg: dann kommst du nicht mehr hinterher."),
			Practice.COMBO, List.of("fOvafhkcmzk", "OLQfk1ls3Nc")),
		new Technique("shield", "Schild und Axt", Level.ADVANCED, Items.SHIELD,
			"Ein Axt-Treffer auf einen blockenden Schild sperrt ihn für 5 Sekunden. Genau dann bist du dran.",
			List.of("Blockt der Gegner, wechsle zur Axt.",
				"Triff den Schild: er ist für 5 Sekunden gesperrt, du hörst und siehst es.",
				"Wechsle sofort zur Hauptwaffe und triff so oft wie möglich.",
				"Selbst blocken: Schild hoch, wenn der Gegner mit voller Anzeige kommt, und danach sofort zurückschlagen."),
			List.of("Mit dem Schwert auf einen Schild hauen.",
				"Nach dem Schildbruch zu lange warten: die 5 Sekunden sind schnell vorbei."),
			Practice.SHIELD, List.of("mLZ5vtzO93Y", "PdoGB23Q5Ic")),
		new Technique("totem", "Totems und Offhand", Level.ADVANCED, Items.TOTEM_OF_UNDYING,
			"Ein Totem in der zweiten Hand rettet dich vor dem Tod. Gute Spieler legen nach einem Pop sofort das nächste nach.",
			List.of("Leg ein Totem in die zweite Hand: Totem in der Hotbar wählen und F drücken.",
				"Halte weitere Totems an festen Hotbar-Plätzen.",
				"Nach einem Pop: Totem-Platz wählen, F drücken, zurück zur Waffe.",
				"Übe das, bis es in unter einer Sekunde klappt."),
			List.of("Kein Ersatz-Totem in der Hotbar.",
				"Im Inventar suchen, während der Gegner weiter angreift."),
			Practice.HOTBAR, List.of("Knem3AZVLsk")),
		new Technique("mlg", "MLG: Wasser und Co.", Level.ADVANCED, Items.WATER_BUCKET,
			"Ein MLG rettet dich vor Fallschaden: im letzten Moment Wasser, Netz, Boot, Heu oder Schleim unter dir platzieren.",
			List.of("Nimm den Eimer schon im Fall in die Hand.",
				"Schau gerade nach unten.",
				"Klick rechts, sobald der Boden in Reichweite ist: kurz bevor du aufschlägst.",
				"Heb das Wasser direkt wieder auf."),
			List.of("Zu früh klicken: ist der Boden noch zu weit weg, passiert nichts.",
				"Schräg nach unten schauen: dann landet das Wasser neben dir."),
			Practice.MLG, List.of("oTbOF70i1XA", "6nKE-HDuS60")),
		new Technique("bow", "Bogen und Vorhalten", Level.ADVANCED, Items.BOW,
			"Pfeile fallen und brauchen Zeit bis zum Ziel. Gegen laufende Gegner musst du vorhalten.",
			List.of("Zieh den Bogen ganz auf, das dauert eine Sekunde, für volle Kraft und Reichweite.",
				"Ziele bei weiten Schüssen etwas über das Ziel.",
				"Bei laufenden Zielen in Laufrichtung vorhalten.",
				"Im Nahkampf: kurz schießen, dann zurück zur Nahkampfwaffe."),
			List.of("Halb aufgezogen auf große Entfernung schießen.",
				"Genau auf laufende Ziele zielen statt davor."),
			Practice.BOW, List.of("7ZUB3I4zcDw")),
		new Technique("multi", "1 gegen 2 und mehr", Level.ADVANCED, Items.IRON_CHESTPLATE,
			"Gegen mehrere Gegner gewinnt nicht, wer am meisten klickt, sondern wer sich am besten stellt.",
			List.of("Bewege dich so, dass alle Gegner vor dir sind, nie einer im Rücken.",
				"Greif den nächsten oder schwächsten Gegner zuerst an.",
				"Nutze Rückstoß, um einen Gegner in den anderen zu stoßen.",
				"Wirst du eingekesselt: raus, neu ordnen, wieder rein."),
			List.of("Mitten zwischen den Gegnern stehen.",
				"Ständig zwischen den Zielen wechseln."),
			Practice.FIGHT_1V2, List.of("oakkN7nESfs")),
		new Technique("parkour", "Momentum-Parkour", Level.ADVANCED, Items.GOLDEN_BOOTS,
			"Weite Sprünge kommen aus Schwung. Wer richtig anläuft und an der Kante abspringt, schafft Lücken von vier Blöcken.",
			List.of("Sprinte an (Sprinttaste oder zweimal W).",
				"Spring an der äußersten Blockkante ab.",
				"Halte W in der Luft gedrückt.",
				"Bei Sprüngen um eine Wand herum: in der Luft mit A oder D und der Maus um die Ecke lenken."),
			List.of("Zu früh abspringen, mitten auf dem Block.",
				"In der Luft W loslassen."),
			Practice.PARKOUR, List.of("KLH5FNiJ0Po", "p2uUs6urV04")),
		// ------------------------------------------------------------------ pro
		new Technique("stunslam", "Stun-Slam", Level.PRO, Items.MACE,
			"Die Axt bricht den Schild, der Streitkolben schlägt im selben Moment zu. Die stärkste Combo im Mace-PvP.",
			List.of("Gewinne Höhe, zum Beispiel mit einer Windkugel unter dir.",
				"Halte im Fall die Axt in der Hand.",
				"Kurz vor dem Gegner: Axt-Schlag auf den Schild.",
				"Sofort danach zum Streitkolben wechseln und zuschlagen, beides fast gleichzeitig.",
				"Je tiefer du fällst, desto mehr Schaden macht der Slam."),
			List.of("Zu langsam wechseln: der Schild blockt den Slam.",
				"Ohne Fallhöhe slammen: der Streitkolben braucht Höhe für seinen Schaden."),
			Practice.MACE, List.of("ttkeMY68JwU", "ZHfS8Q8-OtQ")),
		new Technique("crystal", "Crystal-Speed", Level.PRO, Items.END_CRYSTAL,
			"Obsidian setzen, Endkristall drauf, zünden. Wer das am schnellsten wiederholt, gewinnt Crystal-PvP.",
			List.of("Setz Obsidian vor oder neben den Gegner.",
				"Setz einen Endkristall auf den Obsidian.",
				"Schlag sofort drauf: Explosion.",
				"Wiederholen: setzen, schlagen, setzen, schlagen.",
				"Halte immer ein Totem in der zweiten Hand."),
			List.of("Direkt neben dem eigenen Kristall stehen: die Explosion trifft auch dich.",
				"Ohne Totem in der zweiten Hand spielen."),
			Practice.CRYSTAL, List.of("pERpMJMlTVU", "CcFT5KuQoZk")),
		new Technique("anchor", "Respawn-Anker", Level.PRO, Items.RESPAWN_ANCHOR,
			"In der Oberwelt explodiert ein geladener Respawn-Anker, sobald du ihn benutzt. Viel Schaden, aber gefährlich für dich selbst.",
			List.of("Setz den Anker nah an den Gegner.",
				"Lade ihn mit Glowstone (Rechtsklick).",
				"Rechtsklick mit einem anderen Item: der Anker explodiert.",
				"Ein Block zwischen dir und dem Anker fängt einen Teil des Schadens ab."),
			List.of("Im Nether benutzen: dort explodiert er nicht, sondern setzt deinen Spawn.",
				"Direkt neben dem eigenen Anker stehen."),
			Practice.CRYSTAL, List.of("pgr2v_E9vuw")),
		new Technique("cart", "Cart-PvP", Level.PRO, Items.TNT_MINECART,
			"TNT-Lore auf eine Schiene, Flammenpfeil drauf: sofortige Explosion mit riesigem Schaden.",
			List.of("Setz eine Schiene vor oder unter den Gegner.",
				"Setz eine TNT-Lore auf die Schiene.",
				"Schieß mit einem Flamme-Bogen auf die Lore.",
				"Die Lore explodiert sofort. Abstand halten!"),
			List.of("Ohne Flamme schießen: ein normaler Pfeil zündet die Lore nicht.",
				"Zu nah an der eigenen Lore stehen."),
			Practice.CART, List.of("eMEid9sN2i4", "Nzw7sW5NIJg")),
		new Technique("pot", "Pot-Heilen", Level.PRO, Items.SPLASH_POTION,
			"Im Pot-PvP heilst du dich mit Wurftränken. Wer sauber und im richtigen Moment pottet, verliert weniger Leben.",
			List.of("Leg die Heiltränke auf feste Hotbar-Plätze.",
				"Zum Werfen kurz nach unten schauen, vor deine Füße.",
				"Wirf, während du dich zurückziehst oder seitlich läufst.",
				"Pott erst, wenn der Gegner gerade weit genug weg ist."),
			List.of("Mitten im Schlagabtausch potten: der Gegner trifft dich dabei.",
				"Zu weit vor dich werfen: der Trank heilt dich dann nicht voll."),
			Practice.POT, List.of("2P6eEFEOwyg", "h4XrJPGVUDU")));

	private Techniques() {
	}

	public static @Nullable Technique byId(String id) {
		for (Technique technique : ALL) {
			if (technique.id().equals(id)) {
				return technique;
			}
		}
		return null;
	}

	public static List<Technique> of(Level level) {
		return ALL.stream().filter(technique -> technique.level() == level).toList();
	}
}
