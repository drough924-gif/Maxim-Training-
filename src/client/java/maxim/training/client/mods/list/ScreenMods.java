package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Mods for Minecraft's own screen texts: the big title in the middle and the action bar above the hotbar. Servers
 * use both a lot for adverts and timers; these mods make them smaller, move them or hide them.
 */
public final class ScreenMods {
	private ScreenMods() {
	}

	/** Draws Minecraft's element scaled around (x, y), or not at all when the scale is 0. */
	private static void scaled(GuiGraphicsExtractor graphics, HudElement original, float x, float y, float scale) {
		if (scale <= 0.0F) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-x, -y);
		try {
			original.extractRenderState(graphics);
		} finally {
			graphics.pose().popMatrix();
		}
	}

	/** Titles: the big text in the middle of the screen smaller or hidden. */
	public static final class Titles extends ClientMod {
		private static Titles instance;
		private final Setting.Bool hide;
		private final Setting.Slider size;

		public Titles() {
			super("titles", "Titel", "heading", Category.COMFORT, false,
				"Macht die großen Titel in der Bildschirmmitte kleiner oder blendet sie aus. Sie verdecken dann nicht mehr deinen Gegner.");
			this.hide = this.bool("hide", "Ausblenden", "Gar keine Titel mehr zeigen", false);
			this.size = this.slider("size", "Größe", "Wie groß Titel und Untertitel sind", 60.0F, 30.0F, 150.0F, 5.0F, " %");
			instance = this;
		}

		public static void render(GuiGraphicsExtractor graphics, HudElement original) {
			Titles mod = instance;
			if (mod == null || !mod.enabled()) {
				original.extractRenderState(graphics);
				return;
			}
			scaled(graphics, original, graphics.guiWidth() / 2.0F, graphics.guiHeight() / 2.0F, mod.hide.on() ? 0.0F : mod.size.value() / 100.0F);
		}
	}

	/** Action bar: the line above the hotbar (server timers, "Du kannst hier nicht bauen" ...) smaller, higher or hidden. */
	public static final class ActionBar extends ClientMod {
		private static ActionBar instance;
		private final Setting.Bool hide;
		private final Setting.Slider size;
		private final Setting.Slider raise;

		public ActionBar() {
			super("action_bar", "Actionbar", "panel_bottom", Category.COMFORT, false,
				"Die Textzeile über der Hotbar kleiner, höher oder ganz weg. Praktisch, wenn ein Server dort dauernd etwas einblendet.");
			this.hide = this.bool("hide", "Ausblenden", "Keine Actionbar-Texte mehr", false);
			this.size = this.slider("size", "Größe", "Wie groß der Text ist", 100.0F, 50.0F, 150.0F, 5.0F, " %");
			this.raise = this.slider("raise", "Höher", "Schiebt die Zeile nach oben, weg von Herzen und Rüstung", 0.0F, 0.0F, 60.0F, 2.0F, "");
			instance = this;
		}

		public static void render(GuiGraphicsExtractor graphics, HudElement original) {
			ActionBar mod = instance;
			if (mod == null || !mod.enabled()) {
				original.extractRenderState(graphics);
				return;
			}
			if (mod.hide.on()) {
				return;
			}
			float raise = mod.raise.value();
			graphics.pose().pushMatrix();
			graphics.pose().translate(0.0F, -raise);
			try {
				// Minecraft draws the line centred at 68 above the bottom edge
				scaled(graphics, original, graphics.guiWidth() / 2.0F, graphics.guiHeight() - 68.0F, mod.size.value() / 100.0F);
			} finally {
				graphics.pose().popMatrix();
			}
		}
	}
}
