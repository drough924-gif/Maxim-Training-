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
			float base = unit(g);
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

	/**
	 * One HUD unit in pixels. It follows Minecraft's GUI scale like the vanilla HUD does, so the elements have the
	 * size of the hotbar text at every GUI scale.
	 */
	public static float unit(Gfx g) {
		return Math.max(0.5F, g.guiScale * 0.6F);
	}

	/** Space kept free along the screen edges, in pixels. */
	public static float margin(float unit) {
		return Math.round(5.0F * unit);
	}

	/** Where an element of {@code size} goes on this screen. */
	public static Rect place(Gfx g, HudMod mod, HudMod.Size size, float unit) {
		return mod.place(g.width, g.height, size, unit, margin(unit));
	}

	private static boolean overlaps(Rect a, Rect b) {
		return a.x() < b.right() && a.right() > b.x() && a.y() < b.bottom() && a.bottom() > b.y();
	}
}
