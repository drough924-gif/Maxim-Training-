package de.maxim.pvplegend.common;

/**
 * The six difficulty levels used by every trainer. {@link #t()} maps a level onto 0..1 so trainers can
 * interpolate their parameters instead of hard-coding six values each.
 */
public enum Difficulty {
	BEGINNER("Anfänger", 0xFF22C55E),
	EASY("Leicht", 0xFF14B8A6),
	MEDIUM("Mittel", 0xFF3B82F6),
	HARD("Schwer", 0xFFF59E0B),
	ULTRA("Ultra schwer", 0xFFEF4444),
	LEGEND("Legende", 0xFFA855F7);

	public final String label;
	public final int color;

	Difficulty(String label, int color) {
		this.label = label;
		this.color = color;
	}

	/** Position of this level on a 0..1 scale (Anfänger = 0, Legende = 1). */
	public float t() {
		return ordinal() / (float) (values().length - 1);
	}

	/** Linear interpolation between the value used for Anfänger and the value used for Legende. */
	public float lerp(float beginner, float legend) {
		return beginner + (legend - beginner) * t();
	}

	public static Difficulty byIndex(int index) {
		Difficulty[] values = values();
		return values[Math.floorMod(index, values.length)];
	}
}
