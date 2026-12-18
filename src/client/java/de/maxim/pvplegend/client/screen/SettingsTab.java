package de.maxim.pvplegend.client.screen;

import de.maxim.pvplegend.client.ClientState;
import de.maxim.pvplegend.client.data.Config;
import de.maxim.pvplegend.client.data.Stats;
import de.maxim.pvplegend.client.trainer.SensFinder;
import de.maxim.pvplegend.client.trainer.Voice;
import de.maxim.pvplegend.client.ui.Theme;
import de.maxim.pvplegend.client.ui.Ui;
import de.maxim.pvplegend.client.ui.UiContext;
import de.maxim.pvplegend.client.ui.UiFont;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Name, fonts, voice, sounds, HUD, mouse DPI, key bindings and resetting the statistics. */
public final class SettingsTab extends Tab {
	static final int[] DPI_STEPS = {400, 800, 1000, 1200, 1600, 2000, 3200, 6400};

	private long resetArmedAt;

	SettingsTab(HubScreen hub) {
		super(hub);
	}

	@Override
	public String title() {
		return "Einstellungen";
	}

	@Override
	public Item icon() {
		return Items.REPEATER;
	}

	@Override
	public int render(UiContext ui, int x, int y, int w) {
		GuiGraphicsExtractor g = ui.g();
		Config config = Config.get();
		int top = y;
		y += Blocks.pageTitle(ui, x, y, w, "Einstellungen", "Alles hier wird sofort gespeichert.");

		y += this.row(ui, x, y, w, "Dein Name", "So begrüßt dich das Menü.", (cx, cy) -> ui.textField("name", cx - 120, cy - 3, 120, 18,
				config.name, 16, "Maxim", value -> {
					String name = value.strip();
					config.name = name.isEmpty() ? "Maxim" : name;
				}));
		y += this.toggleRow(ui, x, y, w, "Glatte Schrift", "Inter statt der Minecraft-Schrift im Menü und im HUD.", config.smoothFont, () -> {
			config.smoothFont = !config.smoothFont;
			config.save();
		});
		String voiceHint = Voice.available() ? "Der Hotbar-Trainer sagt die Items laut an, z. B. „Schwert“."
				: "Auf diesem PC ist keine Sprachausgabe verfügbar. Die Calls erscheinen dann groß im Bild.";
		y += this.toggleRow(ui, x, y, w, "Sprachausgabe", voiceHint, config.voice, () -> {
			config.voice = !config.voice;
			config.save();
		});
		y += this.toggleRow(ui, x, y, w, "Trainings-Sounds", "Kurze Töne für Treffer, Fehler und Countdown.", config.sounds, () -> {
			config.sounds = !config.sounds;
			config.save();
		});
		y += this.toggleRow(ui, x, y, w, "Trainings-Anzeige", "Das Panel oben links mit Zeit, Treffern und Fortschritt.", config.showHud, () -> {
			config.showHud = !config.showHud;
			config.save();
		});
		int index = dpiIndex(config.dpi);
		double sens = this.minecraft.options.sensitivity().get();
		String dpiHint = "Für die Umrechnung deiner Sensitivity: gerade " + Stats.format(SensFinder.cmPer360(sens, config.dpi), "cm") + " für eine 360°-Drehung.";
		y += this.row(ui, x, y, w, "Maus-DPI", dpiHint, (cx, cy) -> ui.stepper("dpi", cx - 96, cy - 3, 96, 18, config.dpi + " DPI", index > 0,
				index < DPI_STEPS.length - 1, () -> {
					config.dpi = DPI_STEPS[Math.max(0, dpiIndex(config.dpi) - 1)];
					config.save();
				}, () -> {
					config.dpi = DPI_STEPS[Math.min(DPI_STEPS.length - 1, dpiIndex(config.dpi) + 1)];
					config.save();
				}));
		y += this.row(ui, x, y, w, "Tasten", "Menü öffnen, Training beenden, Checkpoint und Bot löschen.", (cx, cy) -> ui.button("keys", cx - 96,
				cy - 4, 96, 20, "Tasten ändern", UiContext.Kind.SECONDARY,
				() -> this.minecraft.gui.setScreen(new KeyBindsScreen(this.hub, this.minecraft.options))));

		y += 16;
		y += Blocks.section(ui, x, y, w, "Statistiken", "Rekorde, Tiers und Verlauf liegen in config/pvplegend/stats.json.");
		boolean armed = System.currentTimeMillis() - this.resetArmedAt < 4000L;
		ui.button("reset", x, y, 150, 20, armed ? "Wirklich alles löschen?" : "Statistiken zurücksetzen", UiContext.Kind.DANGER, "trash", true, () -> {
			if (System.currentTimeMillis() - this.resetArmedAt < 4000L) {
				Stats.get().reset();
				this.resetArmedAt = 0L;
				ClientState.toast("Statistiken gelöscht", "Alles auf Anfang. Zeit für neue Rekorde!", Theme.MUTED);
			} else {
				this.resetArmedAt = System.currentTimeMillis();
			}
		});
		if (armed) {
			Blocks.sideNote(ui, x + 160, y, 20, "Klick nochmal zum Bestätigen", Theme.RED);
		}
		y += 20;
		return y - top;
	}

	interface Control {
		void draw(int right, int centerY);
	}

	/** Label and hint on the left, a control right-aligned. Returns the row height. */
	private int row(UiContext ui, int x, int y, int w, String label, String hint, Control control) {
		GuiGraphicsExtractor g = ui.g();
		int controlW = 130;
		int textW = Math.min(w - controlW - 16, Blocks.TEXT_WIDTH);
		int hintH = Ui.paragraphHeight(UiFont.BODY, hint, textW, Blocks.LINE);
		int h = Math.max(30, 14 + hintH + 10);
		Ui.text(g, UiFont.STRONG, label, x, y + 4, Theme.TEXT);
		Ui.paragraph(g, UiFont.BODY, hint, x, y + 16, textW, Blocks.LINE, Theme.MUTED);
		control.draw(x + w, y + 4 + (14 + hintH) / 2 - 2);
		g.fill(x, y + h - 1, x + w, y + h, Theme.alpha(Theme.LINE, 0.45F));
		return h + 8;
	}

	private int toggleRow(UiContext ui, int x, int y, int w, String label, String hint, boolean on, Runnable flip) {
		return this.row(ui, x, y, w, label, hint, (right, cy) -> ui.toggle("toggle#" + label, right - 24, cy - 2, on, flip));
	}

	static int dpiIndex(int dpi) {
		int best = 0;
		for (int i = 0; i < DPI_STEPS.length; i++) {
			if (Math.abs(DPI_STEPS[i] - dpi) < Math.abs(DPI_STEPS[best] - dpi)) {
				best = i;
			}
		}
		return best;
	}
}
