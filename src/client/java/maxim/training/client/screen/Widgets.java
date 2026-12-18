package maxim.training.client.screen;

import java.util.List;
import java.util.Locale;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import net.minecraft.client.KeyMapping;

/** Building blocks shared by the hub pages, so every page looks the same. */
public final class Widgets {
	private Widgets() {
	}

	/** A plain content card. */
	public static void panel(Gfx g, Rect r) {
		g.round(r, g.dpf(16), Theme.CARD);
		g.border(r, g.dpf(16), Theme.BORDER_SOFT);
	}

	/** Card title with an icon; returns the y below the title row. */
	public static float title(Gfx g, Rect card, String icon, int color, String text) {
		float x = card.x() + g.dpf(22);
		float cy = card.y() + g.dpf(26);
		g.icon(icon, x, cy - g.dpf(9), g.dp(18), color);
		g.text(text, Fonts.H3, x + g.dpf(28), cy, Theme.TEXT);
		return card.y() + g.dpf(50);
	}

	/** Small caps label above a control. */
	public static void label(Gfx g, float x, float cy, String text) {
		g.text(text.toUpperCase(), Fonts.TINY, x, cy, Theme.TEXT_3);
	}

	/**
	 * The six levels as cards in a grid (3 columns), each with its color and a detail line.
	 *
	 * @return the selected level
	 */
	public static int levelPicker(Ui ui, Gfx g, String id, Rect r, int selected, String[] details) {
		Difficulty[] all = Difficulty.all();
		int cols = 3;
		int rows = (all.length + cols - 1) / cols;
		float gap = g.dpf(8);
		float cw = (r.w() - gap * (cols - 1)) / cols;
		float ch = (r.h() - gap * (rows - 1)) / rows;
		int result = selected;
		for (int i = 0; i < all.length; i++) {
			Difficulty d = all[i];
			Rect c = new Rect(r.x() + (i % cols) * (cw + gap), r.y() + (i / cols) * (ch + gap), cw, ch);
			String cid = id + "#" + i;
			boolean hovered = ui.interact(cid, c);
			if (ui.clicked(cid, c) && i != selected) {
				result = i;
				Ui.click();
			}
			float h = ui.hoverAnim(cid, hovered);
			float s = ui.anim(cid, 1, i == result ? 1.0F : 0.0F, 14.0F);
			float radius = g.dpf(11);
			g.round(c, radius, Theme.mix(Theme.mix(Theme.INPUT, Theme.CARD_HOVER, h), Theme.mix(Theme.CARD_ACTIVE, d.color, 0.12F), s));
			g.border(c, radius, Theme.mix(Theme.mix(Theme.BORDER_SOFT, Theme.BORDER_STRONG, h), Theme.withAlpha(d.color, 170), s));
			float x = c.x() + g.dpf(14);
			g.circle(x + g.dpf(4), c.y() + g.dpf(18), g.dpf(8), d.color);
			g.text(g.ellipsize(d.label, Fonts.BODY_B, c.w() - g.dpf(40)), Fonts.BODY_B, x + g.dpf(16), c.y() + g.dpf(18), Theme.mix(Theme.TEXT_2, Theme.TEXT, Math.max(h, s)));
			if (details != null && i < details.length) {
				g.text(g.ellipsize(details[i], Fonts.SMALL, c.w() - g.dpf(28)), Fonts.SMALL, x, c.bottom() - g.dpf(15), Theme.mix(Theme.TEXT_3, Theme.TEXT_2, s));
			}
		}
		return result;
	}

	/** A row with a label and description on the left; returns the rect for the control on the right. */
	public static Rect settingRow(Gfx g, Rect r, String label, String description, float controlWidth) {
		g.text(label, Fonts.BODY_B, r.x(), description.isEmpty() ? r.cy() : r.cy() - g.dpf(8), Theme.TEXT);
		if (!description.isEmpty()) {
			g.text(g.ellipsize(description, Fonts.SMALL, r.w() - controlWidth - g.dpf(16)), Fonts.SMALL, r.x(), r.cy() + g.dpf(9), Theme.TEXT_3);
		}
		return new Rect(r.right() - controlWidth, r.y(), controlWidth, r.h());
	}

	/** A key cap like the ones on the keyboard. */
	public static float keyCap(Gfx g, float x, float cy, String key) {
		float w = keyCapWidth(g, key);
		Rect k = new Rect(x, cy - g.dpf(11), w, g.dpf(22));
		g.round(k, g.dpf(6), 0xFF262B3D);
		g.round(k.x(), k.bottom() - g.dpf(3), k.w(), g.dpf(3), g.dpf(6), 0xFF1A1E2C);
		g.border(k, g.dpf(6), Theme.BORDER);
		g.textCenter(key, Fonts.TINY, k.cx(), k.cy() - g.dpf(1), Theme.TEXT);
		return w;
	}

	public static float keyCapWidth(Gfx g, String key) {
		return Math.max(g.dpf(22), g.width(key, Fonts.TINY) + g.dpf(12));
	}

	/** A small key cap that fits into a line of small text. */
	public static float keyCapSmall(Gfx g, float x, float cy, String key) {
		float w = Math.max(g.dpf(17), g.width(key, Fonts.TINY) + g.dpf(9));
		Rect k = new Rect(x, cy - g.dpf(8.5F), w, g.dpf(17));
		g.round(k, g.dpf(5), 0xFF262B3D);
		g.round(k.x(), k.bottom() - g.dpf(2), k.w(), g.dpf(2), g.dpf(5), 0xFF1A1E2C);
		g.border(k, g.dpf(5), Theme.BORDER);
		g.textCenter(key, Fonts.TINY, k.cx(), k.cy() - g.dpf(0.5F), Theme.TEXT_2);
		return w;
	}

	/** A key's name for a key cap: upper case, with "Left"/"Right" shortened ("LEFT ALT" becomes "L-ALT"). */
	public static String keyName(KeyMapping key) {
		String name = key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
		if (name.startsWith("LEFT ")) {
			return "L-" + name.substring(5);
		}
		if (name.startsWith("RIGHT ")) {
			return "R-" + name.substring(6);
		}
		return name;
	}

	/** Bullet paragraph; returns its height. */
	public static float bullet(Gfx g, float x, float top, float width, String text, int color) {
		g.circle(x + g.dpf(3), top + g.dpf(9), g.dpf(6), color);
		return g.paragraph(text, Fonts.BODY, x + g.dpf(16), top, width - g.dpf(16), g.dpf(19), Theme.TEXT_2);
	}

	/** Score history as a smooth line of dots with the last value marked. */
	public static void sparkline(Gfx g, Rect r, List<Integer> values, int color) {
		g.rect(r.x(), r.bottom(), r.w(), Math.max(1, g.dpf(1)), Theme.BORDER_SOFT);
		if (values.size() < 2) {
			g.textCenter(values.isEmpty() ? "Noch keine Ergebnisse" : "Noch zu wenig Ergebnisse", Fonts.SMALL, r.cx(), r.cy(), Theme.TEXT_4);
			return;
		}
		int n = values.size();
		float step = r.w() / (n - 1);
		float prevX = 0;
		float prevY = 0;
		for (int i = 0; i < n; i++) {
			float x = r.x() + step * i;
			float y = r.bottom() - r.h() * Math.clamp(values.get(i), 0, 100) / 100.0F;
			if (i > 0) {
				// a line made of small dots, dense enough to read as a stroke
				float dist = (float) Math.hypot(x - prevX, y - prevY);
				int dots = Math.max(2, Math.round(dist / Math.max(1.0F, g.dpf(1.5F))));
				for (int k = 1; k < dots; k++) {
					float t = k / (float) dots;
					g.circle(prevX + (x - prevX) * t, prevY + (y - prevY) * t, Math.max(2.0F, g.dpf(2.2F)), Theme.withAlpha(color, 200));
				}
			}
			prevX = x;
			prevY = y;
		}
		for (int i = 0; i < n; i++) {
			float x = r.x() + step * i;
			float y = r.bottom() - r.h() * Math.clamp(values.get(i), 0, 100) / 100.0F;
			boolean last = i == n - 1;
			g.circle(x, y, g.dpf(last ? 9 : 5), last ? 0xFFFFFFFF : color);
			if (last) {
				g.circle(x, y, g.dpf(5), color);
			}
		}
	}

	/** Info line with an icon in a tinted box. */
	public static void notice(Gfx g, Rect r, String icon, int color, String text) {
		g.round(r, g.dpf(10), Theme.withAlpha(color, 24));
		g.border(r, g.dpf(10), Theme.withAlpha(color, 60));
		g.icon(icon, r.x() + g.dpf(12), r.cy() - g.dpf(8), g.dp(16), color);
		g.text(g.ellipsize(text, Fonts.SMALL_B, r.w() - g.dpf(48)), Fonts.SMALL_B, r.x() + g.dpf(36), r.cy(), Theme.mix(color, 0xFFFFFFFF, 0.55F));
	}
}
