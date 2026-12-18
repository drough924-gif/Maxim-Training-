package maxim.training.client.mods;

import maxim.training.MaximTraining;
import maxim.training.client.hud.TrainingHud;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/** Draws the HUD mods in game. The drill card has priority: elements under it wait until it is gone. */
public final class HudRenderer {
	private HudRenderer() {
	}

	public static void render(GuiGraphicsExtractor graphics) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen() || mc.gui.screen() instanceof HudEditorScreen) {
			return;
		}
		Gfx g = Gfx.begin(graphics);
		try {
			float base = TrainingHud.hudScale(g);
			@Nullable Rect card = TrainingHud.cardRect();
			for (HudMod mod : ClientMods.hud()) {
				if (!mod.enabled()) {
					continue;
				}
				try {
					if (!mod.visible(false)) {
						continue;
					}
					g.u = base * mod.scale();
					HudMod.Size size = mod.measure(g, false);
					Rect r = place(g, mod, size, base);
					if (card != null && overlaps(r, card)) {
						continue;
					}
					mod.draw(g, r.x(), r.y(), size, false);
				} catch (RuntimeException e) {
					MaximTraining.LOGGER.warn("HUD mod {} failed, switching it off", mod.id, e);
					mod.setEnabled(false);
				}
			}
		} finally {
			g.end();
		}
	}

	/** Space kept free along the screen edges, in pixels. */
	public static float margin(float base) {
		return Math.round(6.0F * base);
	}

	/** Where an element of {@code size} goes on this screen. */
	public static Rect place(Gfx g, HudMod mod, HudMod.Size size, float base) {
		float margin = margin(base);
		float x = margin + mod.x() * Math.max(0.0F, g.width - 2.0F * margin - size.w());
		float y = margin + mod.y() * Math.max(0.0F, g.height - 2.0F * margin - size.h());
		return new Rect(Math.round(x), Math.round(y), size.w(), size.h());
	}

	/** The stored share (0..1) for an element whose left or top edge is at {@code pos} pixels. */
	public static float share(float pos, float elementSize, float screenSize, float base) {
		float margin = margin(base);
		float free = screenSize - 2.0F * margin - elementSize;
		return free <= 0.0F ? 0.0F : Math.clamp((pos - margin) / free, 0.0F, 1.0F);
	}

	private static boolean overlaps(Rect a, Rect b) {
		return a.x() < b.right() && a.right() > b.x() && a.y() < b.bottom() && a.bottom() > b.y();
	}
}
