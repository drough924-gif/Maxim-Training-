package maxim.training.client.mods;

import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;

/** The shared look of the HUD elements: a dark glass box with rounded corners. */
public final class HudStyle {
	public static final int BOX = 0xA60B0D14;
	public static final int BOX_BORDER = 0x1CFFFFFF;
	public static final int LABEL = 0xFF8C9AB0;

	private HudStyle() {
	}

	public static void box(Gfx g, Rect r) {
		float radius = Math.min(g.dpf(7), r.h() / 2.0F);
		g.round(r, radius, BOX);
		g.border(r, radius, BOX_BORDER);
	}

	/** A box that lights up in {@code color} while {@code t} (0..1) is high, e.g. a pressed key. */
	public static void box(Gfx g, Rect r, int color, float t) {
		float radius = Math.min(g.dpf(7), r.h() / 2.0F);
		g.round(r, radius, Theme.mix(BOX, Theme.withAlpha(color, 210), t));
		g.border(r, radius, Theme.mix(BOX_BORDER, Theme.withAlpha(color, 255), t * 0.8F));
	}

	public static float pad(Gfx g) {
		return g.dpf(8);
	}
}
