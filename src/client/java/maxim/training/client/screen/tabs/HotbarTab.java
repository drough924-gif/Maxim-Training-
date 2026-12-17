package maxim.training.client.screen.tabs;

import java.util.List;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Stats;
import maxim.training.client.data.ItemNames;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.Widgets;
import maxim.training.client.train.HotbarSession;
import maxim.training.client.train.Sessions;
import maxim.training.client.train.Voice;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/** Hotbar trainer setup: live hotbar with the detected item names, level, rounds and mode. */
public class HotbarTab extends Tab {
	private static final String[] LEVEL_DETAILS = {
		"3,0 s \u00b7 Slots 1-5",
		"2,2 s \u00b7 Slots 1-6",
		"1,6 s \u00b7 alle Slots",
		"1,2 s \u00b7 Kombos",
		"0,9 s \u00b7 mehr Kombos",
		"0,7 s \u00b7 3er-Kombos"
	};
	private static final String[] MODE_DETAILS = {
		"Die Slot-Nummer wird angesagt",
		"Das Item wird angesagt",
		"Zahlen und Items gemischt"
	};
	private static final String[] TIPS = {
		"Schau aufs Fadenkreuz, nicht auf die Hotbar. Im Kampf hast du dafür keine Zeit.",
		"Leg die Items wie im echten Kampf. Der Trainer erkennt sie automatisch.",
		"Erst sauber, dann schnell: Fehlgriffe kosten mehr Punkte als langsame Treffer.",
		"Ab Schwer kommen Kombos wie Axt \u2192 Schwert: so brichst du Schilde."
	};
	private static final String[] ROUND_LABELS = {"10", "20", "30", "50"};

	public HotbarTab() {
		super("hotbar", "Hotbar", "keyboard");
	}

	@Override
	public String title() {
		return "Hotbar-Trainer";
	}

	@Override
	public String subtitle() {
		return "Slots blitzschnell und blind treffen";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		float gap = g.dpf(16);
		Rect bar = new Rect(area.x(), area.y(), area.w(), g.dpf(186));
		this.hotbar(ui, g, bar);
		float y = bar.bottom() + gap;
		float leftW = Math.round((area.w() - gap) * 0.58F);
		float rightW = area.w() - leftW - gap;
		float bestH = g.dpf(186);
		float tipsH = this.tipsHeight(g, rightW);
		float h = Math.max(g.dpf(420), bestH + gap + tipsH);
		Rect settings = new Rect(area.x(), y, leftW, h);
		this.settings(ui, g, settings);
		Rect best = new Rect(settings.right() + gap, y, rightW, bestH);
		this.best(g, best);
		Rect tips = new Rect(best.x(), best.bottom() + gap, rightW, h - bestH - gap);
		this.tips(g, tips);
		return settings.bottom() - area.y();
	}

	private void hotbar(Ui ui, Gfx g, Rect r) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "keyboard", Theme.WARN, "Deine Hotbar");
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		ModConfig cfg = ModConfig.get();

		// kit loader (needs the mod on the server)
		if (player != null && MaximTrainingClient.serverDrills()) {
			Sector sector = Sector.byId(cfg.hotbarKit);
			Rect load = new Rect(r.right() - g.dpf(22) - g.dpf(128), r.y() + g.dpf(12), g.dpf(128), g.dpf(30));
			if (ui.button("hotbar:kit", load, "Kit laden", "layers", Ui.Kind.SECONDARY)) {
				MaximTrainingClient.startDrill("kit", 0, 1, sector.id);
				this.hub.toast(sector.label + "-Kit geladen. " + MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString()
					+ " gibt dein Inventar zurück.", "layers", sector.color);
			}
			Rect next = new Rect(load.x() - g.dpf(8) - g.dpf(30), load.y(), g.dpf(30), load.h());
			float lw = g.width(sector.label, Fonts.SMALL_B);
			Rect prev = new Rect(next.x() - g.dpf(16) - lw - g.dpf(30), load.y(), g.dpf(30), load.h());
			if (ui.iconButton("hotbar:kit<", prev, "chev_left", Theme.TEXT_2, "Vorheriger Modus")) {
				cfg.hotbarKit = Sector.values()[Math.floorMod(sector.ordinal() - 1, Sector.values().length)].id;
			}
			g.textCenter(sector.label, Fonts.SMALL_B, (prev.right() + next.x()) / 2.0F, load.cy(), sector.color);
			if (ui.iconButton("hotbar:kit>", next, "chev_right", Theme.TEXT_2, "Nächster Modus")) {
				cfg.hotbarKit = Sector.values()[Math.floorMod(sector.ordinal() + 1, Sector.values().length)].id;
			}
		}

		Rect slots = new Rect(r.x() + g.dpf(22), r.y() + g.dpf(54), r.w() - g.dpf(44), g.dpf(98));
		Rect[] cells = slots.columns(9, g.dpf(8));
		int selected = player != null ? player.getInventory().getSelectedSlot() : -1;
		int items = 0;
		for (int i = 0; i < 9; i++) {
			Rect c = cells[i];
			ItemStack stack = player != null ? player.getInventory().getItem(i) : ItemStack.EMPTY;
			boolean active = i == selected;
			g.round(c, g.dpf(12), active ? Theme.withAlpha(Theme.VIOLET, 34) : Theme.INPUT);
			g.border(c, g.dpf(12), active ? Theme.withAlpha(Theme.VIOLET, 150) : Theme.BORDER_SOFT);
			String key = mc.options.keyHotbarSlots[i].getTranslatedKeyMessage().getString();
			Widgets.keyCap(g, c.x() + g.dpf(7), c.y() + g.dpf(17), key);
			if (!stack.isEmpty()) {
				items++;
				float s = g.dpf(32);
				g.item(stack, c.cx() - s / 2.0F, c.y() + g.dpf(32), s);
				String name = g.ellipsize(ItemNames.of(stack), Fonts.SMALL_B, c.w() - g.dpf(10));
				g.textCenter(name, Fonts.SMALL_B, c.cx(), c.bottom() - g.dpf(14), Theme.TEXT);
			} else {
				g.textCenter("Leer", Fonts.SMALL, c.cx(), c.cy() + g.dpf(10), Theme.TEXT_4);
			}
		}
		String status;
		int color;
		if (player == null) {
			status = "Betritt eine Welt, dann siehst du hier deine Hotbar.";
			color = Theme.TEXT_3;
		} else if (items < 2) {
			status = "Leg ein paar Items in die Hotbar (oder lade ein Kit), damit der Trainer sie ansagen kann.";
			color = Theme.WARN;
		} else {
			status = items + " Items erkannt. Der Trainer sagt sie mit Namen an.";
			color = Theme.TEXT_3;
		}
		g.text(g.ellipsize(status, Fonts.SMALL, r.w() - g.dpf(44)), Fonts.SMALL, r.x() + g.dpf(22), r.bottom() - g.dpf(17), color);
	}

	private void settings(Ui ui, Gfx g, Rect r) {
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "sliders", Theme.VIOLET, "Einstellungen");
		ModConfig cfg = ModConfig.get();
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);

		Widgets.label(g, x, y + g.dpf(4), "Schwierigkeit");
		Rect levels = new Rect(x, y + g.dpf(16), w, g.dpf(112));
		cfg.hotbarDifficulty = Widgets.levelPicker(ui, g, "hotbar:level", levels, cfg.hotbarDifficulty, LEVEL_DETAILS);
		y = levels.bottom() + g.dpf(14);

		Rect rounds = Widgets.settingRow(g, new Rect(x, y, w, g.dpf(40)), "Runden", "So viele Aufgaben pro Training", g.dpf(200));
		cfg.hotbarRounds = ui.segmented("hotbar:rounds", rounds.inset(0, g.dpf(3)), ROUND_LABELS, cfg.hotbarRounds);
		y += g.dpf(50);

		Rect mode = Widgets.settingRow(g, new Rect(x, y, w, g.dpf(40)), "Modus", MODE_DETAILS[Math.clamp(cfg.hotbarMode, 0, 2)], g.dpf(240));
		cfg.hotbarMode = ui.segmented("hotbar:mode", mode.inset(0, g.dpf(3)), HotbarSession.MODES, cfg.hotbarMode);
		y += g.dpf(50);

		boolean canSpeak = Voice.available();
		String voiceText = canSpeak ? "Sagt jede Aufgabe laut an (Systemstimme)" : "Auf diesem PC gibt es keine Systemstimme";
		Rect voice = Widgets.settingRow(g, new Rect(x, y, w, g.dpf(40)), "Sprachansage", voiceText, g.dpf(40));
		cfg.hotbarVoice = ui.toggle("hotbar:voice", voice, cfg.hotbarVoice);
		y += g.dpf(50);

		LocalPlayer player = Minecraft.getInstance().player;
		Rect start = new Rect(x, r.bottom() - g.dpf(22) - g.dpf(46), w, g.dpf(46));
		boolean running = Sessions.running();
		String label = player == null ? "Nur in einer Welt möglich" : "Training starten";
		if (ui.button("hotbar:start", start, label, "play", Ui.Kind.PRIMARY, player != null && !running)) {
			cfg.save();
			Sessions.start(new HotbarSession(HotbarSession.Settings.fromConfig()));
			this.hub.closeMenu();
		}
		if (running) {
			g.textCenter("Es läuft schon ein Training. Beende es mit "
				+ MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString() + ".", Fonts.SMALL, start.cx(), start.y() - g.dpf(14), Theme.WARN);
		}
	}

	private void best(Gfx g, Rect r) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "trophy", Theme.GOLD, "Deine Bestwerte");
		ModConfig cfg = ModConfig.get();
		Difficulty level = Difficulty.byId(cfg.hotbarDifficulty);
		String mode = "hotbar." + HotbarSession.MODES[Math.clamp(cfg.hotbarMode, 0, 2)].toLowerCase() + "." + level.ordinal();
		Stats stats = Stats.get();
		int best = stats.best(mode);
		float x = r.x() + g.dpf(22);
		String sub = level.label + " \u00b7 " + HotbarSession.MODES[Math.clamp(cfg.hotbarMode, 0, 2)];
		if (best >= 0) {
			String value = String.valueOf(best);
			g.text(value, Fonts.STAT_BIG, x, r.y() + g.dpf(76), Theme.score(best));
			float bw = g.width(value, Fonts.STAT_BIG);
			g.text("Punkte Rekord", Fonts.SMALL_B, x + bw + g.dpf(10), r.y() + g.dpf(69), Theme.TEXT_2);
			g.text(sub, Fonts.SMALL, x + bw + g.dpf(10), r.y() + g.dpf(85), Theme.TEXT_3);
		} else {
			g.text("Noch kein Rekord", Fonts.BODY_B, x, r.y() + g.dpf(68), Theme.TEXT_2);
			g.text(sub + " \u00b7 starte dein erstes Training", Fonts.SMALL, x, r.y() + g.dpf(86), Theme.TEXT_3);
		}
		List<Integer> recent = stats.recentScores("hotbar", 12);
		Widgets.label(g, x, r.y() + g.dpf(112), "Letzte Trainings");
		Rect spark = new Rect(x + g.dpf(4), r.y() + g.dpf(126), r.w() - g.dpf(52), g.dpf(40));
		Widgets.sparkline(g, spark, recent, Theme.WARN);
	}

	private float tipsHeight(Gfx g, float width) {
		float w = width - g.dpf(44) - g.dpf(16);
		float h = g.dpf(50) + g.dpf(14);
		for (String tip : TIPS) {
			h += g.paragraphHeight(tip, Fonts.BODY, w, g.dpf(19)) + g.dpf(10);
		}
		return h;
	}

	private void tips(Gfx g, Rect r) {
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "bulb", Theme.GOLD, "So wirst du schneller");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);
		for (String tip : TIPS) {
			y += Widgets.bullet(g, x, y, w, tip, Theme.WARN) + g.dpf(10);
		}
	}
}
