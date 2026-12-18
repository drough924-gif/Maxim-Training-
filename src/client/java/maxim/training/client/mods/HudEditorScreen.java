package maxim.training.client.mods;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.screen.HubScreen;
import maxim.training.client.screen.UiScreen;
import maxim.training.client.screen.tabs.ModsTab;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Lunar-style HUD editor: the HUD mods are drawn with sample values and can be dragged around. They snap to the
 * screen edges, the middle and each other (hold Shift to place freely); the mouse wheel changes their size.
 */
public final class HudEditorScreen extends UiScreen {
	/** Snap distance in design units. */
	private static final float SNAP = 7.0F;
	/** Edge masks of a snap line: which edges of the dragged element may snap to it. */
	private static final int START = 1;
	private static final int CENTER = 2;
	private static final int END = 4;

	private HudMod dragging;
	private float grabX;
	private float grabY;
	private HudMod lastTouched;
	private long scaledAt;
	private long resetArmedAt;
	private float guideX = Float.NaN;
	private float guideY = Float.NaN;

	public HudEditorScreen() {
		super(Component.literal("HUD bearbeiten"));
	}

	@Override
	protected float uiScale(Gfx g) {
		return TrainingHud.hudScale(g);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		boolean world = this.minecraft.level != null;
		graphics.fill(0, 0, this.width, this.height, world ? 0x30000000 : 0xF00B0D14);
	}

	@Override
	protected void draw(Gfx g) {
		Ui ui = this.ui;
		float uiU = g.u;
		float base = TrainingHud.hudScale(g);

		List<HudMod> mods = new ArrayList<>();
		Map<HudMod, HudMod.Size> sizes = new IdentityHashMap<>();
		Map<HudMod, Rect> rects = new IdentityHashMap<>();
		for (HudMod mod : ClientMods.hud()) {
			if (!mod.enabled() || !mod.visible(true)) {
				continue;
			}
			g.u = base * mod.scale();
			HudMod.Size size = mod.measure(g, true);
			mods.add(mod);
			sizes.put(mod, size);
			rects.put(mod, HudRenderer.place(g, mod, size, base));
		}
		g.u = uiU;

		// guides of the last frame, behind everything
		if (this.dragging != null) {
			int faint = Theme.withAlpha(0xFFFFFFFF, 22);
			g.rect(g.width / 2.0F, 0, 1, g.height, faint);
			g.rect(0, g.height / 2.0F, g.width, 1, faint);
			if (!Float.isNaN(this.guideX)) {
				g.rect(Math.round(this.guideX), 0, 1, g.height, Theme.withAlpha(Theme.CYAN, 190));
			}
			if (!Float.isNaN(this.guideY)) {
				g.rect(0, Math.round(this.guideY), g.width, 1, Theme.withAlpha(Theme.CYAN, 190));
			}
		}

		for (HudMod mod : mods) {
			String id = "hud:" + mod.id;
			HudMod.Size size = sizes.get(mod);
			Rect r = rects.get(mod);
			Rect hit = r.inset(-g.dpf(3));
			boolean held = ui.drag(id, hit);
			if (held) {
				if (this.dragging != mod) {
					this.dragging = mod;
					this.lastTouched = mod;
					this.grabX = ui.mx - r.x();
					this.grabY = ui.my - r.y();
				} else {
					r = this.move(g, mod, size, rects, base);
					rects.put(mod, r);
					hit = r.inset(-g.dpf(3));
				}
			} else if (this.dragging == mod) {
				this.dragging = null;
				this.guideX = Float.NaN;
				this.guideY = Float.NaN;
			}
			float wheel = ui.wheel(id, hit);
			if (wheel != 0.0F) {
				float scale = Math.round((mod.scale() + Math.signum(wheel) * 0.05F) * 20.0F) / 20.0F;
				mod.setScale(scale);
				this.lastTouched = mod;
				this.scaledAt = ui.now;
			}
			if (ui.rightClicked(id, hit)) {
				Ui.click();
				ModsTab.focus(mod.id);
				this.minecraft.gui.setScreen(new HubScreen("mods"));
				return;
			}
			boolean hovered = ui.isHot(id) && hit.contains(ui.mx, ui.my);
			float hov = ui.hoverAnim(id, hovered || this.dragging == mod);

			g.u = base * mod.scale();
			try {
				mod.draw(g, r.x(), r.y(), size, true);
			} finally {
				g.u = uiU;
			}
			float radius = g.dpf(8);
			boolean active = this.dragging == mod;
			if (active) {
				g.round(hit, radius, Theme.withAlpha(Theme.VIOLET, 30));
			}
			int line = active ? Theme.VIOLET : Theme.mix(Theme.withAlpha(0xFFFFFFFF, 46), Theme.withAlpha(0xFFFFFFFF, 150), hov);
			g.border(hit, radius, line);
			if (hov > 0.05F || (mod == this.lastTouched && ui.now - this.scaledAt < 1200L)) {
				this.nameTag(g, mod, hit, Math.max(hov, mod == this.lastTouched && ui.now - this.scaledAt < 1200L ? 1.0F : 0.0F));
			}
		}

		if (mods.isEmpty()) {
			g.textCenter("Keine HUD-Mods an", Fonts.H2, g.width / 2.0F, g.height / 2.0F - g.dpf(70), Theme.TEXT);
			g.textCenter("Schalte unter „Mods“ zum Beispiel FPS, CPS oder Keystrokes an.", Fonts.BODY, g.width / 2.0F, g.height / 2.0F - g.dpf(46),
				Theme.TEXT_3);
		}
		this.toolbar(ui, g);
	}

	/** Follows the mouse and snaps to the screen and the other elements; returns the new place. */
	private Rect move(Gfx g, HudMod mod, HudMod.Size size, Map<HudMod, Rect> rects, float base) {
		float x = this.ui.mx - this.grabX;
		float y = this.ui.my - this.grabY;
		this.guideX = Float.NaN;
		this.guideY = Float.NaN;
		if (!InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) && !InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)) {
			float margin = HudRenderer.margin(base);
			float gap = Math.round(4.0F * base);
			List<float[]> linesX = new ArrayList<>();
			List<float[]> linesY = new ArrayList<>();
			linesX.add(new float[]{margin, START});
			linesX.add(new float[]{g.width - margin, END});
			linesX.add(new float[]{g.width / 2.0F, CENTER});
			linesY.add(new float[]{margin, START});
			linesY.add(new float[]{g.height - margin, END});
			linesY.add(new float[]{g.height / 2.0F, CENTER});
			for (Map.Entry<HudMod, Rect> e : rects.entrySet()) {
				if (e.getKey() == mod) {
					continue;
				}
				Rect o = e.getValue();
				linesX.add(new float[]{o.x(), START | END});
				linesX.add(new float[]{o.cx(), CENTER});
				linesX.add(new float[]{o.right(), START | END});
				linesY.add(new float[]{o.y(), START | END});
				linesY.add(new float[]{o.cy(), CENTER});
				linesY.add(new float[]{o.bottom(), START | END});
				// stacked with a small gap, like a list
				linesY.add(new float[]{o.bottom() + gap, START});
				linesY.add(new float[]{o.y() - gap, END});
			}
			float threshold = SNAP * base;
			float[] sx = snap(x, size.w(), linesX, threshold);
			float[] sy = snap(y, size.h(), linesY, threshold);
			if (sx != null) {
				x += sx[0];
				this.guideX = sx[1];
			}
			if (sy != null) {
				y += sy[0];
				this.guideY = sy[1];
			}
		}
		mod.place(HudRenderer.share(x, size.w(), g.width, base), HudRenderer.share(y, size.h(), g.height, base));
		return HudRenderer.place(g, mod, size, base);
	}

	/** The smallest shift (and its line) that puts an edge of the element on a line, or null when none is close. */
	private static float[] snap(float pos, float size, List<float[]> lines, float threshold) {
		float[] edges = {pos, pos + size / 2.0F, pos + size};
		int[] masks = {START, CENTER, END};
		float[] best = null;
		for (float[] line : lines) {
			int mask = (int) line[1];
			for (int i = 0; i < 3; i++) {
				if ((mask & masks[i]) == 0) {
					continue;
				}
				float d = line[0] - edges[i];
				if (Math.abs(d) <= threshold && (best == null || Math.abs(d) < Math.abs(best[0]))) {
					best = new float[]{d, line[0]};
				}
			}
		}
		return best;
	}

	/** Name and size above (or below) an element. */
	private void nameTag(Gfx g, HudMod mod, Rect hit, float alpha) {
		String text = mod.name + "  ·  " + Math.round(mod.scale() * 100) + " %";
		float w = g.width(text, Fonts.TINY) + g.dpf(14);
		float h = g.dpf(17);
		float y = hit.y() - h - g.dpf(4);
		if (y < g.dpf(4)) {
			y = hit.bottom() + g.dpf(4);
		}
		float x = Math.clamp(hit.cx() - w / 2.0F, g.dpf(4), g.width - w - g.dpf(4));
		Rect tag = new Rect(x, y, w, h);
		int a = Math.round(255 * alpha);
		g.round(tag, h / 2.0F, Theme.withAlpha(0xFF0B0D14, Math.round(230 * alpha)));
		g.textCenter(text, Fonts.TINY, tag.cx(), tag.cy(), Theme.withAlpha(Theme.TEXT, a));
	}

	private void toolbar(Ui ui, Gfx g) {
		float bh = g.dpf(36);
		float gap = g.dpf(8);
		boolean armed = ui.now - this.resetArmedAt < 3000L;
		String resetLabel = armed ? "Wirklich zurücksetzen?" : "Zurücksetzen";
		float w1 = g.width("Mods", Fonts.BODY_B) + g.dpf(52);
		float w2 = g.width(resetLabel, Fonts.BODY_B) + g.dpf(52);
		float w3 = g.width("Fertig", Fonts.BODY_B) + g.dpf(52);
		float total = w1 + w2 + w3 + gap * 2 + g.dpf(16);
		Rect bar = new Rect(Math.round((g.width - total) / 2.0F), Math.round(g.height / 2.0F - bh / 2.0F - g.dpf(8)), total, bh + g.dpf(16));
		g.shadow(bar, 1, 0x80000000);
		g.round(bar, g.dpf(14), Theme.withAlpha(Theme.PANEL, 240));
		g.border(bar, g.dpf(14), Theme.BORDER);
		float x = bar.x() + g.dpf(8);
		float y = bar.y() + g.dpf(8);
		if (ui.button("hud:mods", new Rect(x, y, w1, bh), "Mods", "grid", Ui.Kind.GHOST)) {
			this.minecraft.gui.setScreen(new HubScreen("mods"));
			return;
		}
		x += w1 + gap;
		if (ui.button("hud:reset", new Rect(x, y, w2, bh), resetLabel, "reset", armed ? Ui.Kind.DANGER : Ui.Kind.GHOST)) {
			if (armed) {
				for (HudMod mod : ClientMods.hud()) {
					mod.resetPosition();
				}
				this.resetArmedAt = 0L;
			} else {
				this.resetArmedAt = ui.now;
			}
		}
		x += w2 + gap;
		if (ui.button("hud:done", new Rect(x, y, w3, bh), "Fertig", "check", Ui.Kind.PRIMARY)) {
			this.onClose();
			return;
		}
		String hint = "Ziehen: verschieben  ·  Mausrad: Größe  ·  Rechtsklick: Einstellungen  ·  Shift: frei platzieren";
		float hw = g.width(hint, Fonts.SMALL) + g.dpf(24);
		Rect pill = new Rect((g.width - hw) / 2.0F, bar.bottom() + g.dpf(10), hw, g.dpf(24));
		g.round(pill, pill.h() / 2.0F, Theme.withAlpha(0xFF0B0D14, 200));
		g.textCenter(hint, Fonts.SMALL, pill.cx(), pill.cy(), Theme.TEXT_2);
	}

	@Override
	public void removed() {
		ClientMods.save();
		super.removed();
	}
}
