package maxim.training.client.screen;

import maxim.training.client.config.Rank;
import maxim.training.client.config.Stats;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import maxim.training.core.Difficulty;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** The result card shown at the end of every training. */
public class ResultScreen extends UiScreen {
	private final TrainingResult result;

	public ResultScreen(TrainingResult result) {
		super(Component.literal(result.title()));
		this.result = result;
	}

	@Override
	protected void firstInit() {
		var sound = this.minecraft.getSoundManager();
		if (this.result.outcome().rankUp()) {
			sound.play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.6F));
		} else if (this.result.success()) {
			sound.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.PLAYER_LEVELUP), 1.4F, 0.5F));
		}
	}

	@Override
	protected float uiScale(Gfx g) {
		return Math.clamp(Math.min(g.width / 1280.0F, g.height / 760.0F) * 1.05F, 0.6F, 4.0F);
	}

	@Override
	protected void draw(Gfx g) {
		TrainingResult r = this.result;
		long now = this.ui.now;
		float open = Anim.easeOutCubic(Anim.progress(now, this.openedAt, 450));
		float w = g.dpf(600);
		int cols = r.stats().size() > 4 ? 3 : 2;
		int rows = (r.stats().size() + cols - 1) / cols;
		float statsH = rows == 0 ? 0 : rows * g.dpf(64) + (rows - 1) * g.dpf(10);
		float extraH = r.extra() != null ? r.extra().height(g, w - g.dpf(64)) + g.dpf(20) : 0;
		float h = g.dpf(318) + statsH + extraH;
		h = Math.min(h, g.height - g.dpf(24));
		Rect card = Rect.centered(g.width / 2.0F, g.height / 2.0F + g.dpf(20) * (1 - open), w, h);
		int accent = r.success() ? Theme.score(r.score()) : Theme.DANGER;

		g.shadow(card, 2, 0xC0000000);
		g.round(card, g.dpf(20), Theme.PANEL);
		this.ui.pushClip(card.inset(g.dpf(1)));
		g.glow(card.cx(), card.y() + g.dpf(40), g.dpf(320), g.dpf(170), Theme.withAlpha(accent, 46));
		this.ui.popClip();
		g.border(card, g.dpf(20), Theme.BORDER);

		// score ring
		float ringR = g.dpf(46);
		float rcx = card.x() + g.dpf(32) + ringR;
		float rcy = card.y() + g.dpf(34) + ringR;
		float count = Anim.easeOutCubic(Anim.progress(now, this.openedAt + 200, 1000));
		g.arc(rcx, rcy, ringR, g.dpf(5), r.score() / 100.0F * count, 0xFF222839, accent);
		g.textCenter(String.valueOf(Math.round(r.score() * count)), Fonts.STAT_BIG, rcx, rcy - g.dpf(4), Theme.TEXT);
		g.textCenter("PUNKTE", Fonts.TINY, rcx, rcy + g.dpf(19), Theme.TEXT_3);

		// title block
		float tx = rcx + ringR + g.dpf(28);
		float ty = card.y() + g.dpf(44);
		String badge = r.success() ? "GESCHAFFT" : "NICHT GESCHAFFT";
		float bw = this.ui.chip(tx, ty, badge, r.success() ? Theme.SUCCESS : Theme.DANGER, false);
		Difficulty diff = Difficulty.byId(r.difficulty());
		this.ui.chip(tx + bw + g.dpf(6), ty, diff.label.toUpperCase(), diff.color, false);
		g.text(g.ellipsize(r.title(), Fonts.H1, card.right() - tx - g.dpf(28)), Fonts.H1, tx, ty + g.dpf(32), Theme.TEXT);
		Stats.Outcome o = r.outcome();
		String line = "+" + o.xp() + " XP";
		if (o.newBest()) {
			line += "   \u2022   Neuer Rekord! (vorher " + o.previousBest() + ")";
		}
		g.text(line, Fonts.BODY_B, tx, ty + g.dpf(60), o.newBest() ? Theme.GOLD : 0xFFA78BFA);

		// rank progress
		Rank rank = o.rankAfter();
		Stats stats = Stats.get();
		float py = card.y() + g.dpf(162);
		Rect rankRow = new Rect(card.x() + g.dpf(32), py, w - g.dpf(64), g.dpf(52));
		g.round(rankRow, g.dpf(12), o.rankUp() ? Theme.withAlpha(rank.color, 30) : Theme.CARD);
		g.border(rankRow, g.dpf(12), o.rankUp() ? Theme.withAlpha(rank.color, 110) : Theme.BORDER_SOFT);
		int ic = g.dp(22);
		g.icon(rank.icon, rankRow.x() + g.dpf(16), rankRow.cy() - ic / 2.0F, ic, rank.color);
		String rankText = o.rankUp() ? "Rang-Aufstieg: " + rank.label + "!" : rank.label;
		g.text(rankText, Fonts.BODY_B, rankRow.x() + g.dpf(48), rankRow.y() + g.dpf(17), o.rankUp() ? rank.color : Theme.TEXT);
		String next = rank.isMax() ? stats.xp + " XP  \u2022  Höchster Rang erreicht" : stats.xp + " / " + rank.next().minXp + " XP bis " + rank.next().label;
		g.textRight(next, Fonts.SMALL, rankRow.right() - g.dpf(16), rankRow.y() + g.dpf(17), Theme.TEXT_3);
		Rect bar = new Rect(rankRow.x() + g.dpf(48), rankRow.y() + g.dpf(32), rankRow.w() - g.dpf(64), g.dpf(6));
		this.ui.progress(bar, rank.progress(stats.xp) * count, Theme.shade(rank.color, 0.75F), rank.color);

		// stats grid
		float sy = rankRow.bottom() + g.dpf(18);
		if (!r.stats().isEmpty()) {
			float gap = g.dpf(10);
			float cw = (w - g.dpf(64) - gap * (cols - 1)) / cols;
			for (int i = 0; i < r.stats().size(); i++) {
				TrainingResult.Stat stat = r.stats().get(i);
				int cx = i % cols;
				int cy = i / cols;
				Rect cell = new Rect(card.x() + g.dpf(32) + cx * (cw + gap), sy + cy * (g.dpf(64) + gap), cw, g.dpf(64));
				float appear = Anim.easeOutCubic(Anim.progress(now, this.openedAt + 250 + i * 60L, 380));
				Rect moved = cell.offset(0, g.dpf(8) * (1 - appear));
				g.round(moved, g.dpf(12), Theme.CARD);
				g.border(moved, g.dpf(12), Theme.BORDER_SOFT);
				g.text(stat.label().toUpperCase(), Fonts.TINY, moved.x() + g.dpf(14), moved.y() + g.dpf(19), Theme.TEXT_3);
				g.text(g.ellipsize(stat.value(), Fonts.H2, cw - g.dpf(28)), Fonts.H2, moved.x() + g.dpf(14), moved.y() + g.dpf(43), Theme.fade(Theme.TEXT, appear));
			}
			sy += statsH + g.dpf(18);
		}
		if (r.extra() != null) {
			Rect area = new Rect(card.x() + g.dpf(32), sy, w - g.dpf(64), extraH - g.dpf(20));
			r.extra().render(this.ui, g, area);
		}

		// buttons
		Rect buttons = new Rect(card.x() + g.dpf(32), card.bottom() - g.dpf(66), w - g.dpf(64), g.dpf(40));
		Rect[] b = buttons.columns(r.again() != null ? 3 : 2, g.dpf(10));
		int i = 0;
		if (r.again() != null) {
			if (this.ui.button("again", b[i++], "Nochmal", "refresh", Ui.Kind.PRIMARY)) {
				this.onClose();
				r.again().run();
			}
		}
		if (this.ui.button("menu", b[i++], "Zum Menü", "home", Ui.Kind.SECONDARY)) {
			this.minecraft.gui.setScreen(new HubScreen());
		}
		if (this.ui.button("close", b[i], "Weiter", "check", Ui.Kind.GHOST)) {
			this.onClose();
		}
	}
}
