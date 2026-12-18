package de.maxim.pvplegend.client.hud;

import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.Keys;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.trainer.Trainers;
import de.maxim.pvplegend.client.ui.Anim;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.net.Notice;
import de.maxim.pvplegend.net.SessionHud;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/** Everything PvP Legend draws over the game: the training panel, the start countdown, toasts and hit callouts. */
public final class HudRenderer {
	private static int lastCountdown;
	private static long countdownChanged;

	private HudRenderer() {
	}

	public static void render(GuiGraphicsExtractor g) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.hud.isHidden() || minecraft.player == null) {
			return;
		}
		long now = Util.getMillis();
		SessionHud hud = ClientState.hud();
		if (hud.active() && Config.get().showHud) {
			panel(g, hud, now);
		}
		if (hud.active() && hud.countdown() > 0) {
			countdown(g, hud.countdown(), now);
		} else {
			lastCountdown = 0;
		}
		Trainers.renderHud(g);
		ClientState.Shown flash = ClientState.flash();
		if (flash != null) {
			flash(g, flash, now);
		}
		toasts(g, now);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Session panel
	// ------------------------------------------------------------------------------------------------------------

	private static void panel(GuiGraphicsExtractor g, SessionHud hud, long now) {
		int x = 8;
		int y = 8;
		int w = 150;
		List<String> lines = hud.lines();
		int rows = lines.size();
		int h = 30 + rows * 12 + (hud.progress() >= 0.0F ? 8 : 0) + 14;
		float slide = Anim.easeOutCubic(Anim.clamp01((now - ClientState.hudChanged()) / 260.0F));
		x -= Math.round((1.0F - slide) * (w + 12));
		int accent = Theme.opaque(hud.accent() == 0 ? Theme.VIOLET : hud.accent());
		HudKit.glass(g, x, y, w, h);
		Ui.round(g, x + 6, y + 8, 2, 18, 1, accent);
		Ui.text(g, UiFont.BOLD, Ui.ellipsize(UiFont.BOLD, hud.title(), w - 20), x + 13, y + 9, 0xFFFFFFFF);
		Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, hud.subtitle(), w - 20), x + 13, y + 20, Theme.MUTED);
		int rowY = y + 34;
		for (String line : lines) {
			int tab = line.indexOf('\t');
			if (tab < 0) {
				Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, line, w - 20), x + 10, rowY, Theme.TEXT);
			} else {
				String label = line.substring(0, tab);
				String value = line.substring(tab + 1);
				Ui.text(g, UiFont.BODY, Ui.ellipsize(UiFont.BODY, label, w / 2), x + 10, rowY, Theme.MUTED);
				Ui.textRight(g, UiFont.BOLD, Ui.ellipsize(UiFont.BOLD, value, w / 2 - 14), x + w - 10, rowY, 0xFFFFFFFF);
			}
			rowY += 12;
		}
		if (hud.progress() >= 0.0F) {
			Ui.bar(g, x + 10, rowY + 1, w - 20, 3, hud.progress(), Theme.alpha(Theme.LINE, 0.9F), accent);
			rowY += 8;
		}
		String stopKey = Keys.STOP.getTranslatedKeyMessage().getString();
		Ui.text(g, UiFont.BODY, stopKey + ": beenden", x + 10, rowY + 3, Theme.FAINT);
	}

	private static void countdown(GuiGraphicsExtractor g, int seconds, long now) {
		if (seconds != lastCountdown) {
			lastCountdown = seconds;
			countdownChanged = now;
		}
		long within = Math.min(999L, now - countdownChanged);
		HudKit.countdown(g, seconds * 1000L - within, "Mach dich bereit");
	}

	// ------------------------------------------------------------------------------------------------------------
	// Flash and toasts
	// ------------------------------------------------------------------------------------------------------------

	private static void flash(GuiGraphicsExtractor g, ClientState.Shown shown, long now) {
		long age = now - shown.start();
		float pop = Anim.easeOutCubic(Anim.clamp01(age / 140.0F));
		float alpha = 1.0F - Anim.clamp01((age - 1100L) / 450.0F);
		if (alpha <= 0.0F) {
			return;
		}
		Notice notice = shown.notice();
		int color = Theme.opaque(notice.color());
		int cx = g.guiWidth() / 2;
		int cy = g.guiHeight() / 2 - 52;
		float scale = 1.25F - 0.25F * pop;
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(scale, scale);
		int w = UiFont.TITLE.width(notice.title());
		Ui.text(g, UiFont.TITLE, notice.title(), -w / 2, -UiFont.TITLE.height() / 2, Theme.alpha(color, alpha * pop));
		g.pose().popMatrix();
		if (!notice.text().isEmpty()) {
			Ui.textCentered(g, UiFont.STRONG, notice.text(), cx, cy + UiFont.TITLE.height() / 2 + 6, Theme.alpha(Theme.TEXT, alpha * pop * 0.9F));
		}
	}

	private static void toasts(GuiGraphicsExtractor g, long now) {
		int w = 176;
		int y = 8;
		int right = g.guiWidth() - 8;
		for (ClientState.Shown shown : ClientState.toasts()) {
			Notice notice = shown.notice();
			long age = now - shown.start();
			float in = Anim.easeOutCubic(Anim.clamp01(age / 240.0F));
			float out = Anim.clamp01((age - 4700L) / 450.0F);
			int x = right - w + Math.round((1.0F - in + out) * (w + 12));
			List<FormattedCharSequence> lines = Ui.wrap(UiFont.BODY, notice.text(), w - 26);
			int shownLines = Math.min(3, lines.size());
			int h = 24 + shownLines * 10;
			HudKit.glass(g, x, y, w, h);
			int color = Theme.opaque(notice.color());
			Ui.round(g, x + 6, y + 7, 2, h - 14, 1, color);
			Ui.text(g, UiFont.BOLD, Ui.ellipsize(UiFont.BOLD, notice.title(), w - 22), x + 13, y + 8, 0xFFFFFFFF);
			for (int i = 0; i < shownLines; i++) {
				g.text(Ui.font(), lines.get(i), x + 13, y + 20 + i * 10, Theme.MUTED, false);
			}
			y += h + 6;
		}
	}
}
