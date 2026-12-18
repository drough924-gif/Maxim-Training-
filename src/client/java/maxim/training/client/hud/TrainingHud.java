package maxim.training.client.hud;

import com.mojang.blaze3d.platform.Window;
import maxim.training.client.DrillState;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.train.Sessions;
import maxim.training.client.ui.Anim;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.core.Difficulty;
import maxim.training.net.DrillHudPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/** In-game overlay for running drills and sessions. */
public final class TrainingHud {
	/** Where the drill card was drawn last; HUD mods under it wait until it is gone. */
	private static @Nullable Rect card;

	private TrainingHud() {
	}

	/** The drill card's place in pixels in the last frame, or null when none is shown. */
	public static @Nullable Rect cardRect() {
		return card;
	}

	/** HUD scale: design units to pixels, relative to a 1080p screen. */
	public static float hudScale(Gfx g) {
		ModConfig cfg = ModConfig.get();
		float size = cfg.uiSize == 0 ? 0.9F : cfg.uiSize == 2 ? 1.12F : 1.0F;
		return Math.clamp(Math.min(g.width / 1920.0F, g.height / 1080.0F) * 1.18F * size, 0.55F, 3.5F);
	}

	public static void render(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		card = null;
		if (mc.gui.hud.isHidden()) {
			return;
		}
		DrillHudPayload hud = DrillState.hud();
		boolean session = Sessions.running();
		if (hud == null && !session) {
			return;
		}
		Gfx g = Gfx.begin(graphics);
		g.u = hudScale(g);
		try {
			if (hud != null && ModConfig.get().hudEnabled) {
				drawDrillCard(g, hud);
			}
			if (session) {
				Sessions.renderHud(g, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
			}
		} finally {
			g.end();
		}
	}

	private static void drawDrillCard(Gfx g, DrillHudPayload hud) {
		float w = g.dpf(250);
		int lines = hud.lines().size();
		float h = g.dpf(64) + lines * g.dpf(22) + (hud.progress() >= 0 ? g.dpf(16) : 0) + g.dpf(26);
		float x = ModConfig.get().hudCorner == 1 ? g.width - w - g.dpf(18) : g.dpf(18);
		Rect r = new Rect(x, g.dpf(18), w, h);
		card = r;
		int accent = hud.color() == 0 ? Theme.VIOLET : hud.color() | 0xFF000000;
		card(g, r, accent);
		g.text(g.ellipsize(hud.title(), Fonts.H3, w - g.dpf(36)), Fonts.H3, r.x() + g.dpf(18), r.y() + g.dpf(22), Theme.TEXT);
		g.text(g.ellipsize(hud.subtitle(), Fonts.SMALL, w - g.dpf(36)), Fonts.SMALL, r.x() + g.dpf(18), r.y() + g.dpf(42), Theme.mix(accent, 0xFFFFFFFF, 0.45F));
		float y = r.y() + g.dpf(66);
		for (String line : hud.lines()) {
			int bar = line.indexOf('|');
			String label = bar >= 0 ? line.substring(0, bar) : line;
			String value = bar >= 0 ? line.substring(bar + 1) : "";
			g.text(label, Fonts.SMALL, r.x() + g.dpf(18), y, Theme.TEXT_2);
			g.textRight(value, Fonts.SMALL_B, r.right() - g.dpf(18), y, Theme.TEXT);
			y += g.dpf(22);
		}
		if (hud.progress() >= 0) {
			Rect bar = new Rect(r.x() + g.dpf(18), y - g.dpf(4), w - g.dpf(36), g.dpf(5));
			g.round(bar, bar.h() / 2, 0x40FFFFFF);
			float pw = bar.w() * Math.clamp(hud.progress(), 0.0F, 1.0F);
			if (pw >= 1) {
				g.round(bar.x(), bar.y(), Math.max(pw, bar.h()), bar.h(), bar.h() / 2, accent);
			}
			y += g.dpf(16);
		}
		String key = MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString();
		hint(g, r.x() + g.dpf(18), y + g.dpf(4), key, "Beenden");
	}

	/** Translucent HUD card with an accent edge. */
	public static void card(Gfx g, Rect r, int accent) {
		g.shadow(r, 0, 0x60000000);
		g.round(r, g.dpf(12), 0xD20B0D14);
		g.border(r, g.dpf(12), 0x1EFFFFFF);
		g.round(r.x(), r.y() + g.dpf(14), g.dpf(3), r.h() - g.dpf(28), g.dpf(1.5F), accent);
	}

	/** A key hint like "[J] Beenden". */
	public static float hint(Gfx g, float x, float cy, String key, String action) {
		float kw = Math.max(g.dpf(20), g.width(key, Fonts.TINY) + g.dpf(10));
		Rect k = new Rect(x, cy - g.dpf(9), kw, g.dpf(18));
		g.round(k, g.dpf(5), 0x30FFFFFF);
		g.border(k, g.dpf(5), 0x30FFFFFF);
		g.textCenter(key, Fonts.TINY, k.cx(), k.cy(), Theme.TEXT);
		return g.text(action, Fonts.SMALL, k.right() + g.dpf(7), cy, Theme.TEXT_2);
	}

	private static float hintWidth(Gfx g, String key, String action) {
		return Math.max(g.dpf(20), g.width(key, Fonts.TINY) + g.dpf(10)) + g.dpf(7) + g.width(action, Fonts.SMALL);
	}

	/**
	 * Key hints in one dark pill centered at {@code cx}, readable on any background. Takes pairs
	 * of key and action.
	 */
	public static void hintPill(Gfx g, float cx, float cy, String... keysAndActions) {
		float gap = g.dpf(16);
		float w = 0.0F;
		for (int i = 0; i + 1 < keysAndActions.length; i += 2) {
			w += hintWidth(g, keysAndActions[i], keysAndActions[i + 1]) + (i > 0 ? gap : 0.0F);
		}
		float pad = g.dpf(6);
		Rect pill = new Rect(Math.round(cx - w / 2.0F - pad), Math.round(cy - g.dpf(13)), w + pad * 2.0F, g.dpf(26));
		g.round(pill, pill.h() / 2.0F, 0xB40B0D14);
		g.border(pill, pill.h() / 2.0F, 0x1AFFFFFF);
		float x = pill.x() + pad;
		for (int i = 0; i + 1 < keysAndActions.length; i += 2) {
			hint(g, x, cy, keysAndActions[i], keysAndActions[i + 1]);
			x += hintWidth(g, keysAndActions[i], keysAndActions[i + 1]) + gap;
		}
	}

	/** Pixel y just above the vanilla hotbar, health and armor rows (the armor row starts 49 GUI pixels up). */
	public static float aboveVanillaHud(Gfx g) {
		return g.height - 52.0F * g.guiScale;
	}

	/**
	 * Status card of a client session at the top center: title, level, counter, a second line
	 * with live numbers and a progress line.
	 */
	public static void sessionBar(Gfx g, String title, Difficulty difficulty, String counter, String line, float progress) {
		float w = g.dpf(360);
		float h = g.dpf(62);
		Rect r = new Rect(Math.round((g.width - w) / 2.0F), g.dpf(14), w, h);
		card(g, r, difficulty.color);
		float x = r.x() + g.dpf(18);
		float end = g.text(title, Fonts.BODY_B, x, r.y() + g.dpf(20), Theme.TEXT);
		g.text(difficulty.label.toUpperCase(), Fonts.TINY, end + g.dpf(9), r.y() + g.dpf(20), difficulty.color);
		g.textRight(counter, Fonts.BODY_B, r.right() - g.dpf(18), r.y() + g.dpf(20), Theme.TEXT);
		g.text(g.ellipsize(line, Fonts.SMALL, w - g.dpf(36)), Fonts.SMALL, x, r.y() + g.dpf(39), Theme.TEXT_2);
		Rect bar = new Rect(x, r.bottom() - g.dpf(10), w - g.dpf(36), g.dpf(3));
		g.round(bar, bar.h() / 2.0F, 0x30FFFFFF);
		float pw = bar.w() * Math.clamp(progress, 0.0F, 1.0F);
		if (pw >= 1.0F) {
			g.round(bar.x(), bar.y(), Math.max(pw, bar.h()), bar.h(), bar.h() / 2.0F, difficulty.color);
		}
		hintPill(g, r.cx(), r.bottom() + g.dpf(20), MaximTrainingClient.stopKey.getTranslatedKeyMessage().getString(), "Beenden");
	}

	/** "3, 2, 1" countdown in the middle of the screen. */
	public static void countdown(Gfx g, long elapsedMs, long stepMs, int from, String caption, int accent) {
		int n = from - (int) (elapsedMs / stepMs);
		if (n < 1) {
			return;
		}
		float t = (elapsedMs % stepMs) / (float) stepMs;
		float in = Anim.easeOutCubic(Anim.clamp01(t * 4.0F));
		float out = t > 0.8F ? 1.0F - (t - 0.8F) / 0.2F : 1.0F;
		float alpha = in * out;
		float cx = g.width / 2.0F;
		float cy = g.height / 2.0F - g.dpf(120);
		float d = g.dpf(118);
		g.glow(cx, cy, d * 1.3F, d * 1.3F, Theme.withAlpha(accent, Math.round(60 * alpha)));
		g.circle(cx, cy, d, Theme.withAlpha(0x0B0D14, Math.round(215 * alpha)));
		g.arc(cx, cy, d / 2.0F - g.dpf(4), g.dpf(3), 1.0F - t, Theme.withAlpha(0xFFFFFF, Math.round(30 * alpha)), Theme.withAlpha(accent, Math.round(255 * alpha)));
		Fonts.Style big = Fonts.DISPLAY.withSize(56);
		g.textCenter(String.valueOf(n), big, cx, cy + g.dpf(6) * (1.0F - in), Theme.fade(Theme.TEXT, alpha));
		g.textCenter(caption, Fonts.BODY_B, cx, cy + d / 2.0F + g.dpf(26), Theme.fade(Theme.TEXT_2, in));
	}

	/** Pixel rectangle of a vanilla hotbar slot (0..8), 20 GUI pixels around the item. */
	public static Rect hotbarSlot(Gfx g, int slot) {
		Window window = Minecraft.getInstance().getWindow();
		int s = g.guiScale;
		int center = window.getGuiScaledWidth() / 2;
		int x = center - 90 + slot * 20;
		int y = window.getGuiScaledHeight() - 21;
		return new Rect(x * s, y * s, 20 * s, 20 * s);
	}

	/** Highlights a hotbar slot (hint or feedback flash). */
	public static void highlightSlot(Gfx g, int slot, int color, float alpha) {
		if (alpha <= 0.01F) {
			return;
		}
		Rect r = hotbarSlot(g, slot).inset(-g.guiScale);
		g.glow(r.cx(), r.cy(), r.w() * 1.1F, r.h() * 1.1F, Theme.withAlpha(color, Math.round(90 * alpha)));
		g.round(r, g.guiScale * 3, Theme.withAlpha(color, Math.round(50 * alpha)));
		g.border(r.x(), r.y(), r.w(), r.h(), g.guiScale * 3, 2, Theme.withAlpha(color, Math.round(230 * alpha)));
	}

	/** A floating feedback label that drifts up and fades out over {@code lifeMs}. */
	public static void floater(Gfx g, String text, Fonts.Style style, float cx, float cy, int color, float ageMs, float lifeMs) {
		float t = Anim.clamp01(ageMs / lifeMs);
		if (t >= 1.0F) {
			return;
		}
		float rise = Anim.easeOutCubic(t) * g.dpf(26);
		float alpha = t < 0.6F ? 1.0F : 1.0F - (t - 0.6F) / 0.4F;
		float pop = Anim.clamp01(ageMs / 90.0F);
		float shadow = Math.max(1.0F, g.dpf(1.5F));
		g.textCenter(text, style, cx + shadow, cy - rise + shadow, Theme.fade(0xC0000000, alpha * pop));
		g.textCenter(text, style, cx, cy - rise, Theme.fade(color, alpha * pop));
	}
}
