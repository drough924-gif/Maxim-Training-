package maxim.training.client.screen.tabs;

import java.util.Locale;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Stats;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.Widgets;
import maxim.training.client.train.Sessions;
import maxim.training.client.train.aim.AimMode;
import maxim.training.client.train.aim.BotTrackingSession;
import maxim.training.client.train.aim.SensFinderSession;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Aim lab: all modes in a list on the left, the chosen one with its settings and records on the right, tips below. */
public class AimTab extends Tab {
	private static final float ROW = 50.0F;
	private static final float ROW_GAP = 6.0F;
	private static final String[] BOT_COUNTS = {"1", "2", "3", "4", "5"};
	private static final String[] TARGET_LEVELS = {
		"Riesige Ziele", "Große Ziele", "Mittlere Ziele", "Kleine Ziele", "Winzige Ziele", "Pro-Ziele"
	};
	private static final String[] SPEED_LEVELS = {
		"Langsam", "Gemütlich", "Normal", "Flink", "Sehr schnell", "Unberechenbar"
	};

	private static @Nullable String requested;

	public AimTab() {
		super("aim", "Aim-Lab", "crosshair");
	}

	@Override
	public String subtitle() {
		return "Zielen, Tracking und deine perfekte Sensitivity";
	}

	/** Pre-selects a mode (its id, e.g. "sens") the next time the page is drawn. */
	public static void requestMode(String mode) {
		requested = mode;
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		ModConfig cfg = ModConfig.get();
		if (requested != null) {
			cfg.aimMode = AimMode.byId(requested).id;
			requested = null;
		}
		AimMode mode = AimMode.byId(cfg.aimMode);
		float gap = g.dpf(16);
		float leftW = Math.round((area.w() - gap) * 0.36F);
		float rightW = area.w() - leftW - gap;

		float h = Math.max(modesHeight(g), detailHeight(g, mode, rightW));
		Rect list = new Rect(area.x(), area.y(), leftW, h);
		Rect detail = new Rect(list.right() + gap, area.y(), rightW, h);
		this.detail(ui, g, detail, mode);
		this.modes(ui, g, list);

		// a click in the list may have picked another mode
		mode = AimMode.byId(cfg.aimMode);
		Rect tips = new Rect(area.x(), list.bottom() + gap, area.w(), tipsHeight(g, mode, area.w()));
		tips(g, tips, mode);
		return tips.bottom() - area.y();
	}

	// ------------------------------------------------------------------ mode list

	private static float modesHeight(Gfx g) {
		int n = AimMode.values().length;
		return g.dpf(50) + n * g.dpf(ROW) + (n - 1) * g.dpf(ROW_GAP) + g.dpf(12);
	}

	private void modes(Ui ui, Gfx g, Rect r) {
		Widgets.panel(g, r);
		Widgets.title(g, r, "grid", Theme.VIOLET, "Modi");
		ModConfig cfg = ModConfig.get();
		Stats stats = Stats.get();
		Difficulty level = Difficulty.byId(cfg.aimDifficulty);
		float y = r.y() + g.dpf(50);
		for (AimMode mode : AimMode.values()) {
			Rect row = new Rect(r.x() + g.dpf(10), y, r.w() - g.dpf(20), g.dpf(ROW));
			String id = "aim:mode:" + mode.id;
			boolean[] click = new boolean[1];
			float hover = ui.card(id, row, click);
			if (click[0]) {
				cfg.aimMode = mode.id;
			}
			float s = ui.anim(id, 1, mode.id.equals(cfg.aimMode) ? 1.0F : 0.0F, 14.0F);
			float radius = g.dpf(12);
			g.round(row, radius, Theme.mix(Theme.withAlpha(0xFFFFFF, Math.round(9 * hover)), Theme.withAlpha(mode.color, 30), s));
			if (s > 0.01F) {
				g.border(row, radius, Theme.withAlpha(mode.color, Math.round(110 * s)));
				g.round(row.x(), row.y() + g.dpf(14), g.dpf(3), row.h() - g.dpf(28), g.dpf(1.5F), Theme.withAlpha(mode.color, Math.round(255 * s)));
			}
			Rect tile = new Rect(row.x() + g.dpf(12), row.cy() - g.dpf(16), g.dpf(32), g.dpf(32));
			g.round(tile, g.dpf(10), Theme.withAlpha(mode.color, Math.round(34 + 20 * Math.max(hover, s))));
			g.iconC(mode.icon, tile.cx(), tile.cy(), g.dp(17), mode.color);

			// best score and today's check sit on the name line, so the tagline gets the full width
			float lineY = row.cy() - g.dpf(8);
			float right = row.right() - g.dpf(14);
			int best = stats.best(mode.statsKey(level));
			if (best >= 0) {
				String text = String.valueOf(best);
				g.textRight(text, Fonts.BODY_B, right, lineY, Theme.score(best));
				right -= g.width(text, Fonts.BODY_B) + g.dpf(8);
			}
			if (stats.doneToday("aim." + mode.id)) {
				g.icon("check", right - g.dpf(13), lineY - g.dpf(6.5F), g.dp(13), Theme.SUCCESS);
				right -= g.dpf(21);
			}
			float tx = tile.right() + g.dpf(12);
			g.text(g.ellipsize(mode.label, Fonts.BODY_B, right - tx - g.dpf(4)), Fonts.BODY_B, tx, lineY, Theme.mix(Theme.TEXT_2, Theme.TEXT, Math.max(hover, s)));
			g.text(g.ellipsize(mode.tagline, Fonts.SMALL, row.right() - g.dpf(14) - tx), Fonts.SMALL, tx, row.cy() + g.dpf(9), Theme.TEXT_3);
			y += g.dpf(ROW) + g.dpf(ROW_GAP);
		}
	}

	// ------------------------------------------------------------------ settings of the chosen mode

	private static float detailHeight(Gfx g, AimMode mode, float width) {
		float h = g.dpf(22) + g.dpf(48) + g.dpf(18);
		h += g.paragraphHeight(mode.description, Fonts.BODY, width - g.dpf(44), g.dpf(19)) + g.dpf(18);
		h += g.dpf(16) + g.dpf(112) + g.dpf(14);
		h += g.dpf(50) + g.dpf(50);
		return h + g.dpf(10) + g.dpf(72) + g.dpf(14) + g.dpf(46) + g.dpf(22);
	}

	private void detail(Ui ui, Gfx g, Rect r, AimMode mode) {
		Widgets.panel(g, r);
		ModConfig cfg = ModConfig.get();
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);

		Rect tile = new Rect(x, r.y() + g.dpf(22), g.dpf(48), g.dpf(48));
		g.round(tile, g.dpf(14), Theme.withAlpha(mode.color, 40));
		g.border(tile, g.dpf(14), Theme.withAlpha(mode.color, 90));
		g.iconC(mode.icon, tile.cx(), tile.cy(), g.dp(24), mode.color);
		g.text(mode.label, Fonts.H2, tile.right() + g.dpf(14), tile.cy() - g.dpf(10), Theme.TEXT);
		g.text(mode.tagline, Fonts.SMALL, tile.right() + g.dpf(14), tile.cy() + g.dpf(12), Theme.TEXT_3);
		if (Stats.get().doneToday("aim." + mode.id)) {
			String done = "HEUTE ERLEDIGT";
			ui.chip(r.right() - g.dpf(22) - g.width(done, Fonts.TINY) - g.dpf(14), tile.cy(), done, Theme.SUCCESS, false);
		}
		float y = tile.bottom() + g.dpf(18);
		y += g.paragraph(mode.description, Fonts.BODY, x, y, w, g.dpf(19), Theme.TEXT_2) + g.dpf(18);

		Widgets.label(g, x, y + g.dpf(4), "Schwierigkeit");
		Rect levels = new Rect(x, y + g.dpf(16), w, g.dpf(112));
		cfg.aimDifficulty = Widgets.levelPicker(ui, g, "aim:level", levels, cfg.aimDifficulty, levelDetails(mode));
		y = levels.bottom() + g.dpf(14);

		int option = Math.clamp(cfg.aimDuration, 0, mode.options.length - 1);
		Rect opt = Widgets.settingRow(g, new Rect(x, y, w, g.dpf(40)), mode.optionLabel, optionDescription(mode, option), g.dpf(270));
		cfg.aimDuration = ui.segmented("aim:option", opt.inset(0, g.dpf(3)), mode.options, option);
		y += g.dpf(50);

		if (mode == AimMode.BOTS) {
			Rect bots = Widgets.settingRow(g, new Rect(x, y, w, g.dpf(40)), "Bots am Anfang", "Im Training jederzeit mehr oder weniger", g.dpf(220));
			cfg.trackerBots = ui.segmented("aim:bots", bots.inset(0, g.dpf(3)), BOT_COUNTS, Math.clamp(cfg.trackerBots - 1, 0, 4)) + 1;
		} else if (mode == AimMode.SENS) {
			String text = "Aktuell " + SensFinderSession.percent(Minecraft.getInstance().options.sensitivity().get());
			if (cfg.sensRecommended >= 0.0) {
				text += "   \u00b7   Letzte Empfehlung " + SensFinderSession.percent(cfg.sensRecommended);
			}
			Widgets.notice(g, new Rect(x, y, w, g.dpf(38)), "mouse", mode.color, text);
		} else {
			Widgets.notice(g, new Rect(x, y, w, g.dpf(38)), "award", mode.color, scoring(mode));
		}

		Minecraft mc = Minecraft.getInstance();
		boolean inWorld = mc.player != null && mc.level != null;
		boolean running = Sessions.running();
		Rect start = new Rect(x, r.bottom() - g.dpf(22) - g.dpf(46), w, g.dpf(46));
		records(g, new Rect(x, start.y() - g.dpf(14) - g.dpf(72), w, g.dpf(72)), mode, Difficulty.byId(cfg.aimDifficulty));
		String label = inWorld ? mode.label + " starten" : "Nur in einer Welt möglich";
		if (ui.button("aim:start", start, label, "play", Ui.Kind.PRIMARY, inWorld && !running)) {
			cfg.save();
			Sessions.start(mode.create(Difficulty.byId(cfg.aimDifficulty), cfg.aimDuration));
			this.hub.closeMenu();
		}
		if (running) {
			g.textCenter("Es läuft schon ein Training. Beende es mit "
				+ MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString() + ".", Fonts.SMALL, start.cx(), start.y() - g.dpf(14), Theme.WARN);
		}
	}

	private static String[] levelDetails(AimMode mode) {
		String[] details = new String[Difficulty.all().length];
		for (Difficulty d : Difficulty.all()) {
			int i = d.ordinal();
			details[i] = switch (mode) {
				case TRACKING, BOTS -> SPEED_LEVELS[i];
				case REACTION -> "Ziel unter " + Math.round(d.lerp(380.0F, 220.0F)) + " ms";
				case CPS -> String.format(Locale.GERMANY, "Ziel %.0f CPS", d.lerp(5.0F, 11.0F));
				default -> TARGET_LEVELS[i];
			};
		}
		return details;
	}

	/** How the score of a mode comes about, in one line. */
	private static String scoring(AimMode mode) {
		return switch (mode) {
			case GRIDSHOT -> "Wertung: Treffer pro Sekunde und Genauigkeit";
			case FLICK, MICRO -> "Wertung: Zeit pro Ziel und Genauigkeit";
			case TRACKING -> "Wertung: Anteil der Zeit auf dem Ziel";
			case PLACEMENT -> "Wertung: Höhe beim Erscheinen und Zeit bis zum Treffer";
			case REACTION -> "Wertung: Durchschnitt, Fehlstarts kosten Punkte";
			case CPS -> "Wertung: Klicks pro Sekunde im Durchschnitt";
			default -> "";
		};
	}

	private static String optionDescription(AimMode mode, int option) {
		return switch (mode) {
			case SENS -> "Mehr Ziele, genaueres Ergebnis";
			case GRIDSHOT, TRACKING, CPS -> "So lange dauert eine Runde";
			case BOTS -> mode.values[option] == 0 ? "Läuft, bis du beendest" : "So lange dauert eine Runde";
			case REACTION -> "So oft wird gemessen";
			default -> "So viele Ziele pro Training";
		};
	}

	// ------------------------------------------------------------------ records and tips

	/** Record for the chosen level and the last results of the mode. */
	private static void records(Gfx g, Rect r, AimMode mode, Difficulty level) {
		g.round(r, g.dpf(12), Theme.INPUT);
		g.border(r, g.dpf(12), Theme.BORDER_SOFT);
		Stats stats = Stats.get();
		int best = stats.best(mode.statsKey(level));
		float x = r.x() + g.dpf(16);
		Widgets.label(g, x, r.y() + g.dpf(18), "Rekord \u00b7 " + level.label);
		if (best >= 0) {
			String value = String.valueOf(best);
			g.text(value, Fonts.STAT, x, r.y() + g.dpf(47), Theme.score(best));
			g.text("Punkte", Fonts.SMALL_B, x + g.width(value, Fonts.STAT) + g.dpf(8), r.y() + g.dpf(49), Theme.TEXT_3);
		} else {
			g.text("Noch keiner", Fonts.BODY_B, x, r.y() + g.dpf(47), Theme.TEXT_3);
		}
		float sx = r.x() + Math.round(r.w() * 0.4F);
		g.rect(sx - g.dpf(16), r.y() + g.dpf(14), Math.max(1.0F, g.dpf(1)), r.h() - g.dpf(28), Theme.BORDER_SOFT);
		Widgets.label(g, sx, r.y() + g.dpf(18), "Letzte Trainings");
		Rect spark = new Rect(sx + g.dpf(6), r.y() + g.dpf(34), r.right() - sx - g.dpf(28), r.h() - g.dpf(46));
		Widgets.sparkline(g, spark, stats.recentScores("aim." + mode.id, 12), mode.color);
	}

	private static String[] tipsFor(AimMode mode) {
		return switch (mode) {
			case SENS -> new String[]{
				"Spiel jede Runde ganz normal, nicht vorsichtiger als sonst.",
				"Welche Empfindlichkeit gerade läuft, siehst du erst am Ende. So kannst du dich nicht selbst austricksen.",
				"Nach dem Übernehmen ein paar Tage dabei bleiben. Dein Muskelgedächtnis braucht Zeit."
			};
			case GRIDSHOT -> new String[]{
				"Nimm immer das Ziel, das am nächsten ist. Kurze Wege sind schnelle Wege.",
				"Schau schon zum nächsten Ziel, während du klickst.",
				"Erst sauber treffen, dann schneller werden. Fehlschüsse kosten Punkte."
			};
			case FLICK -> new String[]{
				"Eine schnelle Bewegung zum Ziel, kurz korrigieren, dann klicken.",
				"Große Wege aus dem Arm, das feine Stoppen aus dem Handgelenk.",
				"Lieber sauber stoppen als übers Ziel hinausschießen."
			};
			case MICRO -> new String[]{
				"Die Maus locker halten. Eine verkrampfte Hand zittert.",
				"Kleine Korrekturen kommen aus den Fingern, nicht aus dem Arm.",
				"Erst klicken, wenn das Fadenkreuz ruhig auf dem Ziel liegt."
			};
			case TRACKING -> new String[]{
				"Beweg die Maus gleichmäßig mit, statt ruckartig hinterherzuziehen.",
				"Achte auf Richtungswechsel: Wer reagiert statt rät, bleibt drauf.",
				"Genau so hältst du im echten Kampf einen strafenden Gegner im Fadenkreuz."
			};
			case BOTS -> new String[]{
				"Halte den Bot in der Mitte des Fadenkreuzes, auch wenn er springt.",
				"Mehr Bots machen es schwerer: Mit " + BotTrackingSession.keyLabel(MaximTrainingClient.botAdd) + " holst du neue dazu, mit "
					+ BotTrackingSession.keyLabel(MaximTrainingClient.botRemove) + " löschst du einen.",
				"Klicks zählen mit: Jeder Klick auf einen Bot ist ein Treffer in der Auswertung."
			};
			case PLACEMENT -> new String[]{
				"Gegner tauchen auf Kopfhöhe auf. Lass dein Fadenkreuz immer dort.",
				"Nach jedem Treffer sofort zurück auf Kopfhöhe, nicht auf den Boden schauen.",
				"Je weniger du hoch und runter ziehen musst, desto schneller triffst du."
			};
			case REACTION -> new String[]{
				"Schau auf die Bildschirmmitte und bleib locker.",
				"Nicht raten: Ein Fehlstart kostet mehr als eine langsame Reaktion.",
				"Unter 250 ms ist gut, unter 200 ms ist richtig stark."
			};
			case CPS -> new String[]{
				"Gleichmäßig klicken ist wichtiger als kurz extrem schnell.",
				"In 1.9+ PvP zählt der Angriffs-Cooldown: Dort schlägst du besser im Takt als möglichst oft.",
				"Wenn die Hand müde wird, Pause machen. Deine Hand geht vor."
			};
		};
	}

	private static float tipWidth(Gfx g, float width) {
		return (width - g.dpf(44) - 2.0F * g.dpf(28)) / 3.0F;
	}

	private static float tipsHeight(Gfx g, AimMode mode, float width) {
		float text = tipWidth(g, width) - g.dpf(34);
		float max = 0.0F;
		for (String tip : tipsFor(mode)) {
			max = Math.max(max, g.paragraphHeight(tip, Fonts.BODY, text, g.dpf(19)));
		}
		return g.dpf(50) + max + g.dpf(22);
	}

	private static void tips(Gfx g, Rect r, AimMode mode) {
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "bulb", Theme.GOLD, "So wirst du besser");
		float col = tipWidth(g, r.w());
		String[] tips = tipsFor(mode);
		for (int i = 0; i < tips.length; i++) {
			float x = r.x() + g.dpf(22) + i * (col + g.dpf(28));
			g.circle(x + g.dpf(11), y + g.dpf(9.5F), g.dpf(22), Theme.withAlpha(mode.color, 40));
			g.textCenter(String.valueOf(i + 1), Fonts.SMALL_B, x + g.dpf(11), y + g.dpf(9.5F), mode.color);
			g.paragraph(tips[i], Fonts.BODY, x + g.dpf(34), y, col - g.dpf(34), g.dpf(19), Theme.TEXT_2);
		}
	}
}
