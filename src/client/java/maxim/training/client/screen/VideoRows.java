package maxim.training.client.screen;

import java.net.URI;
import java.util.List;
import maxim.training.client.config.ModConfig;
import maxim.training.client.data.Thumbnails;
import maxim.training.client.data.Videos;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Video rows with preview picture, shared by the video, technique and sector pages. */
public final class VideoRows {
	/** Row height in design units. */
	public static final float ROW = 84.0F;
	public static final float GAP = 8.0F;

	private VideoRows() {
	}

	/** Height of {@code count} rows. */
	public static float height(Gfx g, int count) {
		return count <= 0 ? 0.0F : count * g.dpf(ROW) + (count - 1) * g.dpf(GAP);
	}

	/** Draws the rows from the top of {@code area}; returns their height. */
	public static float list(Ui ui, Gfx g, @Nullable Screen parent, String id, float x, float y, float w, List<Videos.Video> videos) {
		float top = y;
		for (Videos.Video video : videos) {
			row(ui, g, parent, id + ":" + video.id(), new Rect(x, y, w, g.dpf(ROW)), video);
			y += g.dpf(ROW) + g.dpf(GAP);
		}
		return videos.isEmpty() ? 0.0F : y - g.dpf(GAP) - top;
	}

	/** One video; a click opens it on YouTube (after Minecraft's link question) and marks it as watched. */
	public static void row(Ui ui, Gfx g, @Nullable Screen parent, String id, Rect r, Videos.Video video) {
		boolean[] click = new boolean[1];
		float hover = ui.card(id, r, click);
		if (click[0]) {
			open(parent, video);
		}
		ModConfig cfg = ModConfig.get();
		boolean watched = cfg.watchedVideos.contains(video.id());
		float radius = g.dpf(12);
		int bg = Theme.mix(Theme.INPUT, Theme.CARD_HOVER, hover);
		g.round(r, radius, bg);
		g.border(r, radius, Theme.mix(Theme.BORDER_SOFT, Theme.withAlpha(video.topic().color, 90), hover));

		// preview picture (16:9) with a placeholder until it is loaded
		float th = r.h() - g.dpf(16);
		Rect thumb = new Rect(r.x() + g.dpf(8), r.y() + g.dpf(8), Math.round(th * 16.0F / 9.0F), th);
		thumbnail(g, thumb, video, bg, g.dpf(8));
		if (watched) {
			float d = g.dpf(18);
			g.circle(thumb.x() + g.dpf(5) + d / 2.0F, thumb.y() + g.dpf(5) + d / 2.0F, d, Theme.SUCCESS);
			g.iconC("check", thumb.x() + g.dpf(5) + d / 2.0F, thumb.y() + g.dpf(5) + d / 2.0F, g.dp(12), 0xFFFFFFFF);
		}

		// text
		float tx = thumb.right() + g.dpf(14);
		float right = r.right() - g.dpf(16) - g.dpf(20);
		float tw = right - tx;
		int titleColor = watched ? Theme.TEXT_2 : Theme.TEXT;
		g.text(g.ellipsize(video.title(), Fonts.BODY_B, tw), Fonts.BODY_B, tx, r.y() + g.dpf(22), Theme.mix(titleColor, 0xFFFFFFFF, hover * 0.5F));
		g.text(g.ellipsize(video.note(), Fonts.SMALL, tw), Fonts.SMALL, tx, r.y() + g.dpf(41), Theme.TEXT_2);
		float cx = tx;
		cx += ui.chip(cx, r.y() + g.dpf(62), video.topic().label, video.topic().color, false) + g.dpf(8);
		String meta = video.channel() + "  \u00b7  " + (video.german() ? "Deutsch" : "Englisch") + (watched ? "  \u00b7  gesehen" : "");
		g.text(g.ellipsize(meta, Fonts.SMALL_B, right - cx), Fonts.SMALL_B, cx, r.y() + g.dpf(62), Theme.TEXT_3);
		g.icon("external", r.right() - g.dpf(16) - g.dpf(16), r.cy() - g.dpf(8), g.dp(16), Theme.mix(Theme.TEXT_4, Theme.TEXT, hover));
	}

	/** The preview picture (or its placeholder) with rounded corners on a {@code bg} background. */
	public static void thumbnail(Gfx g, Rect r, Videos.Video video, int bg, float radius) {
		int color = video.topic().color;
		g.round(r, radius, Theme.mix(0xFF0B0D14, color, 0.22F));
		Identifier texture = ModConfig.get().videoThumbnails ? Thumbnails.get(video) : null;
		float fade = texture != null ? Thumbnails.fade(video) : 0.0F;
		if (texture != null) {
			g.image(texture, r.x(), r.y(), r.w(), r.h(), Thumbnails.WIDTH, Thumbnails.HEIGHT, Theme.withAlpha(0xFFFFFF, Math.round(255 * fade)));
			g.cornerMask(r.x(), r.y(), r.w(), r.h(), radius, bg);
		}
		if (fade < 1.0F) {
			// placeholder: play button in the topic colour
			int a = Math.round(255 * (1.0F - fade));
			float d = Math.min(r.h() * 0.5F, g.dpf(30));
			g.circle(r.cx(), r.cy(), d, Theme.withAlpha(color, Math.round(a * 0.85F)));
			g.iconC("play", r.cx() + g.dpf(1), r.cy(), g.dp(14), Theme.withAlpha(0xFFFFFF, a));
		}
		// running time
		String length = video.length();
		float lw = g.width(length, Fonts.TINY) + g.dpf(10);
		Rect badge = new Rect(r.right() - lw - g.dpf(5), r.bottom() - g.dpf(5) - g.dpf(16), lw, g.dpf(16));
		g.round(badge, g.dpf(5), 0xD0000000);
		g.textCenter(length, Fonts.TINY, badge.cx(), badge.cy(), 0xFFFFFFFF);
	}

	/** Opens a video on YouTube after Minecraft's own link question. */
	public static void open(@Nullable Screen parent, Videos.Video video) {
		ModConfig cfg = ModConfig.get();
		ModConfig.mark(cfg.watchedVideos, video.id());
		cfg.save();
		ConfirmLinkScreen.confirmLinkNow(parent, URI.create(video.url()));
	}
}
