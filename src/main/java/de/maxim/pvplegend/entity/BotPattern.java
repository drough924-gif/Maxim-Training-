package de.maxim.pvplegend.entity;

/** Movement patterns for aim-target bots. Labels are shown in the UI (German). */
public enum BotPattern {
	STRAFE("Strafen", "Läuft seitlich hin und her - wie ein Gegner im Kampf."),
	CIRCLE("Kreisen", "Kreist um dich herum, mal links, mal rechts."),
	ZIGZAG("Zickzack", "Kommt im Zickzack auf dich zu und weicht wieder zurück."),
	JUMP("Springen", "Strafen mit Sprüngen - trainiert vertikales Tracking."),
	RANDOM("Chaos", "Rennt kreuz und quer durch die Arena."),
	STILL("Stehen", "Steht still - für Flicks und Crosshair-Platzierung.");

	public final String label;
	public final String description;

	BotPattern(String label, String description) {
		this.label = label;
		this.description = description;
	}

	public static BotPattern byName(String name) {
		for (BotPattern pattern : values()) {
			if (pattern.name().equalsIgnoreCase(name)) {
				return pattern;
			}
		}
		return STRAFE;
	}
}
