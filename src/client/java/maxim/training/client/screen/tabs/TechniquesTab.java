package maxim.training.client.screen.tabs;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.DrillState;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.data.Techniques;
import maxim.training.client.data.Techniques.Level;
import maxim.training.client.data.Techniques.Practice;
import maxim.training.client.data.Techniques.Technique;
import maxim.training.client.data.Videos;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.VideoRows;
import maxim.training.client.screen.Widgets;
import maxim.training.client.train.Sessions;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Every technique from beginner to pro: a filterable library and a page per technique with steps, mistakes, drill and videos. */
public class TechniquesTab extends Tab {
	private static final String[] FILTERS = {"Alle", "Anfänger", "Fortgeschritten", "Profi"};
	private static final float CARD_H = 112.0F;
	private static @Nullable String requested;

	private @Nullable Technique selected;
	private Difficulty practiceLevel = Difficulty.MEDIUM;

	public TechniquesTab() {
		super("techniques", "Techniken", "cap");
	}

	/** Opens a technique the next time the tab is shown. */
	public static void requestTechnique(String id) {
		requested = id;
	}

	@Override
	public String title() {
		return this.selected != null ? this.selected.title() : "Techniken";
	}

	@Override
	public String subtitle() {
		if (this.selected != null) {
			return this.selected.level().label + "  \u00b7  Schritt für Schritt erklärt";
		}
		return "Vom Anfänger bis zum Profi: jede Technik erklärt";
	}

	@Override
	public @Nullable Runnable back() {
		return this.selected == null ? null : () -> {
			this.selected = null;
			this.hub.pageChanged();
		};
	}

	@Override
	public String scrollKey() {
		return this.selected != null ? "techniques:" + this.selected.id() : "techniques";
	}

	private void open(Technique technique) {
		this.selected = technique;
		this.practiceLevel = technique.level().practice;
		ModConfig cfg = ModConfig.get();
		ModConfig.mark(cfg.readTechniques, technique.id());
		cfg.save();
		this.hub.pageChanged();
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		if (requested != null) {
			Technique technique = Techniques.byId(requested);
			requested = null;
			if (technique != null) {
				this.open(technique);
			}
		}
		Technique technique = this.selected;
		return technique != null ? this.detail(ui, g, area, technique) : this.library(ui, g, area);
	}

	// ------------------------------------------------------------------ library

	private float library(Ui ui, Gfx g, Rect area) {
		ModConfig cfg = ModConfig.get();
		Rect filter = new Rect(area.x(), area.y(), Math.min(g.dpf(440), area.w() * 0.62F), g.dpf(38));
		cfg.techniqueLevel = ui.segmented("tech:filter", filter, FILTERS, cfg.techniqueLevel);

		// reading progress on the right
		int read = 0;
		for (Technique t : Techniques.ALL) {
			if (cfg.readTechniques.contains(t.id())) {
				read++;
			}
		}
		float pw = Math.min(g.dpf(220), area.right() - filter.right() - g.dpf(24));
		if (pw > g.dpf(120)) {
			float px = area.right() - pw;
			g.textRight(read + " von " + Techniques.ALL.size() + " gelesen", Fonts.SMALL_B, area.right(), filter.y() + g.dpf(10), Theme.TEXT_2);
			ui.progress(new Rect(px, filter.y() + g.dpf(24), pw, g.dpf(6)), read / (float) Techniques.ALL.size(), Theme.VIOLET, Theme.CYAN);
		}

		float y = filter.bottom() + g.dpf(22);
		for (Level level : Level.values()) {
			if (cfg.techniqueLevel != 0 && cfg.techniqueLevel != level.ordinal() + 1) {
				continue;
			}
			List<Technique> list = Techniques.of(level);
			// section header
			g.circle(area.x() + g.dpf(5), y + g.dpf(8), g.dpf(10), level.color);
			g.text(level.label, Fonts.H3, area.x() + g.dpf(20), y + g.dpf(8), Theme.TEXT);
			float lw = g.width(level.label, Fonts.H3);
			g.text(list.size() + " Techniken  \u00b7  " + levelLine(level), Fonts.SMALL, area.x() + g.dpf(32) + lw, y + g.dpf(9), Theme.TEXT_3);
			y += g.dpf(28);
			float gap = g.dpf(14);
			int columns = area.w() > g.dpf(900) ? 3 : 2;
			float cw = (area.w() - gap * (columns - 1)) / columns;
			for (int i = 0; i < list.size(); i++) {
				int col = i % columns;
				int row = i / columns;
				Rect card = new Rect(area.x() + col * (cw + gap), y + row * (g.dpf(CARD_H) + gap), cw, g.dpf(CARD_H));
				this.card(ui, g, card, list.get(i), cfg.readTechniques.contains(list.get(i).id()));
			}
			int rows = (list.size() + columns - 1) / columns;
			y += rows * g.dpf(CARD_H) + (rows - 1) * gap + g.dpf(26);
		}
		return y - g.dpf(26) - area.y();
	}

	private static String levelLine(Level level) {
		return switch (level) {
			case BEGINNER -> "die Basics, die jeder können muss";
			case ADVANCED -> "damit gewinnst du die meisten Kämpfe";
			case PRO -> "Spezialtechniken der Tierlist-Spieler";
		};
	}

	private void card(Ui ui, Gfx g, Rect r, Technique technique, boolean read) {
		boolean[] click = new boolean[1];
		float hover = ui.card("tech:card:" + technique.id(), r, click);
		if (click[0]) {
			this.open(technique);
		}
		int color = technique.level().color;
		float radius = g.dpf(14);
		Rect moved = r.offset(0, -g.dpf(2) * hover);
		if (hover > 0.01F) {
			g.shadow(moved, 1, Theme.withAlpha(color, Math.round(40 * hover)));
		}
		g.round(moved, radius, Theme.mix(Theme.CARD, Theme.CARD_HOVER, hover));
		g.border(moved, radius, Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(color, 110), hover));

		Rect tile = new Rect(moved.x() + g.dpf(16), moved.y() + g.dpf(16), g.dpf(44), g.dpf(44));
		g.round(tile, g.dpf(12), Theme.withAlpha(color, Math.round(26 + 18 * hover)));
		float is = g.dpf(26);
		g.item(technique.icon(), tile.cx() - is / 2.0F, tile.cy() - is / 2.0F, is, technique.level().color);

		float tx = tile.right() + g.dpf(14);
		float right = moved.right() - g.dpf(16);
		if (read) {
			g.icon("check", right - g.dpf(14), moved.y() + g.dpf(19), g.dp(14), Theme.SUCCESS);
		}
		g.text(g.ellipsize(technique.title(), Fonts.H3, right - tx - g.dpf(22)), Fonts.H3, tx, moved.y() + g.dpf(26), Theme.TEXT);
		List<String> lines = clamp(g, technique.summary(), Fonts.SMALL, right - tx, 2);
		for (int i = 0; i < lines.size(); i++) {
			g.text(lines.get(i), Fonts.SMALL, tx, moved.y() + g.dpf(47) + i * g.dpf(16), Theme.TEXT_2);
		}
		// footer: the drill and how many videos
		float fy = moved.bottom() - g.dpf(19);
		Practice practice = technique.practice();
		if (practice != null) {
			g.icon(practice.icon, tx, fy - g.dpf(7), g.dp(14), Theme.withAlpha(color, 220));
			g.text(g.ellipsize(practice.label.replace(" starten", ""), Fonts.SMALL_B, right - tx - g.dpf(100)), Fonts.SMALL_B, tx + g.dpf(20), fy, Theme.TEXT_3);
		}
		int videos = technique.videos().size();
		if (videos > 0) {
			String label = videos == 1 ? "1 Video" : videos + " Videos";
			g.textRight(label, Fonts.SMALL_B, right, fy, Theme.TEXT_3);
			g.icon("play", right - g.width(label, Fonts.SMALL_B) - g.dpf(18), fy - g.dpf(6), g.dp(12), Theme.TEXT_3);
		}
	}

	/** Wrapped lines, at most {@code max}; the last one ends with an ellipsis when text was cut. */
	static List<String> clamp(Gfx g, String text, Fonts.Style style, float width, int max) {
		List<String> lines = new ArrayList<>(g.wrap(text, style, width));
		if (lines.size() > max) {
			List<String> cut = new ArrayList<>(lines.subList(0, max));
			cut.set(max - 1, g.ellipsize(cut.get(max - 1) + " \u2026", style, width));
			if (!cut.get(max - 1).endsWith("\u2026")) {
				cut.set(max - 1, g.ellipsize(cut.get(max - 1), style, width - g.width(" \u2026", style)) + " \u2026");
			}
			return cut;
		}
		return lines;
	}

	// ------------------------------------------------------------------ one technique

	private float detail(Ui ui, Gfx g, Rect area, Technique technique) {
		int color = technique.level().color;
		float gap = g.dpf(16);

		// hero: icon, level and the idea in one or two sentences
		float textW = area.w() - g.dpf(44) - g.dpf(96);
		float heroH = Math.max(g.dpf(118), g.dpf(60) + g.paragraphHeight(technique.summary(), Fonts.BODY, textW, g.dpf(21)) + g.dpf(24));
		Rect hero = new Rect(area.x(), area.y(), area.w(), heroH);
		g.round(hero, g.dpf(16), Theme.CARD);
		ui.pushClip(hero.inset(g.dpf(1)));
		g.glow(hero.x() + g.dpf(60), hero.cy(), g.dpf(220), g.dpf(140), Theme.withAlpha(color, 30));
		ui.popClip();
		g.border(hero, g.dpf(16), Theme.withAlpha(color, 60));
		Rect tile = new Rect(hero.x() + g.dpf(22), hero.y() + g.dpf(22), g.dpf(74), g.dpf(74));
		g.round(tile, g.dpf(18), Theme.withAlpha(color, 34));
		g.border(tile, g.dpf(18), Theme.withAlpha(color, 90));
		float is = g.dpf(44);
		g.item(technique.icon(), tile.cx() - is / 2.0F, tile.cy() - is / 2.0F, is, technique.level().color);
		float tx = tile.right() + g.dpf(22);
		float cx = tx;
		cx += ui.chip(cx, hero.y() + g.dpf(34), technique.level().label.toUpperCase(), color, false) + g.dpf(8);
		if (!technique.videos().isEmpty()) {
			ui.chip(cx, hero.y() + g.dpf(34), technique.videos().size() == 1 ? "1 VIDEO" : technique.videos().size() + " VIDEOS", Theme.TEXT_3, false);
		}
		g.paragraph(technique.summary(), Fonts.BODY, tx, hero.y() + g.dpf(54), textW, g.dpf(21), Theme.TEXT);
		float y = hero.bottom() + gap;

		// steps (left) and mistakes + drill (right)
		float leftW = Math.round((area.w() - gap) * 0.58F);
		float rightW = area.w() - leftW - gap;
		float stepsH = this.stepsHeight(g, technique, leftW);
		float mistakesH = this.mistakesHeight(g, technique, rightW);
		float practiceH = technique.practice() != null ? g.dpf(206) : 0.0F;
		float rightH = mistakesH + (practiceH > 0 ? gap + practiceH : 0.0F);
		float rowH = Math.max(stepsH, rightH);
		this.steps(g, new Rect(area.x(), y, leftW, rowH), technique);
		float ry = y;
		Rect mistakes = new Rect(area.x() + leftW + gap, ry, rightW, practiceH > 0 ? mistakesH : rowH);
		this.mistakes(g, mistakes, technique);
		if (technique.practice() != null) {
			this.practice(ui, g, new Rect(mistakes.x(), mistakes.bottom() + gap, rightW, rowH - mistakesH - gap), technique);
		}
		y += rowH + gap;

		// videos
		List<Videos.Video> videos = Videos.byIds(technique.videos());
		if (!videos.isEmpty()) {
			float listH = VideoRows.height(g, videos.size());
			Rect card = new Rect(area.x(), y, area.w(), g.dpf(50) + listH + g.dpf(20));
			Widgets.panel(g, card);
			float top = Widgets.title(g, card, "play", Theme.DANGER, "Videos dazu");
			VideoRows.list(ui, g, this.hub, "tech:video:" + technique.id(), card.x() + g.dpf(14), top, card.w() - g.dpf(28), videos);
			y = card.bottom();
		} else {
			y -= gap;
		}
		return y - area.y();
	}

	private float stepsHeight(Gfx g, Technique technique, float width) {
		float w = width - g.dpf(44) - g.dpf(40);
		float h = g.dpf(50);
		for (String step : technique.steps()) {
			h += Math.max(g.dpf(26), g.paragraphHeight(step, Fonts.BODY, w, g.dpf(20))) + g.dpf(14);
		}
		return h + g.dpf(8);
	}

	private void steps(Gfx g, Rect r, Technique technique) {
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "list", technique.level().color, "So geht's");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44) - g.dpf(40);
		int n = 1;
		for (String step : technique.steps()) {
			float d = g.dpf(26);
			g.circle(x + d / 2.0F, y + d / 2.0F, d, Theme.withAlpha(technique.level().color, 40));
			g.textCenter(String.valueOf(n++), Fonts.SMALL_B, x + d / 2.0F, y + d / 2.0F, Theme.mix(technique.level().color, 0xFFFFFFFF, 0.4F));
			float h = g.paragraph(step, Fonts.BODY, x + g.dpf(40), y + g.dpf(3), w, g.dpf(20), Theme.TEXT);
			y += Math.max(d, h) + g.dpf(14);
		}
	}

	private float mistakesHeight(Gfx g, Technique technique, float width) {
		float w = width - g.dpf(44) - g.dpf(26);
		float h = g.dpf(50);
		for (String mistake : technique.mistakes()) {
			h += g.paragraphHeight(mistake, Fonts.BODY, w, g.dpf(20)) + g.dpf(12);
		}
		return h + g.dpf(10);
	}

	private void mistakes(Gfx g, Rect r, Technique technique) {
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "x", Theme.DANGER, "Typische Fehler");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44) - g.dpf(26);
		for (String mistake : technique.mistakes()) {
			float d = g.dpf(18);
			g.circle(x + d / 2.0F, y + g.dpf(10), d, Theme.withAlpha(Theme.DANGER, 36));
			g.iconC("x", x + d / 2.0F, y + g.dpf(10), g.dp(11), 0xFFFCA5A5);
			y += g.paragraph(mistake, Fonts.BODY, x + g.dpf(26), y, w, g.dpf(20), Theme.TEXT_2) + g.dpf(12);
		}
	}

	private void practice(Ui ui, Gfx g, Rect r, Technique technique) {
		Practice practice = technique.practice();
		if (practice == null) {
			return;
		}
		int color = technique.level().color;
		g.round(r, g.dpf(16), Theme.CARD);
		ui.pushClip(r.inset(g.dpf(1)));
		g.glow(r.right() - g.dpf(40), r.y() + g.dpf(30), g.dpf(160), g.dpf(110), Theme.withAlpha(Theme.VIOLET, 30));
		ui.popClip();
		g.border(r, g.dpf(16), Theme.withAlpha(Theme.VIOLET, 70));
		float y = Widgets.title(g, r, "dumbbell", Theme.VIOLET, "Jetzt üben");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);
		g.icon(practice.icon, x, y + g.dpf(1), g.dp(16), color);
		g.text(g.ellipsize(practice.label.replace(" starten", ""), Fonts.BODY_B, w - g.dpf(24)), Fonts.BODY_B, x + g.dpf(24), y + g.dpf(9), Theme.TEXT);
		y += g.dpf(28);

		// level stepper
		Widgets.label(g, x, y + g.dpf(6), "Schwierigkeit");
		Rect row = new Rect(x, y + g.dpf(16), w, g.dpf(34));
		g.round(row, g.dpf(10), Theme.INPUT);
		g.border(row, g.dpf(10), Theme.BORDER_SOFT);
		Rect prev = new Rect(row.x() + g.dpf(3), row.y() + g.dpf(3), g.dpf(28), g.dpf(28));
		Rect next = new Rect(row.right() - g.dpf(31), row.y() + g.dpf(3), g.dpf(28), g.dpf(28));
		if (ui.iconButton("tech:lvl<", prev, "chev_left", Theme.TEXT_2, null) && this.practiceLevel.ordinal() > 0) {
			this.practiceLevel = Difficulty.byId(this.practiceLevel.ordinal() - 1);
		}
		if (ui.iconButton("tech:lvl>", next, "chev_right", Theme.TEXT_2, null) && this.practiceLevel.ordinal() < 5) {
			this.practiceLevel = Difficulty.byId(this.practiceLevel.ordinal() + 1);
		}
		g.circle(row.cx() - g.width(this.practiceLevel.label, Fonts.BODY_B) / 2.0F - g.dpf(10), row.cy(), g.dpf(8), this.practiceLevel.color);
		g.textCenter(this.practiceLevel.label, Fonts.BODY_B, row.cx() + g.dpf(4), row.cy(), Theme.TEXT);

		// start
		Minecraft mc = Minecraft.getInstance();
		boolean inWorld = mc.player != null && mc.level != null;
		boolean running = Sessions.running() || DrillState.active();
		boolean ok = practice.available() && !running;
		Rect start = new Rect(x, r.bottom() - g.dpf(20) - g.dpf(42), w, g.dpf(42));
		String label = !inWorld ? "Nur in einer Welt möglich" : practice.available() ? practice.label : "Braucht die Mod auf dem Server";
		if (ui.button("tech:start", start, label, "play", Ui.Kind.PRIMARY, ok)) {
			if (practice.start(this.practiceLevel)) {
				this.hub.closeMenu();
			} else {
				this.hub.toast("Das Training konnte nicht starten.", "x", Theme.DANGER);
			}
		}
		if (running) {
			g.textCenter("Es läuft schon ein Training (" + MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString() + " beendet es)",
				Fonts.SMALL, start.cx(), start.y() - g.dpf(12), Theme.WARN);
		} else if (inWorld && practice.server && !MaximTrainingClient.serverDrills()) {
			g.textCenter("Im Einzelspieler klappt es immer", Fonts.SMALL, start.cx(), start.y() - g.dpf(12), Theme.TEXT_3);
		}
	}
}
