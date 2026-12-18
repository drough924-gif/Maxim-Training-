package maxim.training.client.mods.list;

import com.google.common.collect.Ordering;
import java.util.ArrayList;
import java.util.List;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Active potion effects with icon, level and time left; blinks shortly before an effect runs out. */
public final class PotionsMod extends HudMod {
	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	private static PotionsMod instance;

	private final Setting.Choice layout;
	private final Setting.Bool names;
	private final Setting.Bool blink;
	private final Setting.Bool hideVanilla;
	private final Setting.Bool background;

	public PotionsMod() {
		super("potions", "Trank-Effekte", "flask", true, Anchor.TOP_RIGHT, 0, 0, "Deine Effekte mit Stufe und Restzeit. Blinkt, kurz bevor ein Effekt endet.");
		this.layout = this.choice("layout", "Anordnung", "Untereinander oder nebeneinander", 0, "Senkrecht", "Waagerecht");
		this.names = this.bool("names", "Namen", "Zeigt den Namen des Effekts neben dem Symbol", true);
		this.blink = this.bool("blink", "Blinken", "Blinkt in den letzten 10 Sekunden", true);
		this.hideVanilla = this.bool("vanilla", "Minecraft-Anzeige aus", "Blendet die normalen Effekt-Symbole oben rechts aus", true);
		this.background = this.bool("bg", "Hintergrund", "Dunkle Box hinter der Anzeige", true);
		instance = this;
	}

	/** Whether the vanilla effect icons in the top right corner should stay hidden. */
	public static boolean hidesVanillaEffects() {
		PotionsMod mod = instance;
		return mod != null && mod.enabled() && mod.hideVanilla.on();
	}

	private static List<MobEffectInstance> effects(boolean preview) {
		LocalPlayer player = Minecraft.getInstance().player;
		List<MobEffectInstance> out = new ArrayList<>();
		if (player != null) {
			for (MobEffectInstance effect : Ordering.natural().reverse().sortedCopy(player.getActiveEffects())) {
				if (effect.showIcon()) {
					out.add(effect);
				}
			}
		}
		if (out.isEmpty() && preview) {
			out.add(new MobEffectInstance(MobEffects.SPEED, 20 * 95, 1));
			out.add(new MobEffectInstance(MobEffects.STRENGTH, 20 * 42, 1));
			out.add(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 479, 0));
		}
		return out;
	}

	@Override
	public boolean visible(boolean preview) {
		return !effects(preview).isEmpty();
	}

	private static String name(MobEffectInstance effect) {
		String name = effect.getEffect().value().getDisplayName().getString();
		int level = effect.getAmplifier();
		if (level > 0) {
			name += " " + (level < ROMAN.length ? ROMAN[level] : String.valueOf(level + 1));
		}
		return name;
	}

	private static String time(MobEffectInstance effect) {
		if (effect.isInfiniteDuration()) {
			return "dauerhaft";
		}
		int seconds = Math.max(0, effect.getDuration() / 20);
		return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		List<MobEffectInstance> effects = effects(preview);
		float pad = HudStyle.pad(g);
		float icon = g.dpf(18);
		if (this.layout.index() == 1) {
			float w = pad * 2;
			for (MobEffectInstance effect : effects) {
				w += Math.max(icon, g.width(time(effect), Fonts.TINY)) + g.dpf(8);
			}
			return new Size(w - g.dpf(8), pad * 2 + icon + g.dpf(13));
		}
		float textW = 0;
		for (MobEffectInstance effect : effects) {
			float line = this.names.on() ? g.width(name(effect), Fonts.SMALL_B) : 0;
			textW = Math.max(textW, Math.max(line, g.width(time(effect), Fonts.SMALL)));
		}
		float rowH = this.names.on() ? g.dpf(28) : g.dpf(22);
		return new Size(pad * 2 + icon + g.dpf(8) + textW, pad * 2 + effects.size() * rowH - g.dpf(6));
	}

	/** Alpha of an effect: blinks faster and faster in its last 10 seconds. */
	private float alpha(MobEffectInstance effect) {
		if (!this.blink.on() || effect.isInfiniteDuration() || !effect.endsWithin(200)) {
			return 1.0F;
		}
		float t = effect.getDuration() / 200.0F;
		double period = 250.0 + 650.0 * t;
		double phase = (System.currentTimeMillis() % (long) period) / period;
		return 0.45F + 0.55F * (float) (0.5 + 0.5 * Math.cos(phase * Math.PI * 2.0));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		List<MobEffectInstance> effects = effects(preview);
		if (this.background.on()) {
			HudStyle.box(g, new Rect(x, y, size.w(), size.h()));
		}
		float pad = HudStyle.pad(g);
		int icon = g.dp(18);
		boolean right = this.anchorX() > 0.75F;
		if (this.layout.index() == 1) {
			float cx = x + pad;
			for (MobEffectInstance effect : effects) {
				String time = time(effect);
				float cell = Math.max(icon, g.width(time, Fonts.TINY));
				float a = this.alpha(effect);
				this.sprite(g, effect, cx + (cell - icon) / 2.0F, y + pad, icon, a);
				g.textCenter(time, Fonts.TINY, cx + cell / 2.0F, y + pad + icon + g.dpf(8), timeColor(effect, a));
				cx += cell + g.dpf(8);
			}
			return;
		}
		float rowH = this.names.on() ? g.dpf(28) : g.dpf(22);
		float cy = y + pad;
		for (MobEffectInstance effect : effects) {
			float a = this.alpha(effect);
			float iconX = right ? x + size.w() - pad - icon : x + pad;
			float iconY = cy + (rowH - g.dpf(6) - icon) / 2.0F;
			this.sprite(g, effect, iconX, iconY, icon, a);
			float textEdge = right ? iconX - g.dpf(8) : iconX + icon + g.dpf(8);
			if (this.names.on()) {
				int nameColor = Theme.withAlpha(effect.getEffect().value().isBeneficial() ? 0xFFF1F5F9 : 0xFFFCA5A5, Math.round(255 * a));
				drawAligned(g, name(effect), Fonts.SMALL_B, textEdge, iconY + g.dpf(4), nameColor, right);
				drawAligned(g, time(effect), Fonts.SMALL, textEdge, iconY + icon - g.dpf(3), timeColor(effect, a), right);
			} else {
				drawAligned(g, time(effect), Fonts.SMALL_B, textEdge, iconY + icon / 2.0F, timeColor(effect, a), right);
			}
			cy += rowH;
		}
	}

	private static int timeColor(MobEffectInstance effect, float alpha) {
		int base = !effect.isInfiniteDuration() && effect.endsWithin(200) ? Theme.WARN : HudStyle.LABEL;
		return Theme.withAlpha(base, Math.round(255 * alpha));
	}

	private static void drawAligned(Gfx g, String s, Fonts.Style style, float edge, float cy, int color, boolean right) {
		if (right) {
			g.textRight(s, style, edge, cy, color);
		} else {
			g.text(s, style, edge, cy, color);
		}
	}

	private void sprite(Gfx g, MobEffectInstance effect, float x, float y, int size, float alpha) {
		g.g.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite(effect.getEffect()), Math.round(x), Math.round(y), size, size, ARGB.white(alpha));
	}
}
