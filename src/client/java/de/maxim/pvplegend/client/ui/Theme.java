package de.maxim.pvplegend.client.ui;

/**
 * The PvP Legend palette, taken from Minecraft's own materials: an obsidian base, enchantment-glint violet as the
 * main accent, diamond cyan for aim and progress, gold for records and ranks, redstone red for stop and danger.
 */
public final class Theme {
	public static final int BG = 0xFF16121F;
	public static final int SCRIM = 0xEB120E1A;
	public static final int PANEL = 0xFF1E1A2A;
	public static final int RAISED = 0xFF272238;
	public static final int HOVER = 0xFF322B49;
	public static final int LINE = 0xFF3A3350;
	public static final int TEXT = 0xFFEDE9F5;
	public static final int MUTED = 0xFF9C94B0;
	public static final int FAINT = 0xFF6B6480;
	public static final int VIOLET = 0xFFA66BFF;
	public static final int VIOLET_DEEP = 0xFF7443E0;
	public static final int CYAN = 0xFF4FE3E0;
	public static final int GOLD = 0xFFF5C542;
	public static final int RED = 0xFFFF4D5E;
	public static final int GREEN = 0xFF3DDC84;

	private Theme() {
	}

	/** {@code color} with its alpha multiplied by {@code alpha} (0..1). */
	public static int alpha(int color, float alpha) {
		int a = Math.round(((color >>> 24) & 0xFF) * Math.clamp(alpha, 0.0F, 1.0F));
		return (a << 24) | (color & 0xFFFFFF);
	}

	/** Linear mix of two ARGB colors. */
	public static int mix(int from, int to, float t) {
		t = Math.clamp(t, 0.0F, 1.0F);
		int a = lerp((from >>> 24) & 0xFF, (to >>> 24) & 0xFF, t);
		int r = lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, t);
		int g = lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, t);
		int b = lerp(from & 0xFF, to & 0xFF, t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private static int lerp(int a, int b, float t) {
		return Math.round(a + (b - a) * t);
	}

	/** Makes sure a color coming from data (often without alpha) is opaque. */
	public static int opaque(int color) {
		return (color & 0xFF000000) == 0 ? color | 0xFF000000 : color;
	}
}
