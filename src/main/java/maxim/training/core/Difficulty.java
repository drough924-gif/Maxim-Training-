package maxim.training.core;

/**
 * The six training levels used everywhere in the mod (hotbar trainer, aim lab, bots, drills).
 */
public enum Difficulty {
	BEGINNER("Anfänger", 0xFF4ADE80),
	EASY("Leicht", 0xFF22D3EE),
	MEDIUM("Mittel", 0xFFFACC15),
	HARD("Schwer", 0xFFFB923C),
	ULTRA("Ultra-Schwer", 0xFFF43F5E),
	LEGEND("Legende", 0xFFA855F7);

	private static final Difficulty[] VALUES = values();

	public final String label;
	public final int color;

	Difficulty(String label, int color) {
		this.label = label;
		this.color = color;
	}

	/** 0.0 for {@link #BEGINNER} up to 1.0 for {@link #LEGEND}. */
	public float t() {
		return this.ordinal() / (float) (VALUES.length - 1);
	}

	/** Linear pick between an easy and a hard value. */
	public float lerp(float easy, float hard) {
		return easy + (hard - easy) * this.t();
	}

	public int lerp(int easy, int hard) {
		return Math.round(easy + (hard - easy) * this.t());
	}

	/** Picks the value for this level from a table with one entry per level. */
	public float pick(float... table) {
		return table[Math.min(this.ordinal(), table.length - 1)];
	}

	public int pick(int... table) {
		return table[Math.min(this.ordinal(), table.length - 1)];
	}

	public static Difficulty byId(int id) {
		return VALUES[Math.clamp(id, 0, VALUES.length - 1)];
	}

	public static Difficulty[] all() {
		return VALUES;
	}
}
