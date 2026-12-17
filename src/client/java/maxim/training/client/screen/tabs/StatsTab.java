package maxim.training.client.screen.tabs;

import maxim.training.client.screen.Tab;
import maxim.training.core.Difficulty;
import maxim.training.client.config.Stats;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;

public class StatsTab extends Tab {
	public StatsTab() {
		super("stats", "Statistik", "chart");
	}

	@Override
	public String subtitle() {
		return "Rang, Rekorde und Verlauf";
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		g.text("Kommt gleich ...", Fonts.BODY, area.x(), area.y() + g.dpf(10), Theme.TEXT_2);
		return g.dpf(40);
	}

	/** One history row (also used on the start page). */
	public static void historyRow(Ui ui, Gfx g, Rect r, Stats.Entry e) {
		boolean hovered = ui.interact("hist:" + e.time, r);
		float h = ui.hoverAnim("hist:" + e.time, hovered);
		g.round(r, g.dpf(12), Theme.mix(Theme.CARD, Theme.CARD_HOVER, h));
		g.border(r, g.dpf(12), Theme.BORDER_SOFT);
		int color = e.success ? Theme.score(e.score) : Theme.DANGER;
		Rect score = new Rect(r.x() + g.dpf(12), r.cy() - g.dpf(15), g.dpf(44), g.dpf(30));
		g.round(score, g.dpf(9), Theme.withAlpha(color, 38));
		g.textCenter(String.valueOf(e.score), Fonts.BODY_B, score.cx(), score.cy(), Theme.mix(color, 0xFFFFFFFF, 0.3F));
		float tx = score.right() + g.dpf(14);
		Difficulty d = Difficulty.byId(e.difficulty);
		g.text(g.ellipsize(e.title, Fonts.BODY_B, r.w() * 0.45F), Fonts.BODY_B, tx, r.cy() - g.dpf(7), Theme.TEXT);
		g.text(d.label + (e.success ? "" : "  \u2022  nicht geschafft"), Fonts.SMALL, tx, r.cy() + g.dpf(10), Theme.TEXT_3);
		g.textRight(ago(e.time), Fonts.SMALL, r.right() - g.dpf(16), r.cy() + g.dpf(9), Theme.TEXT_3);
		g.textRight("+" + e.xp + " XP", Fonts.SMALL_B, r.right() - g.dpf(16), r.cy() - g.dpf(8), 0xFFA78BFA);
		if (hovered && !e.stats.isEmpty()) {
			StringBuilder sb = new StringBuilder();
			for (String s : e.stats) {
				if (sb.length() > 0) {
					sb.append("\n");
				}
				sb.append(s.replace("|", ": "));
			}
			ui.tooltip(sb.toString());
		}
	}

	/** "vor 5 Min.", "gestern", ... */
	public static String ago(long time) {
		long minutes = (System.currentTimeMillis() - time) / 60000L;
		if (minutes < 1) {
			return "gerade eben";
		}
		if (minutes < 60) {
			return "vor " + minutes + " Min.";
		}
		long hours = minutes / 60;
		if (hours < 24) {
			return "vor " + hours + " Std.";
		}
		long days = hours / 24;
		return days == 1 ? "gestern" : "vor " + days + " Tagen";
	}
}
