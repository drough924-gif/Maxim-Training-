package maxim.training.client.screen.tabs;

import com.mojang.blaze3d.Blaze3D;
import maxim.training.MaximTraining;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Stats;
import maxim.training.client.screen.HubScreen;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.Widgets;
import maxim.training.client.train.Voice;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;

/** Name, look of the menu, the in-game display and the saved data. */
public class SettingsTab extends Tab {
	private static final String[] SIZES = {"Klein", "Normal", "Groß"};
	private static final String[] CORNERS = {"Links", "Rechts"};
	private static final String DEFAULT_NAME = "Maxim";
	private static final float ROW = 52.0F;

	public SettingsTab() {
		super("settings", "Einstellungen", "settings");
	}

	@Override
	public String subtitle() {
		return "Name, Oberfläche, Anzeige im Spiel und deine Daten";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		ModConfig cfg = ModConfig.get();
		// an empty name would greet nobody: fall back once the field is left
		if (cfg.name.isBlank() && !ui.hasFocus()) {
			cfg.name = DEFAULT_NAME;
		}
		float gap = g.dpf(16);
		boolean two = area.w() >= g.dpf(820);
		float colW = two ? (area.w() - gap) / 2.0F : area.w();
		float personalH = panelHeight(g, 2);
		float lookH = panelHeight(g, 5);
		float gameH = panelHeight(g, 6);
		float dataH = panelHeight(g, 3) + g.dpf(34);

		Rect personal = new Rect(area.x(), area.y(), colW, personalH);
		Rect look = new Rect(area.x(), personal.bottom() + gap, colW, lookH);
		float rightX = two ? area.x() + colW + gap : area.x();
		float rightY = two ? area.y() : look.bottom() + gap;
		Rect game = new Rect(rightX, rightY, colW, gameH);
		Rect data = new Rect(rightX, game.bottom() + gap, colW, dataH);

		this.personal(ui, g, personal, cfg);
		this.look(ui, g, look, cfg);
		this.game(ui, g, game, cfg);
		this.data(ui, g, data, cfg);
		return Math.max(look.bottom(), data.bottom()) - area.y();
	}

	private static float panelHeight(Gfx g, int rows) {
		return g.dpf(50) + rows * g.dpf(ROW) + g.dpf(10);
	}

	/** The rectangle of row {@code i} of a panel. */
	private static Rect row(Gfx g, Rect panel, int i) {
		return new Rect(panel.x() + g.dpf(22), panel.y() + g.dpf(50) + i * g.dpf(ROW), panel.w() - g.dpf(44), g.dpf(ROW) - g.dpf(10));
	}

	private void personal(Ui ui, Gfx g, Rect r, ModConfig cfg) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "user", Theme.VIOLET, "Persönlich");
		Rect name = Widgets.settingRow(g, row(g, r, 0), "Dein Name", "So begrüßt dich das Menü", g.dpf(200));
		cfg.name = ui.textField("settings:name", name.inset(0, g.dpf(3)), cfg.name, DEFAULT_NAME, 16);

		Rect hello = Widgets.settingRow(g, row(g, r, 1), "Begrüßung", "Vorschau", g.dpf(200));
		String text = "Hallo " + (cfg.name.isBlank() ? DEFAULT_NAME : cfg.name.strip());
		Rect pill = new Rect(hello.right() - Math.min(hello.w(), g.width(text, Fonts.BODY_B) + g.dpf(28)), hello.cy() - g.dpf(15),
			Math.min(hello.w(), g.width(text, Fonts.BODY_B) + g.dpf(28)), g.dpf(30));
		g.round(pill, pill.h() / 2.0F, Theme.withAlpha(Theme.VIOLET, 46));
		g.border(pill, pill.h() / 2.0F, Theme.withAlpha(Theme.VIOLET, 120));
		g.textCenter(g.ellipsize(text, Fonts.BODY_B, pill.w() - g.dpf(20)), Fonts.BODY_B, pill.cx(), pill.cy(), Theme.TEXT);
	}

	private void look(Ui ui, Gfx g, Rect r, ModConfig cfg) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "sliders", Theme.SKY, "Oberfläche");
		Rect size = Widgets.settingRow(g, row(g, r, 0), "Größe", "Wie groß das Menü ist", g.dpf(210));
		cfg.uiSize = ui.segmented("settings:size", size.inset(0, g.dpf(4)), SIZES, Math.clamp(cfg.uiSize, 0, 2));
		cfg.animations = ui.toggle("settings:anim", Widgets.settingRow(g, row(g, r, 1), "Animationen",
			"Weiche Übergänge beim Öffnen und Wechseln", g.dpf(40)), cfg.animations);
		cfg.uiSounds = ui.toggle("settings:sounds", Widgets.settingRow(g, row(g, r, 2), "Klick-Sounds",
			"Ein leiser Klick bei Buttons", g.dpf(40)), cfg.uiSounds);
		cfg.blur = ui.toggle("settings:blur", Widgets.settingRow(g, row(g, r, 3), "Unscharfer Hintergrund",
			"Die Welt hinter dem Menü wird weichgezeichnet", g.dpf(40)), cfg.blur);
		cfg.videoThumbnails = ui.toggle("settings:thumbs", Widgets.settingRow(g, row(g, r, 4), "Video-Vorschaubilder",
			"Lädt die Bilder der Videos von YouTube", g.dpf(40)), cfg.videoThumbnails);
	}

	private void game(Ui ui, Gfx g, Rect r, ModConfig cfg) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "monitor", Theme.SUCCESS, "Im Spiel");
		cfg.hudEnabled = ui.toggle("settings:hud", Widgets.settingRow(g, row(g, r, 0), "Trainings-Anzeige",
			"Zeit, Treffer und Score während eines Trainings", g.dpf(40)), cfg.hudEnabled);
		Rect corner = Widgets.settingRow(g, row(g, r, 1), "Position der Anzeige", "Oben links oder oben rechts", g.dpf(170));
		cfg.hudCorner = ui.segmented("settings:corner", corner.inset(0, g.dpf(4)), CORNERS, Math.clamp(cfg.hudCorner, 0, 1));
		String voice = Voice.available() ? "Der Hotbar-Trainer sagt die Aufgaben laut an" : "Auf diesem PC gibt es keine Systemstimme";
		cfg.hotbarVoice = ui.toggle("settings:voice", Widgets.settingRow(g, row(g, r, 2), "Sprachansage", voice, g.dpf(40)), cfg.hotbarVoice);
		this.key(g, row(g, r, 3), "Menü öffnen", MaximTrainingClient.openMenu);
		this.key(g, row(g, r, 4), "Training beenden", MaximTrainingClient.stopKey);
		Rect bots = row(g, r, 5);
		g.text("Bots mehr oder weniger", Fonts.BODY_B, bots.x(), bots.cy() - g.dpf(8), Theme.TEXT);
		g.text("Im Aim-Lab mit Bots", Fonts.SMALL, bots.x(), bots.cy() + g.dpf(9), Theme.TEXT_3);
		float kx = bots.right() - this.keyWidth(g, MaximTrainingClient.botRemove);
		Widgets.keyCap(g, kx, bots.cy(), keyName(MaximTrainingClient.botRemove));
		float kx2 = kx - g.dpf(8) - this.keyWidth(g, MaximTrainingClient.botAdd);
		Widgets.keyCap(g, kx2, bots.cy(), keyName(MaximTrainingClient.botAdd));
	}

	private static String keyName(KeyMapping key) {
		return key.getTranslatedKeyMessage().getString().toUpperCase();
	}

	private float keyWidth(Gfx g, KeyMapping key) {
		return Math.max(g.dpf(22), g.width(keyName(key), Fonts.TINY) + g.dpf(12));
	}

	private void key(Gfx g, Rect r, String label, KeyMapping key) {
		g.text(label, Fonts.BODY_B, r.x(), r.cy() - g.dpf(8), Theme.TEXT);
		g.text("Ändern in Optionen \u2192 Steuerung", Fonts.SMALL, r.x(), r.cy() + g.dpf(9), Theme.TEXT_3);
		Widgets.keyCap(g, r.right() - this.keyWidth(g, key), r.cy(), keyName(key));
	}

	private void data(Ui ui, Gfx g, Rect r, ModConfig cfg) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "layers", Theme.WARN, "Deine Daten");
		Stats stats = Stats.get();

		Rect statsRow = Widgets.settingRow(g, row(g, r, 0), "Statistik",
			stats.sessions + (stats.sessions == 1 ? " Training" : " Trainings") + "  \u00b7  " + stats.rank().label, g.dpf(130));
		if (ui.button("settings:reset-stats", statsRow.inset(0, g.dpf(5)), "Zurücksetzen", "trash", Ui.Kind.SECONDARY, stats.sessions > 0)) {
			this.hub.showDialog(new HubScreen.Dialog("Statistik zurücksetzen?",
				"Löscht deinen Rang, alle Bestwerte, die geschafften Stufen und den Verlauf. Das kann man nicht rückgängig machen.", "trash",
				Theme.DANGER, "Alles löschen", Ui.Kind.DANGER, () -> {
					stats.reset();
					this.hub.toast("Statistik zurückgesetzt", "trash", Theme.WARN);
				}));
		}

		int read = cfg.readTechniques.size();
		int watched = cfg.watchedVideos.size();
		Rect learn = Widgets.settingRow(g, row(g, r, 1), "Lernfortschritt",
			read + (read == 1 ? " Technik" : " Techniken") + " gelesen  \u00b7  " + watched + (watched == 1 ? " Video" : " Videos") + " gesehen", g.dpf(130));
		if (ui.button("settings:reset-learn", learn.inset(0, g.dpf(5)), "Zurücksetzen", "undo", Ui.Kind.SECONDARY, read + watched > 0)) {
			this.hub.showDialog(new HubScreen.Dialog("Lernfortschritt zurücksetzen?",
				"Alle Techniken gelten wieder als ungelesen und alle Videos als nicht gesehen.", "undo", Theme.WARN, "Zurücksetzen",
				Ui.Kind.PRIMARY, () -> {
					cfg.readTechniques.clear();
					cfg.watchedVideos.clear();
					cfg.save();
					this.hub.toast("Lernfortschritt zurückgesetzt", "undo", Theme.SKY);
				}));
		}

		Rect folder = Widgets.settingRow(g, row(g, r, 2), "Ordner", "Einstellungen und Statistik als Dateien", g.dpf(130));
		if (ui.button("settings:folder", folder.inset(0, g.dpf(5)), "Öffnen", "external", Ui.Kind.SECONDARY)) {
			Blaze3D.openPath(FabricLoader.getInstance().getConfigDir());
		}

		// version line
		String version = FabricLoader.getInstance().getModContainer(MaximTraining.MOD_ID)
			.map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
		String line = "Maxim Training " + version + "  \u00b7  Minecraft " + SharedConstants.getCurrentVersion().name();
		g.text(line, Fonts.SMALL, r.x() + g.dpf(22), r.bottom() - g.dpf(24), Theme.TEXT_4);
	}
}
