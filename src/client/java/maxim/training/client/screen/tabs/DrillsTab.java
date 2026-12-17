package maxim.training.client.screen.tabs;

import java.util.List;
import java.util.function.BooleanSupplier;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Stats;
import maxim.training.client.data.Drills;
import maxim.training.client.data.Drills.Drill;
import maxim.training.client.data.Drills.Mlg;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.Widgets;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import org.jspecify.annotations.Nullable;

/** Single skills to practise on their own: movement (parkour, MLG, bow), fighting skills and the focus drills of the game modes. */
public class DrillsTab extends Tab {
	private static final String[] LEVELS = {"Anfänger", "Leicht", "Mittel", "Schwer", "Ultra", "Legende"};
	private static final String[] TARGETS = {"1 Ziel", "2 Ziele", "3 Ziele"};
	private static final int MLG_TRIES = 5;
	private static final float CARD_H = 206.0F;
	private static final float OPTIONS_H = 64.0F;

	/** Extra controls of a card, drawn in the space above its footer. */
	private interface Options {
		void draw(Ui ui, Gfx g, Rect area);
	}

	public DrillsTab() {
		super("drills", "Drills", "dumbbell");
	}

	@Override
	public String subtitle() {
		return "Parkour, MLG, Bogen und Kampf-Skills gezielt einzeln üben";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		ModConfig cfg = ModConfig.get();

		// one level for every drill
		Rect top = new Rect(area.x(), area.y(), area.w(), g.dpf(78));
		Widgets.panel(g, top);
		float x = top.x() + g.dpf(22);
		g.text("Schwierigkeit", Fonts.H3, x, top.y() + g.dpf(29), Theme.TEXT);
		g.text("Gilt für alle Drills hier und in den Sektoren", Fonts.SMALL, x, top.y() + g.dpf(51), Theme.TEXT_3);
		float sw = Math.min(g.dpf(580), top.w() - g.dpf(330));
		Rect seg = new Rect(top.right() - g.dpf(22) - sw, top.cy() - g.dpf(18), sw, g.dpf(36));
		cfg.drillDifficulty = ui.segmented("drills:level", seg, LEVELS, Math.clamp(cfg.drillDifficulty, 0, 5));
		Difficulty level = Difficulty.byId(cfg.drillDifficulty);
		float y = top.bottom() + g.dpf(14);

		String blocker = MaximTrainingClient.trainingBlocker(true);
		if (blocker != null && !blocker.startsWith("Es läuft")) {
			String text = blocker.startsWith("Nur")
				? "Drills starten nur in einer Welt. Im Einzelspieler klappt alles."
				: "Dieser Server hat die Mod nicht. Im Einzelspieler klappt alles.";
			Widgets.notice(g, new Rect(area.x(), y, area.w(), g.dpf(38)), "info", Theme.SKY, text);
			y += g.dpf(52);
		} else if (blocker != null) {
			Widgets.notice(g, new Rect(area.x(), y, area.w(), g.dpf(38)), "timer", Theme.WARN,
				"Es läuft schon ein Training. " + MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString() + " beendet es.");
			y += g.dpf(52);
		} else {
			y += g.dpf(10);
		}

		int columns = area.w() >= g.dpf(760) ? 3 : 2;
		float gap = g.dpf(14);
		float cw = (area.w() - gap * (columns - 1)) / columns;

		// movement: the cards with options are taller
		y = section(g, area.x(), y, Theme.SKY, "Bewegung", "Parkour, MLG und Bogen");
		float tall = g.dpf(CARD_H + OPTIONS_H);
		Rect[] movement = this.grid(area.x(), y, cw, tall, gap, columns, 3);
		this.card(ui, g, movement[0], Drills.PARKOUR, level, Theme.SKY, this::parkourInfo,
			() -> MaximTrainingClient.startDrill("parkour", level.ordinal(), 1, ""));
		Mlg mlg = Drills.mlg(cfg.mlgVariant);
		this.card(ui, g, movement[1], Drills.MLG, level, Theme.SKY, this::mlgOptions,
			() -> MaximTrainingClient.startDrill("mlg", level.ordinal(), MLG_TRIES, mlg.id()));
		this.card(ui, g, movement[2], Drills.BOW, level, Theme.SKY, this::bowOptions,
			() -> MaximTrainingClient.startDrill("bow", level.ordinal(), cfg.bowTargets, ""));
		y = bottom(movement) + g.dpf(30);

		y = section(g, area.x(), y, Theme.VIOLET, "Kampf-Skills", "Das braucht jeder Spielmodus");
		List<Drill> skills = Drills.SKILLS;
		Rect[] skillCards = this.grid(area.x(), y, cw, g.dpf(CARD_H), gap, columns, skills.size());
		for (int i = 0; i < skills.size(); i++) {
			Drill drill = skills.get(i);
			this.card(ui, g, skillCards[i], drill, level, Theme.VIOLET, null, () -> drill.practice().start(level));
		}
		y = bottom(skillCards) + g.dpf(30);

		y = section(g, area.x(), y, Theme.PINK, "Spielmodi", "Die Spezial-Drills der Tierlist-Modi");
		List<Drill> modes = Drills.MODES;
		Rect[] modeCards = this.grid(area.x(), y, cw, g.dpf(CARD_H), gap, columns, modes.size() + 1);
		for (int i = 0; i < modes.size(); i++) {
			Drill drill = modes.get(i);
			int color = drill.sector() != null ? drill.sector().color : Theme.PINK;
			this.card(ui, g, modeCards[i], drill, level, color, null, () -> drill.practice().start(level));
		}
		this.sectorsLink(ui, g, modeCards[modes.size()]);
		return bottom(modeCards) - area.y();
	}

	private Rect[] grid(float x, float y, float cw, float ch, float gap, int columns, int count) {
		Rect[] out = new Rect[count];
		for (int i = 0; i < count; i++) {
			out[i] = new Rect(x + (i % columns) * (cw + gap), y + (i / columns) * (ch + gap), cw, ch);
		}
		return out;
	}

	private static float bottom(Rect[] cards) {
		return cards[cards.length - 1].bottom();
	}

	/** Section header; returns the y below it. */
	private static float section(Gfx g, float x, float y, int color, String title, String text) {
		g.circle(x + g.dpf(5), y + g.dpf(8), g.dpf(10), color);
		g.text(title, Fonts.H3, x + g.dpf(20), y + g.dpf(8), Theme.TEXT);
		g.text(text, Fonts.SMALL, x + g.dpf(32) + g.width(title, Fonts.H3), y + g.dpf(9), Theme.TEXT_3);
		return y + g.dpf(28);
	}

	// ------------------------------------------------------------------ the card

	private void card(Ui ui, Gfx g, Rect r, Drill drill, Difficulty level, int accent, @Nullable Options options, BooleanSupplier start) {
		float radius = g.dpf(16);
		g.round(r, radius, Theme.CARD);
		ui.pushClip(r.inset(g.dpf(1)));
		g.glow(r.x() + g.dpf(40), r.y() + g.dpf(40), g.dpf(130), g.dpf(90), Theme.withAlpha(accent, 22));
		ui.popClip();
		g.border(r, radius, Theme.BORDER_SOFT);

		float x = r.x() + g.dpf(18);
		float w = r.w() - g.dpf(36);
		Rect tile = new Rect(x, r.y() + g.dpf(18), g.dpf(46), g.dpf(46));
		g.round(tile, g.dpf(13), Theme.withAlpha(accent, 34));
		g.border(tile, g.dpf(13), Theme.withAlpha(accent, 80));
		if (drill.sector() != null) {
			float is = g.dpf(28);
			g.item(drill.sector().icon, tile.cx() - is / 2.0F, tile.cy() - is / 2.0F, is, accent);
		} else {
			g.iconC(drill.practice().icon, tile.cx(), tile.cy(), g.dp(22), accent);
		}
		float tx = tile.right() + g.dpf(14);
		float tw = r.right() - g.dpf(18) - tx;
		boolean today = drill.statsKey() != null && Stats.get().doneToday(drill.statsKey());
		g.text(g.ellipsize(drill.title(), Fonts.H3, tw - (today ? g.dpf(24) : 0)), Fonts.H3, tx, tile.y() + g.dpf(14), Theme.TEXT);
		if (today) {
			g.iconC("check", r.right() - g.dpf(26), tile.y() + g.dpf(14), g.dp(14), Theme.SUCCESS);
		}
		String detail = drill.detail(level);
		g.text(g.ellipsize(detail.isEmpty() ? level.label : detail, Fonts.SMALL_B, tw), Fonts.SMALL_B, tx, tile.y() + g.dpf(34),
			Theme.mix(level.color, 0xFFFFFFFF, 0.3F));

		List<String> lines = TechniquesTab.clamp(g, drill.text(), Fonts.SMALL, w, 3);
		float ty = tile.bottom() + g.dpf(18);
		for (int i = 0; i < lines.size(); i++) {
			g.text(lines.get(i), Fonts.SMALL, x, ty + i * g.dpf(16), Theme.TEXT_2);
		}

		// footer: the best result and the start button
		Rect button = new Rect(r.right() - g.dpf(16) - g.dpf(104), r.bottom() - g.dpf(16) - g.dpf(34), g.dpf(104), g.dpf(34));
		if (options != null) {
			float top = ty + 3 * g.dpf(16) + g.dpf(10);
			options.draw(ui, g, new Rect(x, top, w, button.y() - g.dpf(12) - top));
		}
		String key = drill == Drills.MLG ? "drill.mlg." + Drills.mlg(ModConfig.get().mlgVariant).id() : drill.statsKey();
		Stats.Best best = key != null ? Stats.get().bests.get(key) : null;
		if (best != null) {
			g.text("Bestwert", Fonts.TINY, x, button.cy() - g.dpf(8), Theme.TEXT_3);
			g.text(best.score + "  \u00b7  " + Difficulty.byId(best.difficulty).label, Fonts.SMALL_B, x, button.cy() + g.dpf(8), Theme.TEXT_2);
		} else {
			g.text("Noch nicht gespielt", Fonts.SMALL, x, button.cy(), Theme.TEXT_4);
		}
		boolean ok = MaximTrainingClient.trainingBlocker(drill.practice().server) == null;
		if (ui.button("drills:start:" + drill.practice().name(), button, "Starten", "play", Ui.Kind.PRIMARY, ok)) {
			ModConfig.get().save();
			if (start.getAsBoolean()) {
				this.hub.closeMenu();
			} else {
				this.hub.toast("Das Training konnte nicht starten.", "x", Theme.DANGER);
			}
		}
	}

	// ------------------------------------------------------------------ options of single drills

	private void parkourInfo(Ui ui, Gfx g, Rect r) {
		String[] lines = {"Checkpoints alle paar Sprünge", "Die Zeit läuft ab dem ersten Sprung", "Nur du siehst den Parcours"};
		float y = r.y() + g.dpf(4);
		for (String line : lines) {
			g.iconC("check", r.x() + g.dpf(7), y + g.dpf(8), g.dp(12), Theme.SKY);
			g.text(g.ellipsize(line, Fonts.SMALL, r.w() - g.dpf(22)), Fonts.SMALL, r.x() + g.dpf(22), y + g.dpf(8), Theme.TEXT_2);
			y += g.dpf(24);
		}
	}

	/** The ways to land as a row of item buttons; the chosen one is named in the label. */
	private void mlgOptions(Ui ui, Gfx g, Rect r) {
		ModConfig cfg = ModConfig.get();
		Mlg chosen = Drills.mlg(cfg.mlgVariant);
		Widgets.label(g, r.x(), r.y() + g.dpf(4), "Landen mit");
		float lx = r.x() + g.width("LANDEN MIT", Fonts.TINY) + g.dpf(8);
		g.text(chosen.label(), Fonts.SMALL_B, lx, r.y() + g.dpf(4), Theme.SKY);
		int n = Drills.MLGS.size();
		float gap = g.dpf(5);
		float size = Math.min(g.dpf(34), (r.w() - gap * (n - 1)) / n);
		float is = Math.min(g.dpf(20), size - g.dpf(10));
		float y = r.y() + g.dpf(16);
		for (int i = 0; i < n; i++) {
			Mlg mlg = Drills.MLGS.get(i);
			Rect b = new Rect(r.x() + i * (size + gap), y, size, size);
			String id = "drills:mlg:" + mlg.id();
			boolean hovered = ui.interact(id, b);
			if (ui.clicked(id, b) && mlg != chosen) {
				cfg.mlgVariant = mlg.id();
				Ui.click();
			}
			if (hovered) {
				ui.tooltip(mlg.label());
			}
			boolean on = mlg.id().equals(cfg.mlgVariant);
			float hv = ui.hoverAnim(id, hovered);
			float sel = ui.anim(id, 1, on ? 1.0F : 0.0F, 14.0F);
			g.round(b, g.dpf(9), Theme.mix(Theme.mix(Theme.INPUT, Theme.CARD_HOVER, hv), Theme.withAlpha(Theme.SKY, 56), sel));
			g.border(b, g.dpf(9), Theme.mix(Theme.mix(Theme.BORDER_SOFT, Theme.BORDER_STRONG, hv), Theme.withAlpha(Theme.SKY, 190), sel));
			g.item(mlg.item(), b.cx() - is / 2.0F, b.cy() - is / 2.0F, is, Theme.SKY);
		}
	}

	private void bowOptions(Ui ui, Gfx g, Rect r) {
		ModConfig cfg = ModConfig.get();
		Widgets.label(g, r.x(), r.y() + g.dpf(4), "Ziele gleichzeitig");
		Rect seg = new Rect(r.x(), r.y() + g.dpf(14), r.w(), g.dpf(32));
		cfg.bowTargets = ui.segmented("drills:bow", seg, TARGETS, Math.clamp(cfg.bowTargets - 1, 0, 2)) + 1;
	}

	private void sectorsLink(Ui ui, Gfx g, Rect r) {
		float radius = g.dpf(16);
		g.round(r, radius, Theme.withAlpha(Theme.CARD, 150));
		g.border(r, radius, Theme.BORDER);
		float x = r.x() + g.dpf(18);
		float w = r.w() - g.dpf(36);
		Rect tile = new Rect(x, r.y() + g.dpf(18), g.dpf(46), g.dpf(46));
		g.round(tile, g.dpf(13), Theme.withAlpha(Theme.PINK, 30));
		g.iconC("swords", tile.cx(), tile.cy(), g.dp(22), Theme.PINK);
		float tx = tile.right() + g.dpf(14);
		g.text("Alle Spielmodi", Fonts.H3, tx, tile.y() + g.dpf(14), Theme.TEXT);
		g.text("10 Modi der Tierlists", Fonts.SMALL_B, tx, tile.y() + g.dpf(34), Theme.TEXT_3);
		List<String> lines = TechniquesTab.clamp(g, "Kämpfe gegen Bots von 1v1 bis 1v4, mit dem passenden Kit, Tipps und Videos zu jedem Modus.",
			Fonts.SMALL, w, 3);
		for (int i = 0; i < lines.size(); i++) {
			g.text(lines.get(i), Fonts.SMALL, x, tile.bottom() + g.dpf(18) + i * g.dpf(16), Theme.TEXT_2);
		}
		Rect button = new Rect(x, r.bottom() - g.dpf(16) - g.dpf(34), w, g.dpf(34));
		if (ui.button("drills:sectors", button, "Zu den Sektoren", "chev_right", Ui.Kind.SECONDARY)) {
			this.hub.open("sectors");
		}
	}
}
