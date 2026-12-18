package de.maxim.pvplegend.client.hud;

import de.maxim.pvplegend.client.ui.Anim;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiFont;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared HUD pieces: glass panels, the start countdown and big centered callouts. */
public final class HudKit {
	public static final int GLASS = 0xD816121F;

	private HudKit() {
	}

	public static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Ui.shadow(g, x, y, w, h, 10, 0.35F);
		Ui.round(g, x, y, w, h, 7, GLASS);
		Ui.outline(g, x, y, w, h, 7, Theme.alpha(Theme.LINE, 0.7F));
	}

	/** Small rounded label with a value, centered on {@code cx}. Returns its width. */
	public static int chip(GuiGraphicsExtractor g, int cx, int y, String label, String value, int valueColor) {
		int labelW = UiFont.BODY.width(label);
		int valueW = UiFont.BOLD.width(value);
		int w = labelW + valueW + 18;
		int x = cx - w / 2;
		Ui.round(g, x, y, w, 15, 7, GLASS);
		Ui.text(g, UiFont.BODY, label, x + 7, y + 4, Theme.MUTED);
		Ui.text(g, UiFont.BOLD, value, x + 11 + labelW, y + 4, valueColor);
		return w;
	}

	/**
	 * The 3-2-1 countdown in the middle of the screen. {@code millisLeft} counts down to 0; each number pops in and
	 * fades out.
	 */
	public static void countdown(GuiGraphicsExtractor g, long millisLeft, String hint) {
		int seconds = (int) Math.ceil(millisLeft / 1000.0);
		if (seconds <= 0) {
			return;
		}
		float within = 1.0F - (millisLeft % 1000L) / 1000.0F;
		if (millisLeft % 1000L == 0L) {
			within = 0.0F;
		}
		float alpha = 1.0F - Anim.clamp01((within - 0.6F) / 0.4F);
		int cx = g.guiWidth() / 2;
		int cy = g.guiHeight() / 2 - 40;
		Ui.glow(g, cx, cy + 10, 46, Theme.alpha(Theme.VIOLET, 0.35F * alpha));
		String number = String.valueOf(seconds);
		float pop = 1.0F + 0.35F * (1.0F - Anim.easeOutCubic(Anim.clamp01(within / 0.25F)));
		g.pose().pushMatrix();
		g.pose().translate(cx, cy + UiFont.DISPLAY.height() / 2.0F);
		g.pose().scale(pop, pop);
		Ui.text(g, UiFont.DISPLAY, number, -UiFont.DISPLAY.width(number) / 2, -UiFont.DISPLAY.height() / 2, Theme.alpha(0xFFFFFFFF, alpha));
		g.pose().popMatrix();
		if (!hint.isEmpty()) {
			Ui.textCentered(g, UiFont.STRONG, hint, cx, cy + UiFont.DISPLAY.height() + 14, Theme.alpha(Theme.TEXT, 0.9F));
		}
	}

	/** A large callout (e.g. "Schwert") with an optional small line below. */
	public static void callout(GuiGraphicsExtractor g, String text, String small, int color, float alpha, float scale) {
		int cx = g.guiWidth() / 2;
		int cy = g.guiHeight() / 2 - 46;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		int w = UiFont.DISPLAY.width(text);
		Ui.text(g, UiFont.DISPLAY, text, -w / 2, -UiFont.DISPLAY.height() / 2, Theme.alpha(color, alpha));
		g.pose().popMatrix();
		if (!small.isEmpty()) {
			Ui.textCentered(g, UiFont.STRONG, small, cx, cy + UiFont.DISPLAY.height() / 2 + 8, Theme.alpha(Theme.TEXT, alpha * 0.85F));
		}
	}

	/** Thin progress line at the top edge of a panel. */
	public static void progress(GuiGraphicsExtractor g, int x, int y, int w, float value, int color) {
		Ui.bar(g, x, y, w, 2, value, Theme.alpha(Theme.LINE, 0.8F), color);
	}

	public static String time(long millis) {
		long total = Math.max(0L, (millis + 999L) / 1000L);
		return String.format("%d:%02d", total / 60, total % 60);
	}
}
