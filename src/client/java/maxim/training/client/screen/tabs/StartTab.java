package maxim.training.client.screen.tabs;

import java.time.LocalTime;
import java.util.List;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.config.Rank;
import maxim.training.client.config.Stats;
import maxim.training.client.data.DailyPlan;
import maxim.training.client.data.Tips;
import maxim.training.client.screen.Tab;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;

/** "Hallo Maxim": greeting, rank, today's plan and quick starts. */
public class StartTab extends Tab {
	public StartTab() {
		super("start", "Start", "home");
	}

	@Override
	public String title() {
		return "Übersicht";
	}

	@Override
	public String subtitle() {
		return "Dein persönliches PvP-Trainingslager";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		float y = area.y();
		float w = area.w();
		float gap = g.dpf(16);

		// --- hero
		Rect hero = new Rect(area.x(), y, w, g.dpf(214));
		this.hero(ui, g, hero);
		y = hero.bottom() + gap;

		// --- stat cards
		Rect[] cards = new Rect(area.x(), y, w, g.dpf(92)).columns(4, gap);
		Stats stats = Stats.get();
		Rank rank = stats.rank();
		this.statCard(ui, g, cards[0], "RANG", rank.label, rank.icon, rank.color, rank.progress(stats.xp),
			rank.isMax() ? "Maximum erreicht" : (rank.next().minXp - stats.xp) + " XP bis " + rank.next().label);
		int streak = stats.streak();
		this.statCard(ui, g, cards[1], "SERIE", streak + (streak == 1 ? " Tag" : " Tage"), "flame", 0xFFFB923C, -1,
			streak == 0 ? "Starte heute deine Serie" : "Jeden Tag trainieren!");
		this.statCard(ui, g, cards[2], "TRAININGS", String.valueOf(stats.sessions), "dumbbell", Theme.CYAN, -1, "abgeschlossene Einheiten");
		long minutes = stats.trainingSeconds / 60;
		String time = minutes >= 60 ? (minutes / 60) + " h " + (minutes % 60) + " min" : minutes + " min";
		this.statCard(ui, g, cards[3], "TRAININGSZEIT", time, "timer", Theme.SUCCESS, -1, "insgesamt trainiert");
		y = cards[0].bottom() + gap;

		// --- plan + tip
		float planW = (w - gap) * 0.6F;
		Rect plan = new Rect(area.x(), y, planW, g.dpf(244));
		Rect tip = new Rect(plan.right() + gap, y, w - planW - gap, g.dpf(244));
		this.plan(ui, g, plan);
		this.tip(ui, g, tip);
		y = plan.bottom() + gap;

		// --- quick start
		g.text("Schnellstart", Fonts.H3, area.x(), y + g.dpf(10), Theme.TEXT);
		y += g.dpf(28);
		Rect[] tiles = new Rect(area.x(), y, w, g.dpf(112)).columns(4, gap);
		this.tile(ui, g, tiles[0], "aim", "Aim-Lab", "Sens-Finder, Gridshot, Tracking", "crosshair", Theme.VIOLET);
		this.tile(ui, g, tiles[1], "hotbar", "Hotbar", "Slots blind treffen", "keyboard", Theme.WARN);
		this.tile(ui, g, tiles[2], "sectors", "Bot-Kampf", "1v1 bis 1v4 in jedem Modus", "swords", Theme.DANGER);
		this.tile(ui, g, tiles[3], "drills", "Movement", "Parkour, MLG, Bogen", "move", Theme.SUCCESS);
		y = tiles[0].bottom() + gap;

		// --- recent results
		List<Stats.Entry> recent = stats.history.subList(0, Math.min(4, stats.history.size()));
		if (!recent.isEmpty()) {
			g.text("Letzte Trainings", Fonts.H3, area.x(), y + g.dpf(10), Theme.TEXT);
			y += g.dpf(28);
			for (Stats.Entry e : recent) {
				Rect row = new Rect(area.x(), y, w, g.dpf(48));
				StatsTab.historyRow(ui, g, row, e);
				y += row.h() + g.dpf(8);
			}
		}
		return y - area.y();
	}

	private void hero(Ui ui, Gfx g, Rect r) {
		float radius = g.dpf(18);
		g.round(r, radius, 0xFF141833);
		ui.pushClip(r.inset(g.dpf(2)));
		g.glow(r.x() + r.w() * 0.25F, r.y() + r.h() * 0.2F, r.w() * 0.55F, r.h() * 1.1F, Theme.withAlpha(Theme.VIOLET, 70));
		g.glow(r.x() + r.w() * 0.78F, r.bottom(), r.w() * 0.45F, r.h() * 0.9F, Theme.withAlpha(Theme.CYAN, 45));
		g.glow(r.x() + r.w() * 0.55F, r.y(), r.w() * 0.3F, r.h() * 0.6F, Theme.withAlpha(Theme.INDIGO, 50));
		ui.popClip();
		g.border(r, radius, 0x24FFFFFF);
		// subtle top highlight
		g.rect(r.x() + radius, r.y() + 1, r.w() - radius * 2, 1, 0x14FFFFFF);

		ModConfig cfg = ModConfig.get();
		float x = r.x() + g.dpf(34);
		int streak = Stats.get().streak();
		String caption = greeting() + (streak > 1 ? "  \u2022  " + streak + " TAGE SERIE" : "");
		g.text(caption, Fonts.CAPTION, x, r.y() + g.dpf(40), 0xFFC4B5FD);
		float end = g.textTop("Hallo ", Fonts.DISPLAY, x, r.y() + g.dpf(58), Theme.TEXT);
		g.textTop(cfg.name, Fonts.DISPLAY, end, r.y() + g.dpf(58), 0xFFC4B5FD);
		g.text("Bereit, eine PvP-Legende zu werden? Heute wirst du besser als gestern.", Fonts.BODY, x, r.y() + g.dpf(118), Theme.TEXT_2);

		List<DailyPlan.Task> tasks = DailyPlan.today(MaximTrainingClient.serverDrills());
		DailyPlan.Task next = null;
		for (DailyPlan.Task task : tasks) {
			if (!task.done()) {
				next = task;
				break;
			}
		}
		Rect b1 = new Rect(x, r.bottom() - g.dpf(64), g.dpf(188), g.dpf(40));
		String label = next != null ? next.title() + " starten" : "Freies Training";
		if (ui.button("hero:start", b1, label, "play", Ui.Kind.PRIMARY)) {
			this.hub.open(next != null ? next.tab() : "aim");
		}
		Rect b2 = new Rect(b1.right() + g.dpf(10), b1.y(), g.dpf(150), b1.h());
		if (ui.button("hero:sens", b2, "Sens-Finder", "crosshair", Ui.Kind.SECONDARY)) {
			AimTab.requestMode("sens");
			this.hub.open("aim");
		}

		// player model on the right
		Minecraft mc = Minecraft.getInstance();
		Rect model = new Rect(r.right() - g.dpf(210), r.y() + g.dpf(8), g.dpf(180), r.h() - g.dpf(8));
		if (mc.player != null) {
			g.glow(model.cx(), model.bottom() - g.dpf(16), g.dpf(90), g.dpf(22), 0x50000000);
			int s = g.guiScale;
			int x0 = (int) Math.floor(model.x() / s);
			int y0 = (int) Math.floor(model.y() / s);
			int x1 = (int) Math.ceil(model.right() / s);
			int y1 = (int) Math.ceil(model.bottom() / s);
			float size = (model.h() / s) * 0.42F;
			EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g.g, x0, y0, x1, y1, size, 0.0625F, mc.player);
		} else {
			int logo = g.dp(132);
			g.glow(model.cx(), model.cy(), g.dpf(150), g.dpf(150), Theme.withAlpha(Theme.VIOLET, 70));
			g.logo(model.cx() - logo / 2.0F, model.cy() - logo / 2.0F, logo, 0xFFFFFFFF);
		}
	}

	private static String greeting() {
		int hour = LocalTime.now().getHour();
		if (hour >= 5 && hour < 11) {
			return "GUTEN MORGEN";
		}
		if (hour >= 11 && hour < 17) {
			return "SCHÖN, DASS DU DA BIST";
		}
		if (hour >= 17 && hour < 22) {
			return "GUTEN ABEND";
		}
		return "NACHTSCHICHT";
	}

	private void statCard(Ui ui, Gfx g, Rect r, String label, String value, String icon, int color, float progress, String hint) {
		boolean hovered = ui.interact("stat:" + label, r);
		float h = ui.hoverAnim("stat:" + label, hovered);
		g.round(r, g.dpf(14), Theme.mix(Theme.CARD, Theme.CARD_HOVER, h));
		g.border(r, g.dpf(14), Theme.BORDER_SOFT);
		float ic = g.dpf(34);
		Rect box = new Rect(r.x() + g.dpf(16), r.y() + g.dpf(16), ic, ic);
		g.round(box, g.dpf(10), Theme.withAlpha(color, 34));
		g.iconC(icon, box.cx(), box.cy(), g.dp(18), color);
		g.text(label, Fonts.TINY, box.right() + g.dpf(12), box.y() + g.dpf(8), Theme.TEXT_3);
		g.text(g.ellipsize(value, Fonts.H3, r.right() - box.right() - g.dpf(24)), Fonts.H3, box.right() + g.dpf(12), box.y() + g.dpf(25), Theme.TEXT);
		if (progress >= 0) {
			ui.progress(new Rect(r.x() + g.dpf(16), r.bottom() - g.dpf(22), r.w() - g.dpf(32), g.dpf(5)), progress, Theme.shade(color, 0.7F), color);
		} else {
			g.text(g.ellipsize(hint, Fonts.SMALL, r.w() - g.dpf(32)), Fonts.SMALL, r.x() + g.dpf(16), r.bottom() - g.dpf(20), Theme.TEXT_3);
		}
		if (hovered && progress >= 0) {
			ui.tooltip(hint);
		}
	}

	private void plan(Ui ui, Gfx g, Rect r) {
		g.round(r, g.dpf(16), Theme.CARD);
		g.border(r, g.dpf(16), Theme.BORDER_SOFT);
		float x = r.x() + g.dpf(22);
		g.icon("calendar", x, r.y() + g.dpf(22) - g.dpf(9), g.dp(18), 0xFFA78BFA);
		g.text("Dein Plan für heute", Fonts.H3, x + g.dpf(28), r.y() + g.dpf(22), Theme.TEXT);
		List<DailyPlan.Task> tasks = DailyPlan.today(MaximTrainingClient.serverDrills());
		int done = 0;
		for (DailyPlan.Task t : tasks) {
			if (t.done()) {
				done++;
			}
		}
		g.textRight(done + " / " + tasks.size(), Fonts.SMALL_B, r.right() - g.dpf(22), r.y() + g.dpf(22), done == tasks.size() ? Theme.SUCCESS : Theme.TEXT_3);
		float y = r.y() + g.dpf(48);
		for (DailyPlan.Task task : tasks) {
			Rect row = new Rect(r.x() + g.dpf(12), y, r.w() - g.dpf(24), g.dpf(58));
			boolean isDone = task.done();
			boolean[] click = new boolean[1];
			float h = ui.card("plan:" + task.prefix(), row, click);
			if (click[0]) {
				if (task.prefix().startsWith("aim.")) {
					AimTab.requestMode(task.prefix().substring(4));
				}
				this.hub.open(task.tab());
			}
			g.round(row, g.dpf(12), Theme.withAlpha(0xFFFFFF, Math.round(10 * h)));
			float cx = row.x() + g.dpf(22);
			if (isDone) {
				g.circle(cx, row.cy(), g.dpf(22), Theme.SUCCESS);
				g.iconC("check", cx, row.cy(), g.dp(14), 0xFF0B1A10);
			} else {
				g.ring(cx, row.cy(), g.dpf(22), 2, Theme.withAlpha(task.color(), 160));
			}
			g.icon(task.icon(), row.x() + g.dpf(44), row.cy() - g.dpf(9), g.dp(18), task.color());
			float tx = row.x() + g.dpf(72);
			g.text(task.title(), Fonts.BODY_B, tx, row.cy() - g.dpf(8), isDone ? Theme.TEXT_3 : Theme.TEXT);
			g.text(task.detail(), Fonts.SMALL, tx, row.cy() + g.dpf(10), Theme.TEXT_3);
			if (!isDone) {
				g.iconC("chev_right", row.right() - g.dpf(20), row.cy(), g.dp(16), Theme.mix(Theme.TEXT_4, Theme.TEXT, h));
			} else {
				g.textRight("Erledigt", Fonts.SMALL_B, row.right() - g.dpf(16), row.cy(), Theme.SUCCESS);
			}
			y += row.h() + g.dpf(4);
		}
	}

	private void tip(Ui ui, Gfx g, Rect r) {
		Tips.Tip tip = Tips.today();
		g.round(r, g.dpf(16), Theme.CARD);
		g.border(r, g.dpf(16), Theme.BORDER_SOFT);
		ui.pushClip(r.inset(g.dpf(2)));
		g.glow(r.right() - g.dpf(30), r.y() + g.dpf(20), g.dpf(140), g.dpf(110), Theme.withAlpha(Theme.GOLD, 26));
		ui.popClip();
		float x = r.x() + g.dpf(22);
		g.icon("bulb", x, r.y() + g.dpf(22) - g.dpf(9), g.dp(18), Theme.GOLD);
		g.text("Tipp des Tages", Fonts.H3, x + g.dpf(28), r.y() + g.dpf(22), Theme.TEXT);
		g.text(tip.title(), Fonts.BODY_B, x, r.y() + g.dpf(60), 0xFFFDE68A);
		g.paragraph(tip.text(), Fonts.BODY, x, r.y() + g.dpf(74), r.w() - g.dpf(44), g.dpf(20), Theme.TEXT_2);
		Rect link = new Rect(x - g.dpf(10), r.bottom() - g.dpf(48), g.dpf(150), g.dpf(34));
		boolean fps = tip.technique().equals("fps");
		if (ui.button("tip:more", link, fps ? "Zum FPS-Boost" : "Technik ansehen", "chev_right", Ui.Kind.GHOST)) {
			if (fps) {
				this.hub.open("fps");
			} else {
				TechniquesTab.requestTechnique(tip.technique());
				this.hub.open("techniques");
			}
		}
	}

	private void tile(Ui ui, Gfx g, Rect r, String tab, String title, String detail, String icon, int color) {
		boolean[] click = new boolean[1];
		float h = ui.card("tile:" + tab, r, click);
		if (click[0]) {
			this.hub.open(tab);
		}
		Rect moved = r.offset(0, -g.dpf(3) * h);
		if (h > 0.01F) {
			g.shadow(moved, 1, Theme.withAlpha(color, Math.round(50 * h)));
		}
		g.round(moved, g.dpf(14), Theme.mix(Theme.CARD, Theme.CARD_HOVER, h));
		g.border(moved, g.dpf(14), Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(color, 120), h));
		float ic = g.dpf(38);
		Rect box = new Rect(moved.x() + g.dpf(16), moved.y() + g.dpf(16), ic, ic);
		ui.roundGradientH(box, g.dpf(11), Theme.withAlpha(color, 60), Theme.withAlpha(color, 30));
		g.iconC(icon, box.cx(), box.cy(), g.dp(20), Theme.mix(color, 0xFFFFFFFF, 0.2F));
		g.iconC("chev_right", moved.right() - g.dpf(22), box.cy(), g.dp(16), Theme.mix(Theme.TEXT_4, color, h));
		g.text(title, Fonts.BODY_B, moved.x() + g.dpf(16), moved.bottom() - g.dpf(36), Theme.TEXT);
		g.text(g.ellipsize(detail, Fonts.SMALL, moved.w() - g.dpf(32)), Fonts.SMALL, moved.x() + g.dpf(16), moved.bottom() - g.dpf(17), Theme.TEXT_3);
	}
}
