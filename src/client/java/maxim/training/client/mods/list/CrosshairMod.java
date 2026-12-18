package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Your own crosshair: shape, size, gap, colour and an outline, drawn sharp on whole screen pixels. It can turn red
 * while it sits on a player or mob you can hit. Vanilla still decides when a crosshair is shown at all (first person,
 * not in F1), and the attack cooldown indicator below it stays.
 */
public final class CrosshairMod extends ClientMod {
	private static final int OUTLINE = 0xB4000000;
	private static CrosshairMod instance;

	private final Setting.Choice shape;
	private final Setting.Slider length;
	private final Setting.Slider thickness;
	private final Setting.Slider gap;
	private final Setting.Color color;
	private final Setting.Bool outline;
	private final Setting.Bool onTarget;
	private final Setting.Color targetColor;
	private final Setting.Bool invert;

	public CrosshairMod() {
		super("crosshair", "Fadenkreuz", "crosshair", Category.PVP, false,
			"Dein eigenes Fadenkreuz: Form, Größe, Lücke und Farbe. Auf Wunsch wird es rot, sobald du einen Gegner treffen kannst.");
		this.shape = this.choice("shape", "Form", "Die Grundform", 0, "Plus", "Mit Punkt", "Punkt", "T-Form");
		this.length = this.slider("length", "Länge", "Wie lang die Striche sind", 9.0F, 2.0F, 20.0F, 1.0F, "");
		this.thickness = this.slider("thickness", "Dicke", "Wie dick die Striche sind", 2.0F, 1.0F, 6.0F, 1.0F, "");
		this.gap = this.slider("gap", "Lücke", "Abstand der Striche zur Mitte", 3.0F, 0.0F, 10.0F, 1.0F, "");
		this.color = this.color("color", "Farbe", "Farbe des Fadenkreuzes", 0);
		this.outline = this.bool("outline", "Umrandung", "Dunkler Rand, damit man es auf hellem Grund sieht", true);
		this.onTarget = this.bool("target", "Farbe auf Gegnern", "Wechselt die Farbe, wenn du einen Gegner treffen kannst", true);
		this.targetColor = this.color("target_color", "Zielfarbe", "Farbe auf einem Gegner", 7);
		this.invert = this.bool("invert", "Invertiert", "Wie im normalen Spiel: immer das Gegenteil vom Hintergrund", false);
		instance = this;
	}

	/** Draws the crosshair in place of the vanilla one; false when the mod is off and vanilla should draw. */
	public static boolean draw(GuiGraphicsExtractor graphics) {
		CrosshairMod mod = instance;
		if (mod == null || !mod.enabled()) {
			return false;
		}
		Gfx g = Gfx.begin(graphics);
		try {
			mod.paint(g, g.width / 2, g.height / 2, mod.onTarget.on() && aimingAtTarget());
		} finally {
			g.end();
		}
		return true;
	}

	private static boolean aimingAtTarget() {
		Entity entity = Minecraft.getInstance().crosshairPickEntity;
		return entity instanceof LivingEntity living && living.isAlive() && !living.isInvisible();
	}

	@Override
	public boolean hasPreview() {
		return true;
	}

	@Override
	public void drawPreview(Gfx g, Rect stage) {
		if (!this.onTarget.on()) {
			this.paint(g, Math.round(stage.cx()), Math.round(stage.cy()), false);
			return;
		}
		float lift = g.dpf(8);
		int y = Math.round(stage.cy() - lift);
		int left = Math.round(stage.x() + stage.w() * 0.3F);
		int right = Math.round(stage.x() + stage.w() * 0.7F);
		this.paint(g, left, y, false);
		this.paint(g, right, y, true);
		float captionY = stage.bottom() - g.dpf(8);
		g.textCenter("Normal", Fonts.CAPTION, left, captionY, Theme.TEXT_3);
		g.textCenter("Auf Gegner", Fonts.CAPTION, right, captionY, Theme.TEXT_3);
	}

	/** Draws the crosshair centred on the pixel ({@code cx}, {@code cy}). */
	private void paint(Gfx g, int cx, int cy, boolean target) {
		float unit = g.guiScale / 2.0F;
		int t = Math.max(1, Math.round(this.thickness.value() * unit));
		int len = Math.max(1, Math.round(this.length.value() * unit));
		int gapPx = Math.round(this.gap.value() * unit);
		int c = cx - t / 2;
		int m = cy - t / 2;
		int shapeIndex = this.shape.index();
		int dot = shapeIndex == 2 ? t * 2 : t;
		int dc = cx - dot / 2;
		int dm = cy - dot / 2;
		boolean arms = shapeIndex != 2;
		boolean top = shapeIndex != 3;
		boolean center = shapeIndex == 1 || shapeIndex == 2 || arms && gapPx == 0;
		boolean invert = this.invert.on();
		int color = target ? this.targetColor.color() : this.color.color();

		if (this.outline.on() && !invert) {
			int o = Math.max(1, Math.round(unit * 0.5F));
			if (arms) {
				fill(g, c - gapPx - len - o, m - o, c - gapPx + o, m + t + o, OUTLINE, false);
				fill(g, c + t + gapPx - o, m - o, c + t + gapPx + len + o, m + t + o, OUTLINE, false);
				fill(g, c - o, m + t + gapPx - o, c + t + o, m + t + gapPx + len + o, OUTLINE, false);
				if (top) {
					fill(g, c - o, m - gapPx - len - o, c + t + o, m - gapPx + o, OUTLINE, false);
				}
			}
			if (center) {
				fill(g, dc - o, dm - o, dc + dot + o, dm + dot + o, OUTLINE, false);
			}
		}
		if (arms) {
			fill(g, c - gapPx - len, m, c - gapPx, m + t, color, invert);
			fill(g, c + t + gapPx, m, c + t + gapPx + len, m + t, color, invert);
			fill(g, c, m + t + gapPx, c + t, m + t + gapPx + len, color, invert);
			if (top) {
				fill(g, c, m - gapPx - len, c + t, m - gapPx, color, invert);
			}
		}
		if (center) {
			fill(g, dc, dm, dc + dot, dm + dot, color, invert);
		}
	}

	private static void fill(Gfx g, int x0, int y0, int x1, int y1, int color, boolean invert) {
		if (invert) {
			g.g.fill(GuiPipeline.CROSSHAIR, x0, y0, x1, y1, 0xFFFFFFFF);
		} else {
			g.g.fill(x0, y0, x1, y1, color);
		}
	}
}
