package maxim.training.client.hud;

import maxim.training.client.DrillState;
import maxim.training.client.MaximTrainingClient;
import maxim.training.client.config.ModConfig;
import maxim.training.client.train.Sessions;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import maxim.training.net.DrillHudPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** In-game overlay for running drills and sessions. */
public final class TrainingHud {
	private TrainingHud() {
	}

	/** HUD scale: design units to pixels, relative to a 1080p screen. */
	public static float hudScale(Gfx g) {
		ModConfig cfg = ModConfig.get();
		float size = cfg.uiSize == 0 ? 0.9F : cfg.uiSize == 2 ? 1.12F : 1.0F;
		return Math.clamp(Math.min(g.width / 1920.0F, g.height / 1080.0F) * 1.18F * size, 0.55F, 3.5F);
	}

	public static void render(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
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
}
