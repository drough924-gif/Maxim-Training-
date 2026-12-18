package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.TrainingClient;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import de.maxim.pvplegend.common.Difficulty;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/** Recurring building blocks of the hub pages: titles, sections, form rows, difficulty pickers and notes. */
public final class Blocks {
	/** Short difficulty labels for segmented controls (the full label is shown below the control). */
	public static final String[] DIFFICULTY_SHORT = {"Anfänger", "Leicht", "Mittel", "Schwer", "Ultra", "Legende"};
	/** Readable line length for running text. */
	public static final int TEXT_WIDTH = 360;
	public static final int LINE = 11;

	private static final String[] DIFFICULTY_HINT = {
			"Langsam und verzeihend: erst die Technik, dann das Tempo.",
			"Etwas schneller. Gut zum Aufwärmen.",
			"Normales Tempo, wie ein durchschnittlicher Gegner.",
			"Schnell und präzise. Hier wird es ernst.",
			"Für Leute, die schon richtig gut sind.",
			"Turnier-Niveau. Wer das schafft, ist eine Legende."
	};

	private Blocks() {
	}

	/** Page title with an optional intro paragraph. Returns the height used including the gap below. */
	public static int pageTitle(UiContext ui, int x, int y, int w, String title, @Nullable String intro) {
		GuiGraphicsExtractor g = ui.g();
		Ui.text(g, UiFont.TITLE, title, x, y, Theme.TEXT);
		int h = UiFont.TITLE.height() + 7;
		if (intro != null) {
			h += Ui.paragraph(g, UiFont.BODY, intro, x, y + h, Math.min(w, TEXT_WIDTH + 40), LINE, Theme.MUTED);
		}
		return h + 14;
	}

	/** A section heading, optionally with a hint line. Returns the height used including the gap below. */
	public static int section(UiContext ui, int x, int y, int w, String title, @Nullable String hint) {
		GuiGraphicsExtractor g = ui.g();
		Ui.text(g, UiFont.STRONG, title, x, y, Theme.TEXT);
		int h = UiFont.STRONG.height() + 6;
		if (hint != null) {
			h += Ui.paragraph(g, UiFont.BODY, hint, x, y + h, Math.min(w, TEXT_WIDTH), LINE, Theme.MUTED) + 1;
		}
		return h + 8;
	}

	/** A hairline across the content, with breathing room. Returns the height used. */
	public static int divider(UiContext ui, int x, int y, int w) {
		ui.g().fill(x, y + 10, x + w, y + 11, Theme.alpha(Theme.LINE, 0.7F));
		return 22;
	}

	/** A tinted note with an icon, e.g. "needs the mod on the server". Returns the height used. */
	public static int note(UiContext ui, int x, int y, int w, String icon, String text, int color) {
		GuiGraphicsExtractor g = ui.g();
		int textW = Math.min(w, TEXT_WIDTH + 60) - 30;
		int h = Ui.paragraphHeight(UiFont.BODY, text, textW, LINE) + 12;
		int boxW = Math.min(w, TEXT_WIDTH + 60);
		Ui.round(g, x, y, boxW, h, 6, Theme.alpha(color, 0.11F));
		Ui.icon(g, icon, x + 8, y + (h - 10) / 2, 10, color);
		Ui.paragraph(g, UiFont.BODY, text, x + 24, y + 7, textW, LINE, Theme.mix(color, Theme.TEXT, 0.55F));
		return h + 10;
	}

	/** Bullet list; returns the height used. */
	public static int bullets(UiContext ui, int x, int y, int w, List<String> items, int dotColor) {
		GuiGraphicsExtractor g = ui.g();
		int width = Math.min(w, TEXT_WIDTH + 40) - 12;
		int h = 0;
		for (String item : items) {
			Ui.circle(g, x + 3, y + h + 4, 2, dotColor);
			h += Ui.paragraph(g, UiFont.BODY, item, x + 12, y + h, width, LINE, Theme.TEXT) + 5;
		}
		return h;
	}

	/** Numbered steps (only for real sequences); returns the height used. */
	public static int steps(UiContext ui, int x, int y, int w, List<String> items, int color) {
		GuiGraphicsExtractor g = ui.g();
		int width = Math.min(w, TEXT_WIDTH + 40) - 20;
		int h = 0;
		for (int i = 0; i < items.size(); i++) {
			Ui.circle(g, x + 6, y + h + 3, 7, Theme.alpha(color, 0.18F));
			Ui.textCentered(g, UiFont.STRONG, String.valueOf(i + 1), x + 6, y + h, color);
			h += Ui.paragraph(g, UiFont.BODY, items.get(i), x + 20, y + h, width, LINE, Theme.TEXT) + 7;
		}
		return h;
	}

	/** Difficulty picker: segmented control with the difficulty colors plus a one-line hint. Returns its height. */
	public static int difficulty(UiContext ui, String id, int x, int y, int w, Difficulty value, Consumer<Difficulty> onPick) {
		int[] colors = new int[Difficulty.values().length];
		for (Difficulty difficulty : Difficulty.values()) {
			colors[difficulty.ordinal()] = Theme.opaque(difficulty.color);
		}
		ui.segmented(id, x, y, w, 18, DIFFICULTY_SHORT, value.ordinal(), colors, index -> onPick.accept(Difficulty.byIndex(index)));
		String hint = value.label + ": " + DIFFICULTY_HINT[value.ordinal()];
		int h = Ui.paragraph(ui.g(), UiFont.BODY, hint, x, y + 24, Math.min(w, TEXT_WIDTH), LINE, Theme.MUTED);
		return 24 + h;
	}

	/** Text shown next to a start button, e.g. the personal best. */
	public static void sideNote(UiContext ui, int x, int y, int h, String text, int color) {
		Ui.text(ui.g(), UiFont.BODY, text, x, y + (h - UiFont.BODY.height() + 1) / 2, color);
	}

	/**
	 * The start button of a server-side training. Disabled with an explanation when the server can't run it.
	 * Returns the height used.
	 */
	public static int serverStart(UiContext ui, String id, int x, int y, String label, @Nullable String best, Runnable action) {
		boolean available = TrainingClient.available();
		int w = Math.max(110, UiFont.STRONG.width(label) + 34);
		ui.button(id, x, y, w, 20, label, UiContext.Kind.PRIMARY, "play", available, action);
		if (!available) {
			sideNote(ui, x + w + 10, y, 20, "Nur in Einzelspieler oder mit Mod auf dem Server", Theme.FAINT);
		} else if (best != null) {
			sideNote(ui, x + w + 10, y, 20, best, Theme.GOLD);
		}
		return 20;
	}

	/** Start button of a client-side trainer (works everywhere). Returns the height used. */
	public static int clientStart(UiContext ui, String id, int x, int y, String label, @Nullable String best, Runnable action) {
		int w = Math.max(110, UiFont.STRONG.width(label) + 34);
		ui.button(id, x, y, w, 20, label, UiContext.Kind.PRIMARY, "play", true, action);
		if (best != null) {
			sideNote(ui, x + w + 10, y, 20, best, Theme.GOLD);
		}
		return 20;
	}

	/** Back link at the top of a sub-page. Returns the height used. */
	public static int back(UiContext ui, String id, int x, int y, String label, Runnable action) {
		GuiGraphicsExtractor g = ui.g();
		int w = UiFont.STRONG.width(label) + 22;
		ui.clickable(id, x - 4, y - 4, w + 8, 16, action);
		float hover = ui.hoverAnim(id);
		int color = Theme.mix(Theme.MUTED, Theme.TEXT, hover);
		Ui.icon(g, "back", x - Math.round(hover * 2), y - 1, 10, color);
		Ui.text(g, UiFont.STRONG, label, x + 14, y, color);
		return 20;
	}

	/**
	 * A form: labels on the left and controls on the right, or stacked labels when the page is narrow.
	 */
	public static final class Form {
		private final UiContext ui;
		private final int x;
		private final int w;
		private final int labelW;
		private int y;

		public Form(UiContext ui, int x, int y, int w) {
			this.ui = ui;
			this.x = x;
			this.y = y;
			this.w = w;
			this.labelW = w < 340 ? 0 : 86;
		}

		/** Draws a row label and returns the y where the control goes. */
		public int row(String label) {
			if (this.labelW == 0) {
				Ui.text(this.ui.g(), UiFont.BODY, label, this.x, this.y, Theme.MUTED);
				this.y += 12;
			} else {
				Ui.text(this.ui.g(), UiFont.BODY, label, this.x, this.y + 6, Theme.MUTED);
			}
			return this.y;
		}

		/** Control x. */
		public int cx() {
			return this.x + this.labelW;
		}

		/** Control width. */
		public int cw() {
			return this.w - this.labelW;
		}

		public int y() {
			return this.y;
		}

		/** Moves below a control of height {@code h}. */
		public void advance(int h) {
			this.y += h + 10;
		}

		/** A muted paragraph aligned with the controls. */
		public void note(String text, int color) {
			int h = Ui.paragraph(this.ui.g(), UiFont.BODY, text, this.cx(), this.y, Math.min(this.cw(), TEXT_WIDTH), LINE, color);
			this.y += h + 8;
		}

		public void gap(int h) {
			this.y += h;
		}
	}
}
