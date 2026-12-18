package maxim.training.client.mods;

import java.util.Locale;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;

/** A HUD element that shows one value with a small label, like "FPS 144". */
public abstract class TextHud extends HudMod {
	protected final Setting.Bool background;
	protected final Setting.Bool showLabel;
	protected final Setting.Color valueColor;

	protected TextHud(String id, String name, String icon, boolean defaultOn, Anchor anchor, float offsetX, float offsetY, String description) {
		this(id, name, icon, Category.HUD, defaultOn, anchor, offsetX, offsetY, description);
	}

	protected TextHud(String id, String name, String icon, Category category, boolean defaultOn, Anchor anchor, float offsetX, float offsetY,
		String description) {
		super(id, name, icon, category, defaultOn, anchor, offsetX, offsetY, description);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter dem Text", true);
		this.showLabel = this.bool("label", "Beschriftung", "Zeigt vor dem Wert, was er bedeutet", true);
		this.valueColor = this.color("color", "Farbe", "Farbe des Werts", 0);
	}

	/** The small label in front of the value. */
	protected abstract String label();

	/** The value; {@code preview} asks for a sample when there is nothing to show. */
	protected abstract String value(boolean preview);

	/** Colour of the value; mods override it for colours that follow the value. */
	protected int color(boolean preview) {
		return this.valueColor.color();
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		float w = HudStyle.pad(g) * 2 + g.width(this.value(preview), Fonts.BODY_B);
		if (this.showLabel.on()) {
			w += g.width(this.label().toUpperCase(Locale.ROOT), Fonts.CAPTION) + g.dpf(7);
		}
		return new Size(w, g.dpf(22));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		Rect r = new Rect(x, y, size.w(), size.h());
		if (this.background.on()) {
			HudStyle.box(g, r);
		}
		float tx = x + HudStyle.pad(g);
		if (this.showLabel.on()) {
			String label = this.label().toUpperCase(Locale.ROOT);
			g.text(label, Fonts.CAPTION, tx, r.cy(), HudStyle.LABEL);
			tx += g.width(label, Fonts.CAPTION) + g.dpf(7);
		}
		g.text(this.value(preview), Fonts.BODY_B, tx, r.cy(), this.color(preview));
	}
}
