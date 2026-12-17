package maxim.training.client.data;

import java.time.LocalDate;

/** Short PvP tips, one per day on the start page. {@code technique} is a {@link Techniques} id ("fps" opens the FPS page). */
public final class Tips {
	public record Tip(String title, String text, String technique) {
	}

	private static final Tip[] TIPS = {
		new Tip("W-Tap richtig timen", "Lass W direkt nach deinem Treffer kurz los und drück es wieder. So setzt du den Sprint zurück und dein nächster Treffer gibt wieder vollen Knockback.", "wtap"),
		new Tip("Crosshair auf Kopfhöhe", "Halte dein Fadenkreuz immer auf Kopfhöhe, auch wenn noch kein Gegner da ist. Dann musst du beim Kampfstart kaum noch nachziehen.", "placement"),
		new Tip("Erst Cooldown, dann Klick", "Im 1.9+ PvP zählt nur ein voll aufgeladener Schlag. Spamklicken macht kaum Schaden: Klick, wenn die Waffe wieder bereit ist.", "timing"),
		new Tip("Strafen statt geradeaus", "Wer geradeaus läuft, ist leicht zu treffen. Wechsle mit A und D die Richtung, dann muss der Gegner ständig nachzielen.", "strafe"),
		new Tip("Schilde mit der Axt brechen", "Ein Axt-Treffer auf ein gehobenes Schild deaktiviert es für 5 Sekunden. Sofort zum Schwert wechseln und treffen: das ist Schild-Stun.", "shield"),
		new Tip("Hotbar blind kennen", "Leg deine Items immer an dieselben Plätze. Mit festen Slots wechselst du ohne hinzusehen, und genau das trainiert der Hotbar-Trainer.", "hotbar"),
		new Tip("Kritische Treffer", "Ein Schlag im Fallen nach einem Sprung macht 50 % mehr Schaden. Spring, triff auf dem Weg nach unten und halte den Abstand.", "crit"),
		new Tip("Totem im Offhand", "In Crystal und Sword mit Totems gehört das Totem immer in die zweite Hand. Nach einem Pop sofort ein neues nachlegen!", "totem"),
		new Tip("Jump-Reset", "Springst du genau dann, wenn du getroffen wirst, bekommst du weniger Knockback. So bleibst du nah am Gegner und kannst kontern.", "jumpreset"),
		new Tip("Sensitivity nicht zu hoch", "Die meisten Profis spielen mit mittlerer Sensitivity. Zu hoch macht dein Aim zittrig, zu niedrig macht dich langsam. Der Sens-Finder hilft dir.", "sens"),
		new Tip("Pots unter dich werfen", "Im Pot-PvP schaust du beim Heilen kurz nach unten und wirfst den Trank direkt vor deine Füße. Dann trifft er dich sicher.", "pot"),
		new Tip("Wasser-MLG", "Halte den Wassereimer schon im Fall in der Hand und klick erst kurz vor dem Boden. Danach das Wasser sofort wieder aufheben!", "mlg"),
		new Tip("Abstand halten", "Die Reichweite ist 3 Blöcke. Wer bei 2,8 bis 3 Blöcken trifft, wird selbst seltener getroffen. Spacing ist der Unterschied zwischen gut und Profi.", "spacing"),
		new Tip("FPS sind Aim", "Mehr FPS bedeuten flüssigeres Bild und weniger Input-Lag. Ein stabiles Bild hilft deinem Aim mehr als jede Grafik-Option.", "fps"),
	};

	private Tips() {
	}

	public static Tip today() {
		int day = (int) LocalDate.now().toEpochDay();
		return TIPS[Math.floorMod(day * 7 + 3, TIPS.length)];
	}

	public static Tip[] all() {
		return TIPS;
	}
}
