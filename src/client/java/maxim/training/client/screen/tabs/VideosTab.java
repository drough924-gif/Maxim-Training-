package maxim.training.client.screen.tabs;

import java.util.ArrayList;
import java.util.List;
import maxim.training.client.config.ModConfig;
import maxim.training.client.data.Videos;
import maxim.training.client.data.Videos.Topic;
import maxim.training.client.data.Videos.Video;
import maxim.training.client.screen.Tab;
import maxim.training.client.screen.VideoRows;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import org.jspecify.annotations.Nullable;

/** The playlist: progress, the next video to watch, topic filter and every video with its preview picture. */
public class VideosTab extends Tab {
	public VideosTab() {
		super("videos", "Videos", "play");
	}

	@Override
	public String title() {
		return "Videos";
	}

	@Override
	public String subtitle() {
		return "Die besten Videos zum Besserwerden, nach Thema sortiert";
	}

	private static @Nullable Topic topic(String id) {
		for (Topic topic : Topic.values()) {
			if (topic.name().equals(id)) {
				return topic;
			}
		}
		return null;
	}

	@Override
	public float render(Ui ui, Gfx g, Rect area) {
		ModConfig cfg = ModConfig.get();
		Topic filter = topic(cfg.videoTopic);
		List<Video> shown = filter == null ? Videos.ALL : Videos.of(filter);

		float y = area.y();
		y += this.playlist(ui, g, new Rect(area.x(), y, area.w(), g.dpf(150)), shown, filter) + g.dpf(18);
		y += this.topics(ui, g, area.x(), y, area.w(), filter) + g.dpf(16);
		y += VideoRows.list(ui, g, this.hub, "videos:row", area.x(), y, area.w(), shown);
		return y - area.y();
	}

	// ------------------------------------------------------------------ playlist hero

	private float playlist(Ui ui, Gfx g, Rect r, List<Video> shown, @Nullable Topic filter) {
		ModConfig cfg = ModConfig.get();
		int watched = 0;
		Video next = null;
		for (Video video : shown) {
			if (cfg.watchedVideos.contains(video.id())) {
				watched++;
			} else if (next == null) {
				next = video;
			}
		}
		int accent = filter != null ? filter.color : Theme.DANGER;
		g.round(r, g.dpf(16), Theme.CARD);
		ui.pushClip(r.inset(g.dpf(1)));
		g.glow(r.x() + g.dpf(80), r.y() + g.dpf(20), g.dpf(260), g.dpf(150), Theme.withAlpha(accent, 34));
		ui.popClip();
		g.border(r, g.dpf(16), Theme.withAlpha(accent, 60));

		// left: progress
		float x = r.x() + g.dpf(24);
		float leftW = Math.min(g.dpf(300), r.w() * 0.38F);
		g.text((filter != null ? filter.label.toUpperCase() + "  \u00b7  " : "") + "DEINE PLAYLIST", Fonts.TINY, x, r.y() + g.dpf(28), Theme.mix(accent, 0xFFFFFFFF, 0.4F));
		String count = watched + " / " + shown.size();
		g.text(count, Fonts.STAT_BIG, x, r.y() + g.dpf(62), Theme.TEXT);
		g.text("gesehen", Fonts.BODY_B, x + g.width(count, Fonts.STAT_BIG) + g.dpf(10), r.y() + g.dpf(66), Theme.TEXT_2);
		ui.progress(new Rect(x, r.y() + g.dpf(92), leftW - g.dpf(24), g.dpf(8)), shown.isEmpty() ? 0.0F : watched / (float) shown.size(), Theme.DANGER, Theme.WARN);
		String hint = next == null ? "Alles gesehen. Stark!" : watched == 0 ? "Fang oben an und arbeite dich runter." : "Weiter so, ein Video am Tag reicht.";
		g.text(g.ellipsize(hint, Fonts.SMALL, leftW - g.dpf(24)), Fonts.SMALL, x, r.y() + g.dpf(120), Theme.TEXT_3);

		// right: the next video, big
		if (next != null) {
			float nx = r.x() + leftW + g.dpf(18);
			Rect box = new Rect(nx, r.y() + g.dpf(14), r.right() - g.dpf(14) - nx, r.h() - g.dpf(28));
			boolean[] click = new boolean[1];
			float hover = ui.card("videos:next", box, click);
			if (click[0]) {
				VideoRows.open(this.hub, next);
			}
			int bg = Theme.mix(Theme.INPUT, Theme.CARD_HOVER, hover);
			g.round(box, g.dpf(12), bg);
			g.border(box, g.dpf(12), Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(next.topic().color, 110), hover));
			float th = box.h() - g.dpf(16);
			Rect thumb = new Rect(box.x() + g.dpf(8), box.y() + g.dpf(8), Math.round(th * 16.0F / 9.0F), th);
			VideoRows.thumbnail(g, thumb, next, bg, g.dpf(8));
			float tx = thumb.right() + g.dpf(16);
			float tw = box.right() - g.dpf(16) - tx;
			g.text("ALS NÄCHSTES", Fonts.TINY, tx, box.y() + g.dpf(20), Theme.DANGER);
			List<String> lines = TechniquesTab.clamp(g, next.title(), Fonts.H3, tw, 2);
			float ly = box.y() + g.dpf(40);
			for (String line : lines) {
				g.text(line, Fonts.H3, tx, ly, Theme.TEXT);
				ly += g.dpf(19);
			}
			// bottom row: channel on the left, play pill on the right
			String play = "Abspielen";
			float pw = g.width(play, Fonts.SMALL_B) + g.dpf(40);
			Rect pill = new Rect(box.right() - g.dpf(12) - pw, box.bottom() - g.dpf(12) - g.dpf(28), pw, g.dpf(28));
			g.text(g.ellipsize(next.channel() + "  \u00b7  " + (next.german() ? "Deutsch" : "Englisch"), Fonts.SMALL_B, pill.x() - g.dpf(12) - tx),
				Fonts.SMALL_B, tx, pill.cy(), Theme.TEXT_3);
			ui.roundGradientH(pill, g.dpf(14), Theme.mix(Theme.DANGER, 0xFFFFFFFF, 0.08F * hover), Theme.mix(0xFFF97316, 0xFFFFFFFF, 0.08F * hover));
			g.iconC("play", pill.x() + g.dpf(16), pill.cy(), g.dp(12), 0xFFFFFFFF);
			g.text(play, Fonts.SMALL_B, pill.x() + g.dpf(27), pill.cy(), 0xFFFFFFFF);
		}
		return r.h();
	}

	// ------------------------------------------------------------------ topic filter

	private float topics(Ui ui, Gfx g, float x0, float y0, float width, @Nullable Topic filter) {
		List<Topic> topics = new ArrayList<>();
		topics.add(null);
		for (Topic topic : Topic.values()) {
			topics.add(topic);
		}
		float h = g.dpf(32);
		float gap = g.dpf(8);
		float x = x0;
		float y = y0;
		for (Topic topic : topics) {
			String label = topic == null ? "Alle" : topic.label;
			int count = topic == null ? Videos.ALL.size() : Videos.of(topic).size();
			String num = String.valueOf(count);
			boolean icon = topic != null;
			float w = g.dpf(14) + (icon ? g.dpf(22) : 0.0F) + g.width(label, Fonts.SMALL_B) + g.dpf(8) + g.width(num, Fonts.TINY) + g.dpf(14);
			if (x + w > x0 + width) {
				x = x0;
				y += h + gap;
			}
			Rect chip = new Rect(x, y, w, h);
			boolean selected = topic == filter;
			boolean[] click = new boolean[1];
			float hover = ui.card("videos:topic:" + label, chip, click);
			if (click[0]) {
				ModConfig.get().videoTopic = topic == null ? "" : topic.name();
				this.hub.pageChanged();
			}
			int color = topic == null ? Theme.VIOLET : topic.color;
			float s = ui.anim("videos:topic:" + label, 1, selected ? 1.0F : 0.0F, 14.0F);
			g.round(chip, h / 2.0F, Theme.mix(Theme.mix(Theme.INPUT, Theme.CARD_HOVER, hover), Theme.withAlpha(color, 60), s));
			g.border(chip, h / 2.0F, Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(color, 160), s));
			float cx = chip.x() + g.dpf(14);
			if (topic != null) {
				float is = g.dpf(16);
				g.item(topic.icon, cx, chip.cy() - is / 2.0F, is, topic.color);
				cx += g.dpf(22);
			}
			g.text(label, Fonts.SMALL_B, cx, chip.cy(), Theme.mix(Theme.TEXT_2, Theme.TEXT, Math.max(s, hover)));
			cx += g.width(label, Fonts.SMALL_B) + g.dpf(8);
			g.text(num, Fonts.TINY, cx, chip.cy(), Theme.mix(Theme.TEXT_4, Theme.mix(color, 0xFFFFFFFF, 0.5F), s));
			x += w + gap;
		}
		return y + h - y0;
	}
}
