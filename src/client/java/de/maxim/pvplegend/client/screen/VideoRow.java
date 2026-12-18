package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.content.Videos;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import java.net.URI;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

/** One video of the playlist as a clickable row. Opening asks first (Minecraft's link screen), then the browser. */
final class VideoRow {
	static final int HEIGHT = 32;

	private VideoRow() {
	}

	/** Draws the row; returns its height including spacing. */
	static int draw(UiContext ui, Screen parent, String id, int x, int y, int w, Videos.Video video) {
		GuiGraphicsExtractor g = ui.g();
		ui.clickable(id, x - 6, y, w + 12, HEIGHT - 2, () -> open(parent, video));
		float hover = ui.hoverAnim(id);
		if (hover > 0.01F) {
			Ui.round(g, x - 6, y, w + 12, HEIGHT - 2, 6, Theme.alpha(Theme.HOVER, hover * 0.5F));
		}
		int thumb = 22;
		int ty = y + (HEIGHT - 2 - thumb) / 2;
		Ui.round(g, x, ty, thumb + 8, thumb, 5, Theme.mix(Theme.alpha(Theme.RED, 0.16F), Theme.alpha(Theme.RED, 0.32F), hover));
		Ui.icon(g, "play", x + 9, ty + 6, 10, Theme.mix(Theme.RED, 0xFFFFFFFF, hover * 0.5F));
		int textX = x + thumb + 16;
		int right = x + w;
		int pillW = 0;
		if (video.german()) {
			pillW = UiFont.STRONG.width("Deutsch") + 10;
			Ui.round(g, right - pillW, y + 9, pillW, 13, 6, Theme.alpha(Theme.GOLD, 0.15F));
			Ui.text(g, UiFont.STRONG, "Deutsch", right - pillW + 5, y + 12, Theme.GOLD);
			pillW += 8;
		}
		int textW = right - pillW - textX;
		Ui.text(g, UiFont.STRONG, Ui.ellipsize(UiFont.STRONG, video.title(), textW), textX, y + 6, Theme.TEXT);
		String meta = video.channel() + ", " + video.length() + "  " + video.note();
		Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, meta, textW), textX, y + 18, Theme.FAINT);
		return HEIGHT;
	}

	static void open(Screen parent, Videos.Video video) {
		Config.get().markLearned();
		ConfirmLinkScreen.confirmLinkNow(parent, URI.create(video.url()), true);
	}
}
