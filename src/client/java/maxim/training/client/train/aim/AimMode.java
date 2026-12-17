package maxim.training.client.train.aim;

import maxim.training.client.train.Session;
import maxim.training.core.Difficulty;

/** Every aim lab mode with its texts and the length options shown on the aim page. */
public enum AimMode {
	SENS("sens", "Sens-Finder", "scan", 0xFF8B5CF6,
		"Findet deine perfekte Sens",
		"Fünf kurze Flick-Runden mit verschiedenen Empfindlichkeiten, ohne dass du weißt welche. Am Ende siehst du, womit du am schnellsten und genauesten triffst, und übernimmst sie mit einem Klick.",
		new String[]{"Kurz", "Normal", "Genau"}, new int[]{6, 8, 11}, "Ziele pro Runde"),
	GRIDSHOT("gridshot", "Gridshot", "grid", 0xFF06B6D4,
		"Drei Ziele, so schnell wie möglich",
		"Immer drei Ziele im Raster vor dir. Jeder Treffer lässt ein neues erscheinen. Trainiert schnelle, kurze Zielwechsel und Klick-Timing.",
		new String[]{"30 s", "60 s", "90 s"}, new int[]{30, 60, 90}, "Dauer"),
	FLICK("flick", "Flick-Shots", "zap", 0xFFEC4899,
		"Schnelle, präzise Zielwechsel",
		"Ein Ziel nach dem anderen, weit verteilt. Schnell hin, sauber stoppen, klicken. Genau das brauchst du, wenn ein Gegner hinter dir landet.",
		new String[]{"15 Ziele", "25 Ziele", "40 Ziele"}, new int[]{15, 25, 40}, "Länge"),
	MICRO("micro", "Präzision", "locate", 0xFF22C55E,
		"Winzige Ziele, ruhige Hand",
		"Sehr kleine Ziele dicht beieinander. Trainiert Feinkontrolle und ruhiges Zielen statt wildem Herumreißen.",
		new String[]{"20 Ziele", "30 Ziele", "45 Ziele"}, new int[]{20, 30, 45}, "Länge"),
	TRACKING("tracking", "Tracking", "target", 0xFFF59E0B,
		"Bleib auf dem strafenden Ziel",
		"Ein Ziel bewegt sich wie ein strafender Gegner nach links und rechts. Halte das Fadenkreuz so lange wie möglich drauf. Die Basis für jede Kombo.",
		new String[]{"30 s", "45 s", "60 s"}, new int[]{30, 45, 60}, "Dauer"),
	BOTS("bots", "Bot-Tracking", "users", 0xFFEF4444,
		"Laufende Bots im Fadenkreuz halten",
		"Spieler-Bots rennen, springen und strafen um dich herum. Halte sie im Fadenkreuz, der Bot darunter leuchtet grün. Während des Trainings holst du jederzeit Bots dazu oder löschst sie wieder.",
		new String[]{"30 s", "60 s", "Endlos"}, new int[]{30, 60, 0}, "Dauer"),
	PLACEMENT("placement", "Crosshair-Placement", "crosshair", 0xFF38BDF8,
		"Fadenkreuz immer auf Kopfhöhe",
		"Gegner tauchen plötzlich irgendwo auf Kopfhöhe auf. Wer das Fadenkreuz schon auf der richtigen Höhe hat, muss nur noch zur Seite ziehen. Du bekommst nach jedem Ziel angezeigt, wie gut deine Höhe war.",
		new String[]{"15 Ziele", "25 Ziele", "40 Ziele"}, new int[]{15, 25, 40}, "Länge"),
	REACTION("reaction", "Reaktion", "timer", 0xFFFACC15,
		"Wie schnell reagierst du?",
		"Warte, bis das Feld grün wird, dann sofort klicken. Zu früh zählt als Fehlstart. Gute Werte liegen unter 250 ms.",
		new String[]{"5 Versuche", "10 Versuche", "15 Versuche"}, new int[]{5, 10, 15}, "Versuche"),
	CPS("cps", "CPS-Test", "click", 0xFF14B8A6,
		"Klickrhythmus und Konstanz",
		"Klick so schnell und gleichmäßig wie möglich. Wichtig für 1.8-Server und Bridge. In 1.9+ zählt eher das Timing mit dem Cooldown.",
		new String[]{"5 s", "10 s", "15 s"}, new int[]{5, 10, 15}, "Dauer");

	public final String id;
	public final String label;
	public final String icon;
	public final int color;
	public final String tagline;
	public final String description;
	public final String[] options;
	public final int[] values;
	public final String optionLabel;

	AimMode(String id, String label, String icon, int color, String tagline, String description, String[] options, int[] values, String optionLabel) {
		this.id = id;
		this.label = label;
		this.icon = icon;
		this.color = color;
		this.tagline = tagline;
		this.description = description;
		this.options = options;
		this.values = values;
		this.optionLabel = optionLabel;
	}

	/** Key for personal bests and history. */
	public String statsKey(Difficulty difficulty) {
		return "aim." + this.id + "." + difficulty.ordinal();
	}

	/** Creates the session for this mode. */
	public Session create(Difficulty difficulty, int optionIndex) {
		int value = this.values[Math.clamp(optionIndex, 0, this.values.length - 1)];
		return switch (this) {
			case SENS -> new SensFinderSession(difficulty, optionIndex, value);
			case GRIDSHOT -> new GridshotSession(difficulty, optionIndex, value);
			case FLICK, MICRO -> new FlickSession(this, difficulty, optionIndex, value);
			case TRACKING -> new TrackingSession(difficulty, optionIndex, value);
			case BOTS -> new BotTrackingSession(difficulty, optionIndex, value);
			case PLACEMENT -> new PlacementSession(difficulty, optionIndex, value);
			case REACTION -> new ReactionSession(difficulty, optionIndex, value);
			case CPS -> new CpsSession(difficulty, optionIndex, value);
		};
	}

	public static AimMode byId(String id) {
		for (AimMode mode : values()) {
			if (mode.id.equals(id)) {
				return mode;
			}
		}
		return GRIDSHOT;
	}
}
