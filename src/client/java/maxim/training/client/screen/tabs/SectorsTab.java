package maxim.training.client.screen.tabs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Stats;
import maxim.training.client.data.Drills.Drill;
import maxim.training.client.data.ItemNames;
import maxim.training.client.data.SectorGuide;
import maxim.training.client.data.SectorGuide.Guide;
import maxim.training.client.data.SectorGuide.KitItem;
import maxim.training.client.data.Techniques;
import maxim.training.client.data.Techniques.Technique;
import maxim.training.client.data.Videos;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.VideoRows;
import maxim.training.client.screen.Widgets;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import maxim.training.core.Sector;
import maxim.training.entity.BotSkill;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Every game mode of the tier lists: an overview with the levels already beaten, and a page per mode with bot fights
 * (1v1 to 1v4), the kit, drills, tips, techniques and videos.
 */
public class SectorsTab extends Tab {
	private static final String[] COUNTS = {"1v1", "1v2", "1v3", "1v4"};
	private static final String[] BOT_LEVELS = {
		"Kaum Gegenwehr", "Strafed ein wenig", "W-Tap ab und zu",
		"W-Tap und Krits", "Fast perfekt", "Wie ein Profi"
	};
	private static final float CARD_H = 206.0F;
	private static final float ROW_H = 126.0F;
	private static @Nullable Sector requested;

	private @Nullable Sector selected;

	public SectorsTab() {
		super("sectors", "Sektoren", "swords");
	}

	/** Opens a game mode the next time the tab is shown. */
	public static void requestSector(Sector sector) {
		requested = sector;
	}

	/** The stats key of bot fights in a game mode (see {@code DrillState}). */
	public static String fightKey(Sector sector) {
		return "drill.fight." + sector.id;
	}

	@Override
	public String title() {
		return this.selected != null ? this.selected.label : "Sektoren";
	}

	@Override
	public String subtitle() {
		if (this.selected != null) {
			return "Bots, Kit, Drills, Tipps und Videos für diesen Modus";
		}
		return "Jeder Spielmodus der Tierlists mit eigenen Bots und Drills";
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
		return this.selected != null ? "sectors:" + this.selected.id : "sectors";
	}

	private void open(Sector sector) {
		this.selected = sector;
		ModConfig cfg = ModConfig.get();
		cfg.sector = sector.id;
		cfg.save();
		this.hub.pageChanged();
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		if (requested != null) {
			Sector sector = requested;
			requested = null;
			this.open(sector);
		}
		Sector sector = this.selected;
		return sector != null ? this.detail(ui, g, area, SectorGuide.of(sector)) : this.overview(ui, g, area);
	}

	// ------------------------------------------------------------------ overview

	private float overview(Ui ui, Gfx g, Rect area) {
		Stats stats = Stats.get();
		Sector[] sectors = Sector.all();
		// wide: five posters per row; otherwise two columns of compact rows
		boolean posters = area.w() >= g.dpf(860);
		int columns = posters ? 5 : 2;
		float gap = g.dpf(14);
		float cw = (area.w() - gap * (columns - 1)) / columns;
		float ch = g.dpf(posters ? CARD_H : ROW_H);
		int levels = 0;
		int played = 0;
		int won = 0;
		for (int i = 0; i < sectors.length; i++) {
			Stats.Progress progress = stats.progress(fightKey(sectors[i]));
			levels += progress.levels();
			played += progress.played;
			won += progress.won;
			Rect card = new Rect(area.x() + (i % columns) * (cw + gap), area.y() + (i / columns) * (ch + gap), cw, ch);
			this.sectorCard(ui, g, card, sectors[i], progress, posters);
		}
		int rows = (sectors.length + columns - 1) / columns;
		float y = area.y() + rows * ch + (rows - 1) * gap + g.dpf(18);

		// the whole tier list in one line
		int total = sectors.length * Difficulty.all().length;
		Rect strip = new Rect(area.x(), y, area.w(), g.dpf(58));
		Widgets.panel(g, strip);
		Rect badge = new Rect(strip.x() + g.dpf(14), strip.cy() - g.dpf(15), g.dpf(30), g.dpf(30));
		g.round(badge, g.dpf(9), Theme.withAlpha(Theme.GOLD, 36));
		g.iconC("trophy", badge.cx(), badge.cy(), g.dp(16), Theme.GOLD);
		float tx = badge.right() + g.dpf(14);
		String record = played > 0 ? won + (won == 1 ? " Sieg" : " Siege") + " in " + played + (played == 1 ? " Kampf" : " Kämpfen") : "";
		float recordW = record.isEmpty() ? 0.0F : g.width(record, Fonts.SMALL_B) + g.dpf(24);
		float textW = strip.right() - g.dpf(20) - recordW - tx;
		g.text(g.ellipsize(levels + " von " + total + " Stufen geschafft", Fonts.BODY_B, textW), Fonts.BODY_B, tx, strip.cy() - g.dpf(8), Theme.TEXT);
		g.text(g.ellipsize("Gewinn einen Kampf gegen Bots, dann zählt die Stufe. Egal ob 1v1 oder 1v4.", Fonts.SMALL, textW), Fonts.SMALL, tx,
			strip.cy() + g.dpf(10), Theme.TEXT_3);
		if (!record.isEmpty()) {
			g.textRight(record, Fonts.SMALL_B, strip.right() - g.dpf(20), strip.cy(), Theme.TEXT_2);
		}
		return strip.bottom() - area.y();
	}

	private void sectorCard(Ui ui, Gfx g, Rect r, Sector sector, Stats.Progress progress, boolean poster) {
		boolean[] click = new boolean[1];
		float hover = ui.card("sector:card:" + sector.id, r, click);
		if (click[0]) {
			this.open(sector);
		}
		int color = sector.color;
		float radius = g.dpf(16);
		Rect m = r.offset(0, -g.dpf(3) * hover);
		if (hover > 0.01F) {
			g.shadow(m, 1, Theme.withAlpha(color, Math.round(46 * hover)));
		}
		g.round(m, radius, Theme.mix(Theme.CARD, Theme.CARD_HOVER, hover));
		ui.pushClip(m.inset(g.dpf(1)));
		g.glow(m.x() + g.dpf(46), m.y() + g.dpf(44), g.dpf(130), g.dpf(96), Theme.withAlpha(color, Math.round(24 + 24 * hover)));
		ui.popClip();
		g.border(m, radius, Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(color, 140), hover));

		Rect tile = new Rect(m.x() + g.dpf(18), m.y() + g.dpf(18), g.dpf(54), g.dpf(54));
		g.round(tile, g.dpf(15), Theme.withAlpha(color, Math.round(30 + 20 * hover)));
		g.border(tile, g.dpf(15), Theme.withAlpha(color, 80));
		float is = g.dpf(34);
		g.item(sector.icon, tile.cx() - is / 2.0F, tile.cy() - is / 2.0F, is, color);
		g.iconC("chev_right", m.right() - g.dpf(24), poster ? tile.cy() : m.y() + g.dpf(32), g.dp(14),
			Theme.withAlpha(Theme.TEXT_3, Math.round(90 + 165 * hover)));

		// name and description: below the tile on posters, next to it in rows
		float x = poster ? tile.x() : tile.right() + g.dpf(16);
		float w = m.right() - g.dpf(poster ? 18 : 44) - x;
		float titleY = poster ? tile.bottom() + g.dpf(22) : m.y() + g.dpf(32);
		g.text(g.ellipsize(sector.label, Fonts.H2, w), Fonts.H2, x, titleY, Theme.TEXT);
		List<String> lines = TechniquesTab.clamp(g, sector.description, Fonts.SMALL, w, poster ? 3 : 2);
		for (int i = 0; i < lines.size(); i++) {
			g.text(lines.get(i), Fonts.SMALL, x, titleY + g.dpf(24) + i * g.dpf(16), Theme.TEXT_2);
		}

		// footer: one dot per level, filled once it was beaten
		float fy = m.bottom() - g.dpf(poster ? 22 : 20);
		float dot = g.dpf(9);
		float step = g.dpf(14);
		for (Difficulty d : Difficulty.all()) {
			boolean beaten = progress.beaten(d.ordinal());
			g.circle(x + dot / 2.0F + d.ordinal() * step, fy, dot, beaten ? d.color : Theme.withAlpha(0xFFFFFF, 24));
		}
		String status = progress.played == 0 ? "Neu" : progress.levels() + "/6";
		g.textRight(status, Fonts.SMALL_B, m.right() - g.dpf(18), fy, progress.levels() > 0 ? Theme.TEXT_2 : Theme.TEXT_3);
	}

	// ------------------------------------------------------------------ one game mode

	private float detail(Ui ui, Gfx g, Rect area, Guide guide) {
		float gap = g.dpf(16);
		float y = this.hero(ui, g, area, guide) + gap;

		// bot fight (left) next to the record and the kit (right)
		float leftW = Math.round((area.w() - gap) * 0.58F);
		float rightW = area.w() - leftW - gap;
		float fightH = this.fightHeight(g);
		float recordH = g.dpf(210);
		float kitH = this.kitPanelHeight(g, rightW);
		float rowH = Math.max(fightH, recordH + gap + kitH);
		this.fight(ui, g, new Rect(area.x(), y, leftW, rowH), guide.sector());
		Rect record = new Rect(area.x() + leftW + gap, y, rightW, recordH);
		this.record(g, record, guide.sector());
		this.kitPanel(ui, g, new Rect(record.x(), record.bottom() + gap, rightW, rowH - recordH - gap), guide.sector());
		y += rowH + gap;

		// drills
		y += this.drills(ui, g, new Rect(area.x(), y, area.w(), 0), guide) + gap;

		// tips, then the techniques the mode needs
		float tipsH = this.tipsHeight(g, guide, area.w());
		this.tips(g, new Rect(area.x(), y, area.w(), tipsH), guide);
		y += tipsH + gap;
		List<Technique> techniques = new ArrayList<>();
		for (String id : guide.techniques()) {
			Technique technique = Techniques.byId(id);
			if (technique != null) {
				techniques.add(technique);
			}
		}
		if (!techniques.isEmpty()) {
			y += this.techniques(ui, g, new Rect(area.x(), y, area.w(), 0), techniques) + gap;
		}

		// videos
		List<Videos.Video> videos = Videos.of(Videos.Topic.of(guide.sector()));
		if (!videos.isEmpty()) {
			float listH = VideoRows.height(g, videos.size());
			Rect card = new Rect(area.x(), y, area.w(), g.dpf(50) + listH + g.dpf(20));
			Widgets.panel(g, card);
			float top = Widgets.title(g, card, "play", Theme.DANGER, "Videos zu " + guide.sector().label);
			VideoRows.list(ui, g, this.hub, "sector:video:" + guide.sector().id, card.x() + g.dpf(14), top, card.w() - g.dpf(28), videos);
			y = card.bottom();
		} else {
			y -= gap;
		}
		return y - area.y();
	}

	// ------------------------------------------------------------------ hero with the kit

	private static final float SLOT = 32.0F;
	private static final float SLOT_GAP = 4.0F;

	private static float kitWidth(Gfx g) {
		return 9 * g.dpf(SLOT) + 8 * g.dpf(SLOT_GAP) + g.dpf(14) + g.dpf(SLOT);
	}

	/** Draws the hero card; returns its bottom. */
	private float hero(Ui ui, Gfx g, Rect area, Guide guide) {
		Sector sector = guide.sector();
		int color = sector.color;
		float kitW = kitWidth(g);
		boolean kitRight = area.w() - kitW >= g.dpf(500);
		float tileSize = g.dpf(84);
		float tx = area.x() + g.dpf(22) + tileSize + g.dpf(22);
		float textRight = kitRight ? area.right() - g.dpf(22) - kitW - g.dpf(28) : area.right() - g.dpf(22);
		float textW = textRight - tx;
		float aboutH = g.paragraphHeight(guide.about(), Fonts.BODY, textW, g.dpf(21));
		float kitH = g.dpf(96);
		float textH = g.dpf(54) + aboutH + g.dpf(22);
		float heroH = Math.max(g.dpf(150), kitRight ? Math.max(textH, kitH + g.dpf(44)) : textH + kitH + g.dpf(10));
		Rect hero = new Rect(area.x(), area.y(), area.w(), heroH);
		g.round(hero, g.dpf(16), Theme.CARD);
		ui.pushClip(hero.inset(g.dpf(1)));
		g.glow(hero.x() + g.dpf(70), hero.y() + g.dpf(70), g.dpf(260), g.dpf(160), Theme.withAlpha(color, 34));
		ui.popClip();
		g.border(hero, g.dpf(16), Theme.withAlpha(color, 64));

		Rect tile = new Rect(hero.x() + g.dpf(22), hero.y() + g.dpf(22), tileSize, tileSize);
		g.round(tile, g.dpf(20), Theme.withAlpha(color, 36));
		g.border(tile, g.dpf(20), Theme.withAlpha(color, 96));
		float is = g.dpf(52);
		g.item(sector.icon, tile.cx() - is / 2.0F, tile.cy() - is / 2.0F, is, color);

		// what the mode uses
		float cx = tx;
		float cy = hero.y() + g.dpf(34);
		for (String feature : features(sector)) {
			cx += ui.chip(cx, cy, feature, color, false) + g.dpf(8);
		}
		g.paragraph(guide.about(), Fonts.BODY, tx, hero.y() + g.dpf(54), textW, g.dpf(21), Theme.TEXT);

		float kitX = kitRight ? hero.right() - g.dpf(22) - kitW : tx;
		float kitY = kitRight ? hero.cy() - kitH / 2.0F : hero.y() + textH;
		this.kit(ui, g, kitX, kitY, guide);
		return hero.bottom();
	}

	private static List<String> features(Sector sector) {
		List<String> out = new ArrayList<>();
		if (sector.usesShield()) {
			out.add("SCHILD");
		}
		if (sector.usesTotems()) {
			out.add("TOTEMS");
		}
		if (sector.usesPotions()) {
			out.add("TRÄNKE");
		}
		if (sector.usesGapples()) {
			out.add("GOLDÄPFEL");
		}
		if (out.isEmpty()) {
			out.add("NUR SCHWERT");
		}
		return out.size() > 3 ? out.subList(0, 3) : out;
	}

	/** The kit as a hotbar: nine slots, the second hand and the armor below. */
	private void kit(Ui ui, Gfx g, float x, float y, Guide guide) {
		float slot = g.dpf(SLOT);
		float slotGap = g.dpf(SLOT_GAP);
		Widgets.label(g, x, y + g.dpf(6), "Dein Kit");
		float offX = x + 9 * slot + 8 * slotGap + g.dpf(14);
		Widgets.label(g, offX, y + g.dpf(6), "2. Hand");
		float sy = y + g.dpf(18);
		List<KitItem> hotbar = guide.hotbar();
		for (int i = 0; i < 9; i++) {
			this.slot(ui, g, new Rect(x + i * (slot + slotGap), sy, slot, slot), i < hotbar.size() ? hotbar.get(i) : KitItem.EMPTY,
				"sector:kit:" + i, String.valueOf(i + 1));
		}
		this.slot(ui, g, new Rect(offX, sy, slot, slot), guide.offhand(), "sector:kit:off", null);
		g.icon("shield", x, sy + slot + g.dpf(22), g.dp(13), Theme.TEXT_3);
		g.text(guide.armor(), Fonts.SMALL, x + g.dpf(19), sy + slot + g.dpf(28), Theme.TEXT_3);
	}

	private void slot(Ui ui, Gfx g, Rect r, KitItem item, String id, @Nullable String number) {
		boolean hovered = !item.isEmpty() && ui.interact(id, r);
		float h = ui.hoverAnim(id, hovered);
		g.round(r, g.dpf(8), Theme.mix(Theme.INPUT, Theme.CARD_HOVER, h));
		g.border(r, g.dpf(8), Theme.mix(Theme.BORDER_SOFT, Theme.BORDER_STRONG, h));
		if (number != null) {
			g.textCenter(number, Fonts.TINY, r.cx(), r.bottom() + g.dpf(8), Theme.TEXT_4);
		}
		if (item.isEmpty()) {
			return;
		}
		float is = g.dpf(22);
		if (Gfx.itemsReady()) {
			ItemStack stack = item.stack();
			g.item(stack, r.cx() - is / 2.0F, r.cy() - is / 2.0F, is);
			if (hovered) {
				ui.tooltip(item.count() > 1 ? item.count() + "\u00d7 " + ItemNames.of(stack) : ItemNames.of(stack));
			}
		} else {
			g.item(item.item(), r.cx() - is / 2.0F, r.cy() - is / 2.0F, is, Theme.TEXT_2);
		}
		if (item.count() > 1) {
			g.textRight(String.valueOf(item.count()), Fonts.TINY, r.right() - g.dpf(3), r.bottom() - g.dpf(6), Theme.TEXT);
		}
	}

	// ------------------------------------------------------------------ bot fight

	private record BotStat(String label, String value, float t) {
	}

	/** What the bots of a level do, measured in the numbers of their skill table. */
	private static List<BotStat> botStats(Sector sector, Difficulty level) {
		BotSkill s = BotSkill.of(level);
		List<BotStat> out = new ArrayList<>();
		out.add(new BotStat("Reaktion", String.format(Locale.GERMANY, "%.2f s", s.reactionTicks() / 20.0F), (12 - s.reactionTicks()) / 11.0F));
		out.add(new BotStat("Strafen", percent(s.strafe()), s.strafe()));
		out.add(new BotStat("W-Tap", percent(s.wTapChance()), s.wTapChance()));
		out.add(new BotStat("Krits", percent(s.critChance()), s.critChance()));
		out.add(new BotStat("Jump-Reset", percent(s.jumpReset()), s.jumpReset()));
		if (sector.usesShield()) {
			out.add(new BotStat("Blocken", percent(s.blockChance()), s.blockChance()));
		} else {
			out.add(new BotStat("Reichweite", String.format(Locale.GERMANY, "%.2f Blöcke", s.reach()), (s.reach() - 2.3F) / 0.7F));
		}
		return out;
	}

	private static String percent(float v) {
		return Math.round(v * 100.0F) + " %";
	}

	private float fightHeight(Gfx g) {
		return g.dpf(50) + g.dpf(16) + g.dpf(36) + g.dpf(16) + g.dpf(16) + g.dpf(112) + g.dpf(18) + 3 * g.dpf(34) + g.dpf(12) + g.dpf(44) + g.dpf(22);
	}

	private void fight(Ui ui, Gfx g, Rect r, Sector sector) {
		ModConfig cfg = ModConfig.get();
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "swords", sector.color, "Gegen Bots kämpfen");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);

		Widgets.label(g, x, y + g.dpf(4), "Gegner");
		Rect counts = new Rect(x, y + g.dpf(16), w, g.dpf(36));
		cfg.fightCount = ui.segmented("sector:count", counts, COUNTS, Math.clamp(cfg.fightCount - 1, 0, 3)) + 1;
		y = counts.bottom() + g.dpf(16);

		Widgets.label(g, x, y + g.dpf(4), "Schwierigkeit der Bots");
		Rect levels = new Rect(x, y + g.dpf(16), w, g.dpf(112));
		cfg.fightDifficulty = Widgets.levelPicker(ui, g, "sector:level", levels, cfg.fightDifficulty, BOT_LEVELS);
		y = levels.bottom() + g.dpf(18);

		// what the bots of this level do
		Difficulty level = Difficulty.byId(cfg.fightDifficulty);
		List<BotStat> stats = botStats(sector, level);
		float colGap = g.dpf(22);
		float colW = (w - colGap) / 2.0F;
		for (int i = 0; i < stats.size(); i++) {
			BotStat stat = stats.get(i);
			float sx = x + (i % 2) * (colW + colGap);
			float sy = y + (i / 2) * g.dpf(34);
			g.text(stat.label(), Fonts.SMALL, sx, sy + g.dpf(6), Theme.TEXT_2);
			g.textRight(stat.value(), Fonts.SMALL_B, sx + colW, sy + g.dpf(6), Theme.TEXT);
			Rect bar = new Rect(sx, sy + g.dpf(17), colW, g.dpf(5));
			g.round(bar, bar.h() / 2.0F, Theme.withAlpha(0xFFFFFF, 18));
			float t = ui.anim("sector:bot:" + i, 1, Math.clamp(stat.t(), 0.0F, 1.0F), 10.0F);
			if (t > 0.01F) {
				g.round(bar.withW(Math.max(bar.h(), bar.w() * t)), bar.h() / 2.0F, level.color);
			}
		}

		String blocker = MaximTrainingClient.trainingBlocker(true);
		Rect start = new Rect(x, r.bottom() - g.dpf(22) - g.dpf(44), w, g.dpf(44));
		String label = blocker != null && !blocker.startsWith("Es läuft") ? blocker
			: "1 gegen " + cfg.fightCount + " starten  \u00b7  " + level.label;
		if (ui.button("sector:fight", start, label, "play", Ui.Kind.PRIMARY, blocker == null)) {
			cfg.save();
			if (MaximTrainingClient.startDrill("fight", level.ordinal(), cfg.fightCount, sector.id)) {
				this.hub.closeMenu();
			} else {
				this.hub.toast("Der Kampf konnte nicht starten.", "x", Theme.DANGER);
			}
		}
		if (blocker != null && blocker.startsWith("Es läuft")) {
			g.textCenter("Es läuft schon ein Training (" + MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString() + " beendet es)",
				Fonts.SMALL, start.cx(), start.y() - g.dpf(12), Theme.WARN);
		}
	}

	// ------------------------------------------------------------------ record and kit

	private void record(Gfx g, Rect r, Sector sector) {
		Stats.Progress progress = Stats.get().progress(fightKey(sector));
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "trophy", Theme.GOLD, "Deine Bilanz");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);

		// three numbers
		String rate = progress.played == 0 ? "\u2013" : Math.round(100.0F * progress.won / progress.played) + " %";
		String[] values = {String.valueOf(progress.won), String.valueOf(progress.played), rate};
		String[] labels = {"Siege", "Kämpfe", "Quote"};
		float cw = w / 3.0F;
		for (int i = 0; i < 3; i++) {
			float sx = x + i * cw;
			g.text(values[i], Fonts.STAT, sx, y + g.dpf(12), Theme.TEXT);
			Widgets.label(g, sx, y + g.dpf(36), labels[i]);
		}
		y += g.dpf(62);

		// the ladder of levels: beaten ones filled, the next one as a ring
		int next = -1;
		for (Difficulty d : Difficulty.all()) {
			if (!progress.beaten(d.ordinal())) {
				next = d.ordinal();
				break;
			}
		}
		float d = g.dpf(24);
		float step = (w - d) / 5.0F;
		float ly = y + d / 2.0F;
		g.rect(x + d / 2.0F, ly - g.dpf(1), w - d, Math.max(1, g.dpf(2)), Theme.withAlpha(0xFFFFFF, 20));
		for (Difficulty level : Difficulty.all()) {
			float lx = x + d / 2.0F + level.ordinal() * step;
			if (progress.beaten(level.ordinal())) {
				g.circle(lx, ly, d, level.color);
				g.iconC("check", lx, ly, g.dp(13), 0xFF0B0D14);
			} else if (level.ordinal() == next) {
				g.circle(lx, ly, d, Theme.CARD);
				g.ring(lx, ly, d, Math.max(1, g.dp(2)), level.color);
			} else {
				g.circle(lx, ly, d, Theme.INPUT);
				g.ring(lx, ly, d, Math.max(1, g.dp(1)), Theme.BORDER);
			}
		}
		y += d + g.dpf(20);
		String goal;
		int goalColor;
		if (next < 0) {
			goal = "Alle Stufen geschafft. Du bist eine Legende!";
			goalColor = Difficulty.LEGEND.color;
		} else {
			Difficulty target = Difficulty.byId(next);
			goal = "Nächstes Ziel: " + target.label + " besiegen";
			goalColor = target.color;
		}
		g.text(g.ellipsize(goal, Fonts.BODY_B, w), Fonts.BODY_B, x, y, Theme.mix(goalColor, 0xFFFFFFFF, 0.35F));
		int highest = progress.highest();
		String best = highest >= 0 ? "Höchster Sieg: " + Difficulty.byId(highest).label : "Noch kein Sieg in diesem Modus";
		g.text(g.ellipsize(best, Fonts.SMALL, w), Fonts.SMALL, x, y + g.dpf(20), Theme.TEXT_3);
	}

	private static final String KIT_TEXT = "Nur das Kit, ohne Gegner: zum freien Üben. Dein Inventar wird gesichert und beim Beenden zurückgegeben.";

	private float kitPanelHeight(Gfx g, float width) {
		return g.dpf(50) + g.paragraphHeight(KIT_TEXT, Fonts.SMALL, width - g.dpf(44), g.dpf(17)) + g.dpf(16) + g.dpf(40) + g.dpf(22);
	}

	private void kitPanel(Ui ui, Gfx g, Rect r, Sector sector) {
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "layers", sector.color, "Nur das Kit");
		float x = r.x() + g.dpf(22);
		float w = r.w() - g.dpf(44);
		g.paragraph(KIT_TEXT, Fonts.SMALL, x, y, w, g.dpf(17), Theme.TEXT_2);
		String blocker = MaximTrainingClient.trainingBlocker(true);
		Rect button = new Rect(x, r.bottom() - g.dpf(22) - g.dpf(40), w, g.dpf(40));
		String label = blocker != null && !blocker.startsWith("Es läuft") ? blocker : sector.label + "-Kit holen";
		if (ui.button("sector:kit", button, label, "layers", Ui.Kind.SECONDARY, blocker == null)) {
			if (MaximTrainingClient.startDrill("kit", 0, 1, sector.id)) {
				this.hub.closeMenu();
			} else {
				this.hub.toast("Das Kit konnte nicht geladen werden.", "x", Theme.DANGER);
			}
		}
	}

	// ------------------------------------------------------------------ drills

	/** Draws the drills card; returns its height. */
	private float drills(Ui ui, Gfx g, Rect r, Guide guide) {
		ModConfig cfg = ModConfig.get();
		Sector sector = guide.sector();
		List<Drill> drills = guide.drills();
		float cardH = g.dpf(158);
		float gap = g.dpf(12);
		boolean serverMissing = false;
		boolean outside = false;
		for (Drill drill : drills) {
			String blocker = MaximTrainingClient.trainingBlocker(drill.practice().server);
			outside |= blocker != null && blocker.startsWith("Nur");
			serverMissing |= blocker != null && blocker.startsWith("Braucht");
		}
		String note = outside ? "Die Drills starten nur in einer Welt. Im Einzelspieler klappt alles."
			: serverMissing ? "Drills mit Arena brauchen die Mod auf dem Server. Im Einzelspieler klappt alles." : null;
		float h = g.dpf(50) + cardH + g.dpf(22) + (note != null ? g.dpf(48) : 0.0F);
		Rect card = new Rect(r.x(), r.y(), r.w(), h);
		Widgets.panel(g, card);
		Widgets.title(g, card, "dumbbell", Theme.VIOLET, "Drills für " + sector.label);

		// one level for all drills, on the right of the title
		Difficulty level = Difficulty.byId(cfg.drillDifficulty);
		Rect stepper = new Rect(card.right() - g.dpf(22) - g.dpf(190), card.y() + g.dpf(10), g.dpf(190), g.dpf(32));
		g.round(stepper, g.dpf(10), Theme.INPUT);
		g.border(stepper, g.dpf(10), Theme.BORDER_SOFT);
		Rect prev = new Rect(stepper.x() + g.dpf(2), stepper.y() + g.dpf(2), g.dpf(28), g.dpf(28));
		Rect next = new Rect(stepper.right() - g.dpf(30), stepper.y() + g.dpf(2), g.dpf(28), g.dpf(28));
		if (ui.iconButton("sector:dlvl<", prev, "chev_left", Theme.TEXT_2, null) && cfg.drillDifficulty > 0) {
			cfg.drillDifficulty--;
		}
		if (ui.iconButton("sector:dlvl>", next, "chev_right", Theme.TEXT_2, null) && cfg.drillDifficulty < 5) {
			cfg.drillDifficulty++;
		}
		level = Difficulty.byId(cfg.drillDifficulty);
		float lw = g.width(level.label, Fonts.SMALL_B);
		g.circle(stepper.cx() - lw / 2.0F - g.dpf(9), stepper.cy(), g.dpf(8), level.color);
		g.textCenter(level.label, Fonts.SMALL_B, stepper.cx() + g.dpf(4), stepper.cy(), Theme.TEXT);

		float x = card.x() + g.dpf(22);
		float w = card.w() - g.dpf(44);
		int n = drills.size();
		float cw = (w - gap * (n - 1)) / n;
		float cy = card.y() + g.dpf(50);
		for (int i = 0; i < n; i++) {
			this.drillCard(ui, g, new Rect(x + i * (cw + gap), cy, cw, cardH), sector, drills.get(i), level);
		}
		if (note != null) {
			Widgets.notice(g, new Rect(x, cy + cardH + g.dpf(14), w, g.dpf(36)), "info", Theme.SKY, note);
		}
		return h;
	}

	private void drillCard(Ui ui, Gfx g, Rect r, Sector sector, Drill drill, Difficulty level) {
		g.round(r, g.dpf(14), Theme.INPUT);
		g.border(r, g.dpf(14), Theme.BORDER_SOFT);
		float x = r.x() + g.dpf(16);
		float w = r.w() - g.dpf(32);
		Rect tile = new Rect(x, r.y() + g.dpf(16), g.dpf(40), g.dpf(40));
		g.round(tile, g.dpf(11), Theme.withAlpha(sector.color, 34));
		g.iconC(drill.practice().icon, tile.cx(), tile.cy(), g.dp(20), sector.color);
		float tx = tile.right() + g.dpf(12);
		g.text(g.ellipsize(drill.title(), Fonts.BODY_B, r.right() - g.dpf(16) - tx), Fonts.BODY_B, tx, tile.y() + g.dpf(12), Theme.TEXT);
		String detail = drill.detail(level);
		if (detail.isEmpty()) {
			detail = drill.practice().server ? "Arena mit Bot" : "Läuft auch ohne Server";
		}
		g.text(g.ellipsize(detail, Fonts.SMALL, r.right() - g.dpf(16) - tx), Fonts.SMALL, tx, tile.y() + g.dpf(30), Theme.mix(level.color, 0xFFFFFFFF, 0.3F));
		List<String> lines = TechniquesTab.clamp(g, drill.text(), Fonts.SMALL, w, 2);
		for (int i = 0; i < lines.size(); i++) {
			g.text(lines.get(i), Fonts.SMALL, x, tile.bottom() + g.dpf(16) + i * g.dpf(16), Theme.TEXT_2);
		}

		// footer: personal best and the start button
		float bw = g.dpf(96);
		Rect button = new Rect(r.right() - g.dpf(14) - bw, r.bottom() - g.dpf(14) - g.dpf(32), bw, g.dpf(32));
		int best = drill.statsKey() != null ? Stats.get().best(drill.statsKey()) : -1;
		String bestText = best >= 0 ? "Bestwert " + best : drill.statsKey() != null ? "Noch nicht gespielt" : "";
		if (!bestText.isEmpty()) {
			g.text(g.ellipsize(bestText, Fonts.SMALL_B, button.x() - x - g.dpf(8)), Fonts.SMALL_B, x, button.cy(), best >= 0 ? Theme.TEXT_2 : Theme.TEXT_4);
		}
		boolean ok = MaximTrainingClient.trainingBlocker(drill.practice().server) == null;
		if (ui.button("sector:drill:" + drill.practice().name(), button, "Starten", "play", Ui.Kind.SECONDARY, ok)) {
			ModConfig.get().save();
			if (drill.practice().start(level)) {
				this.hub.closeMenu();
			} else {
				this.hub.toast("Das Training konnte nicht starten.", "x", Theme.DANGER);
			}
		}
	}

	// ------------------------------------------------------------------ tips and techniques

	/** Width of one tip column; the tips stand in two columns on wide pages. */
	private static float tipWidth(Gfx g, float width) {
		boolean two = width >= g.dpf(640);
		return two ? (width - g.dpf(44) - g.dpf(28)) / 2.0F : width - g.dpf(44);
	}

	private static float tipHeight(Gfx g, String tip, float column) {
		return Math.max(g.dpf(26), g.paragraphHeight(tip, Fonts.BODY, column - g.dpf(40), g.dpf(20)));
	}

	private float tipsHeight(Gfx g, Guide guide, float width) {
		float column = tipWidth(g, width);
		boolean two = column < width / 2.0F;
		List<String> tips = guide.tips();
		float h = g.dpf(50);
		for (int i = 0; i < tips.size(); i += two ? 2 : 1) {
			float row = tipHeight(g, tips.get(i), column);
			if (two && i + 1 < tips.size()) {
				row = Math.max(row, tipHeight(g, tips.get(i + 1), column));
			}
			h += row + g.dpf(14);
		}
		return h + g.dpf(8);
	}

	private void tips(Gfx g, Rect r, Guide guide) {
		int color = guide.sector().color;
		Widgets.panel(g, r);
		float y = Widgets.title(g, r, "bulb", Theme.GOLD, "Tipps der Profis");
		float column = tipWidth(g, r.w());
		boolean two = column < r.w() / 2.0F;
		List<String> tips = guide.tips();
		float d = g.dpf(26);
		for (int i = 0; i < tips.size(); i += two ? 2 : 1) {
			float row = 0.0F;
			for (int k = 0; k < (two ? 2 : 1) && i + k < tips.size(); k++) {
				float x = r.x() + g.dpf(22) + k * (column + g.dpf(28));
				g.circle(x + d / 2.0F, y + d / 2.0F, d, Theme.withAlpha(color, 40));
				g.textCenter(String.valueOf(i + k + 1), Fonts.SMALL_B, x + d / 2.0F, y + d / 2.0F, Theme.mix(color, 0xFFFFFFFF, 0.4F));
				float h = g.paragraph(tips.get(i + k), Fonts.BODY, x + g.dpf(40), y + g.dpf(3), column - g.dpf(40), g.dpf(20), Theme.TEXT);
				row = Math.max(row, Math.max(d, h));
			}
			y += row + g.dpf(14);
		}
	}

	/** The techniques as a grid of small cards that open the technique; returns the height. */
	private float techniques(Ui ui, Gfx g, Rect r, List<Technique> techniques) {
		int columns = r.w() >= g.dpf(760) ? 4 : 2;
		float gap = g.dpf(10);
		float cellH = g.dpf(50);
		int rows = (techniques.size() + columns - 1) / columns;
		float h = g.dpf(50) + rows * cellH + (rows - 1) * gap + g.dpf(20);
		Rect card = new Rect(r.x(), r.y(), r.w(), h);
		Widgets.panel(g, card);
		Widgets.title(g, card, "cap", Theme.VIOLET, "Techniken dafür");
		float x = card.x() + g.dpf(22);
		float cw = (card.w() - g.dpf(44) - gap * (columns - 1)) / columns;
		ModConfig cfg = ModConfig.get();
		for (int i = 0; i < techniques.size(); i++) {
			Technique technique = techniques.get(i);
			Rect cell = new Rect(x + (i % columns) * (cw + gap), card.y() + g.dpf(50) + (i / columns) * (cellH + gap), cw, cellH);
			boolean[] click = new boolean[1];
			float hover = ui.card("sector:tech:" + technique.id(), cell, click);
			if (click[0]) {
				TechniquesTab.requestTechnique(technique.id());
				this.hub.open("techniques");
			}
			g.round(cell, g.dpf(12), Theme.mix(Theme.INPUT, Theme.CARD_HOVER, hover));
			g.border(cell, g.dpf(12), Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(technique.level().color, 120), hover));
			float is = g.dpf(22);
			g.item(technique.icon(), cell.x() + g.dpf(12), cell.cy() - is / 2.0F, is, technique.level().color);
			float tx = cell.x() + g.dpf(44);
			boolean read = cfg.readTechniques.contains(technique.id());
			float tw = cell.right() - g.dpf(read ? 30 : 12) - tx;
			g.text(g.ellipsize(technique.title(), Fonts.BODY_B, tw), Fonts.BODY_B, tx, cell.cy() - g.dpf(8), Theme.TEXT);
			g.text(g.ellipsize(technique.level().label, Fonts.SMALL, tw), Fonts.SMALL, tx, cell.cy() + g.dpf(9),
				Theme.withAlpha(technique.level().color, 230));
			if (read) {
				g.iconC("check", cell.right() - g.dpf(17), cell.cy(), g.dp(13), Theme.SUCCESS);
			}
		}
		return h;
	}
}
