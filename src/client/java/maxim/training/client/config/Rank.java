package maxim.training.client.config;

/** Ranks from beginner to PvP god, earned with training XP. */
public enum Rank {
	ANFAENGER("Anfänger", 0, 0xFF94A3B8, "user"),
	LEHRLING("Lehrling", 400, 0xFF4ADE80, "cap"),
	KAEMPFER("Kämpfer", 1200, 0xFF22D3EE, "sword"),
	KRIEGER("Krieger", 2800, 0xFF38BDF8, "swords"),
	VETERAN("Veteran", 5500, 0xFF818CF8, "shield"),
	ELITE("Elite", 9500, 0xFFA78BFA, "medal"),
	MEISTER("Meister", 15000, 0xFFF472B6, "award"),
	GROSSMEISTER("Großmeister", 23000, 0xFFFB923C, "trophy"),
	LEGENDE("Legende", 34000, 0xFFFACC15, "star"),
	PVP_GOTT("PvP-Gott", 50000, 0xFFF43F5E, "crown");

	public final String label;
	public final long minXp;
	public final int color;
	public final String icon;

	Rank(String label, long minXp, int color, String icon) {
		this.label = label;
		this.minXp = minXp;
		this.color = color;
		this.icon = icon;
	}

	public static Rank of(long xp) {
		Rank result = ANFAENGER;
		for (Rank rank : values()) {
			if (xp >= rank.minXp) {
				result = rank;
			}
		}
		return result;
	}

	public boolean isMax() {
		return this == PVP_GOTT;
	}

	public Rank next() {
		return this.isMax() ? this : values()[this.ordinal() + 1];
	}

	/** Progress (0..1) from this rank to the next. */
	public float progress(long xp) {
		if (this.isMax()) {
			return 1.0F;
		}
		long span = this.next().minXp - this.minXp;
		return Math.clamp((xp - this.minXp) / (float) span, 0.0F, 1.0F);
	}
}
