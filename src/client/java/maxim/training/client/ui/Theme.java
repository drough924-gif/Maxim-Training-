package maxim.training.client.ui;

/** Colours of the interface (ARGB) and small colour helpers. */
public final class Theme {
	public static final int BG = 0xFF0B0D14;
	public static final int BG_2 = 0xFF0E111A;
	public static final int SIDEBAR = 0xFF0D1018;
	public static final int PANEL = 0xFF121521;
	public static final int PANEL_2 = 0xFF181C2B;
	public static final int CARD = 0xFF161A27;
	public static final int CARD_HOVER = 0xFF1C2132;
	public static final int CARD_ACTIVE = 0xFF222842;
	public static final int INPUT = 0xFF0F121C;
	public static final int BORDER = 0x17FFFFFF;
	public static final int BORDER_SOFT = 0x0DFFFFFF;
	public static final int BORDER_STRONG = 0x26FFFFFF;

	public static final int TEXT = 0xFFF1F5F9;
	public static final int TEXT_2 = 0xFF94A3B8;
	public static final int TEXT_3 = 0xFF64748B;
	public static final int TEXT_4 = 0xFF475569;

	public static final int VIOLET = 0xFF8B5CF6;
	public static final int INDIGO = 0xFF6366F1;
	public static final int CYAN = 0xFF06B6D4;
	public static final int SKY = 0xFF38BDF8;
	public static final int PINK = 0xFFEC4899;
	public static final int SUCCESS = 0xFF22C55E;
	public static final int WARN = 0xFFF59E0B;
	public static final int DANGER = 0xFFEF4444;
	public static final int GOLD = 0xFFFACC15;

	public static final int ACCENT = VIOLET;

	private Theme() {
	}

	public static int alpha(int argb) {
		return argb >>> 24;
	}

	/** Replaces the alpha channel. */
	public static int withAlpha(int argb, int alpha) {
		return (Math.clamp(alpha, 0, 255) << 24) | (argb & 0xFFFFFF);
	}

	/** Multiplies the alpha channel by {@code f} (0..1). */
	public static int fade(int argb, float f) {
		int a = Math.round((argb >>> 24) * Math.clamp(f, 0.0F, 1.0F));
		return (a << 24) | (argb & 0xFFFFFF);
	}

	/** Linear mix of two colours, all four channels. */
	public static int mix(int a, int b, float t) {
		t = Math.clamp(t, 0.0F, 1.0F);
		int aa = a >>> 24;
		int ar = a >> 16 & 0xFF;
		int ag = a >> 8 & 0xFF;
		int ab = a & 0xFF;
		int ba = b >>> 24;
		int br = b >> 16 & 0xFF;
		int bg = b >> 8 & 0xFF;
		int bb = b & 0xFF;
		return Math.round(aa + (ba - aa) * t) << 24
			| Math.round(ar + (br - ar) * t) << 16
			| Math.round(ag + (bg - ag) * t) << 8
			| Math.round(ab + (bb - ab) * t);
	}

	/** Brightens (f > 1) or darkens (f < 1) the colour channels. */
	public static int shade(int argb, float f) {
		int r = Math.clamp(Math.round((argb >> 16 & 0xFF) * f), 0, 255);
		int g = Math.clamp(Math.round((argb >> 8 & 0xFF) * f), 0, 255);
		int b = Math.clamp(Math.round((argb & 0xFF) * f), 0, 255);
		return (argb & 0xFF000000) | r << 16 | g << 8 | b;
	}

	/** Three stop brand gradient violet, indigo, cyan at t in 0..1. */
	public static int brand(float t) {
		t = Math.clamp(t, 0.0F, 1.0F);
		return t < 0.55F ? mix(VIOLET, INDIGO, t / 0.55F) : mix(INDIGO, CYAN, (t - 0.55F) / 0.45F);
	}

	/** Colour for a 0..100 score: red, amber, green, violet for top scores. */
	public static int score(int score) {
		if (score >= 90) {
			return VIOLET;
		}
		if (score >= 70) {
			return SUCCESS;
		}
		if (score >= 45) {
			return WARN;
		}
		return DANGER;
	}
}
