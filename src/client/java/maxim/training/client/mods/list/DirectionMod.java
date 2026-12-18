package maxim.training.client.mods.list;

import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** A compass strip like in shooters: the direction you look at is in the middle. */
public final class DirectionMod extends HudMod {
	private static final String[] NAMES = {"N", "NO", "O", "SO", "S", "SW", "W", "NW"};
	/** Degrees visible on the strip. */
	private static final float SPAN = 130.0F;

	private final Setting.Bool background;
	private final Setting.Bool degrees;
	private final Setting.Color accent;

	public DirectionMod() {
		super("direction", "Kompass", "locate", false, Anchor.TOP, 0, 0, "Ein Kompass-Band oben am Bildschirm, mit Himmelsrichtung und Grad.");
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter dem Kompass", true);
		this.degrees = this.bool("degrees", "Grad anzeigen", "Zeigt die Richtung auch in Grad", true);
		this.accent = this.color("color", "Farbe", "Farbe der Markierung", 1);
	}

	/** Compass point for a yaw (0 = south in Minecraft). */
	public static String name(float yaw) {
		float heading = heading(yaw);
		return NAMES[Math.round(heading / 45.0F) % 8];
	}

	/** Yaw to compass heading: 0 = north, 90 = east. */
	static float heading(float yaw) {
		return ((yaw + 180.0F) % 360.0F + 360.0F) % 360.0F;
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		return new Size(g.dpf(220), g.dpf(this.degrees.on() ? 40 : 28));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		Rect r = new Rect(x, y, size.w(), size.h());
		if (this.background.on()) {
			HudStyle.box(g, r);
		}
		LocalPlayer player = Minecraft.getInstance().player;
		float heading = player == null ? 230.0F : heading(player.getYRot());
		float stripCy = r.y() + g.dpf(14);
		float perDeg = (r.w() - g.dpf(24)) / SPAN;
		int accent = this.accent.color();
		for (int deg = 0; deg < 360; deg += 15) {
			float diff = deg - heading;
			diff = ((diff + 540.0F) % 360.0F) - 180.0F;
			if (Math.abs(diff) > SPAN / 2.0F) {
				continue;
			}
			float px = r.cx() + diff * perDeg;
			float fade = 1.0F - Math.max(0.0F, (Math.abs(diff) - SPAN * 0.3F) / (SPAN * 0.2F));
			int alpha = Math.round(255 * Math.clamp(fade, 0.0F, 1.0F));
			if (deg % 45 == 0) {
				String label = NAMES[deg / 45];
				boolean north = deg == 0;
				int color = north ? Theme.DANGER : 0xFFF1F5F9;
				g.textCenter(label, deg % 90 == 0 ? Fonts.SMALL_B : Fonts.CAPTION, px, stripCy, Theme.withAlpha(color, alpha));
			} else {
				g.rect(px - g.dpf(0.5F), stripCy - g.dpf(3), Math.max(1, g.dpf(1)), g.dpf(6), Theme.withAlpha(0xFF94A3B8, alpha / 2));
			}
		}
		// the marker in the middle
		g.round(r.cx() - g.dpf(1), r.y() + g.dpf(2), g.dpf(2), g.dpf(5), g.dpf(1), accent);
		if (this.degrees.on()) {
			g.textCenter(Math.round(heading) % 360 + "°", Fonts.CAPTION, r.cx(), r.y() + g.dpf(30), Theme.withAlpha(accent, 230));
		}
	}
}
