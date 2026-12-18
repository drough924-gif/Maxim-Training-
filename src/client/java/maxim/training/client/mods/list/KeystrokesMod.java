package maxim.training.client.mods.list;

import maxim.training.client.mods.Cps;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/** W, A, S, D, both mouse buttons and the space bar; pressed keys light up. Great for videos and for checking your W-taps. */
public final class KeystrokesMod extends HudMod {
	private static final float KEY = 28.0F;
	private static final float GAP = 3.0F;
	private static final float SPACE_H = 14.0F;

	private final Setting.Bool mouse;
	private final Setting.Bool space;
	private final Setting.Bool cps;
	private final Setting.Color accent;
	/** Press animation per key: W A S D LMB RMB SPACE. */
	private final float[] glow = new float[7];
	private long lastFrame;

	public KeystrokesMod() {
		super("keystrokes", "Keystrokes", "keyboard", true, Anchor.TOP_LEFT, 0, 160,
			"Zeigt deine Tasten W, A, S, D, die Maustasten und die Leertaste. Damit siehst du sofort, ob deine W-Taps sauber sind.");
		this.mouse = this.bool("mouse", "Maustasten", "Zeigt die linke und rechte Maustaste", true);
		this.cps = this.bool("cps", "CPS bei den Maustasten", "Klicks pro Sekunde unter LMB und RMB", true);
		this.space = this.bool("space", "Leertaste", "Zeigt die Leertaste als Balken", true);
		this.accent = this.color("color", "Farbe beim Drücken", "So leuchtet eine gedrückte Taste", 1);
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		float h = KEY * 2 + GAP;
		if (this.mouse.on()) {
			h += GAP + KEY;
		}
		if (this.space.on()) {
			h += GAP + SPACE_H;
		}
		return new Size(g.dpf(KEY * 3 + GAP * 2), g.dpf(h));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		Options o = mc.options;
		long now = System.currentTimeMillis();
		float dt = this.lastFrame == 0 ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
		this.lastFrame = now;
		boolean[] down = {o.keyUp.isDown(), o.keyLeft.isDown(), o.keyDown.isDown(), o.keyRight.isDown(), o.keyAttack.isDown(), o.keyUse.isDown(),
			o.keyJump.isDown()};
		if (preview && mc.player == null) {
			down[0] = true;
		}
		for (int i = 0; i < this.glow.length; i++) {
			float target = down[i] ? 1.0F : 0.0F;
			// fast in, softer out
			float speed = down[i] ? 30.0F : 9.0F;
			this.glow[i] += (target - this.glow[i]) * Math.min(1.0F, dt * speed);
		}
		int accent = this.accent.color();
		float k = g.dpf(KEY);
		float gap = g.dpf(GAP);
		this.key(g, new Rect(x + k + gap, y, k, k), label(o.keyUp, "W"), this.glow[0], accent);
		float row2 = y + k + gap;
		this.key(g, new Rect(x, row2, k, k), label(o.keyLeft, "A"), this.glow[1], accent);
		this.key(g, new Rect(x + k + gap, row2, k, k), label(o.keyDown, "S"), this.glow[2], accent);
		this.key(g, new Rect(x + (k + gap) * 2, row2, k, k), label(o.keyRight, "D"), this.glow[3], accent);
		float yy = row2 + k + gap;
		if (this.mouse.on()) {
			float half = (size.w() - gap) / 2.0F;
			this.mouseKey(g, new Rect(x, yy, half, k), "LMB", Cps.left(), this.glow[4], accent);
			this.mouseKey(g, new Rect(x + half + gap, yy, half, k), "RMB", Cps.right(), this.glow[5], accent);
			yy += k + gap;
		}
		if (this.space.on()) {
			Rect bar = new Rect(x, yy, size.w(), g.dpf(SPACE_H));
			HudStyle.box(g, bar, accent, this.glow[6]);
			float lw = size.w() * 0.36F;
			g.round(bar.cx() - lw / 2.0F, bar.cy() - g.dpf(1), lw, Math.max(1, g.dpf(2)), g.dpf(1),
				Theme.mix(0xB3F1F5F9, 0xFFFFFFFF, this.glow[6]));
		}
	}

	private void key(Gfx g, Rect r, String label, float t, int accent) {
		HudStyle.box(g, r, accent, t);
		g.textCenter(label, Fonts.BODY_B, r.cx(), r.cy(), Theme.mix(0xFFF1F5F9, 0xFFFFFFFF, t));
	}

	private void mouseKey(Gfx g, Rect r, String label, int cps, float t, int accent) {
		HudStyle.box(g, r, accent, t);
		if (this.cps.on()) {
			g.textCenter(label, Fonts.SMALL_B, r.cx(), r.cy() - g.dpf(6), 0xFFF1F5F9);
			g.textCenter(cps + " CPS", Fonts.TINY, r.cx(), r.cy() + g.dpf(7), Theme.mix(HudStyle.LABEL, 0xFFFFFFFF, t));
		} else {
			g.textCenter(label, Fonts.SMALL_B, r.cx(), r.cy(), 0xFFF1F5F9);
		}
	}

	/** The key's own name (so Z shows on a German keyboard if bound so), short enough for the box. */
	private static String label(KeyMapping key, String fallback) {
		String name = key.getTranslatedKeyMessage().getString();
		return name.isEmpty() || name.length() > 3 ? fallback : name.toUpperCase(java.util.Locale.ROOT);
	}
}
