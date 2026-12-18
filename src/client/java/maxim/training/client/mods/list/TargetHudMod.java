package maxim.training.client.mods.list;

import java.util.Locale;
import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.CombatTracker;
import maxim.training.client.mods.HudMod;
import maxim.training.client.mods.HudStyle;
import maxim.training.client.mods.Setting;
import maxim.training.client.ui.Fonts;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Rect;
import maxim.training.client.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import org.jspecify.annotations.Nullable;

/**
 * The opponent you are fighting: face, name, health with absorption, armor and distance. The bar runs down smoothly
 * and leaves a light trail of the damage just dealt, so you see how hard each hit was.
 */
public final class TargetHudMod extends HudMod {
	private final Setting.Choice unit;
	private final Setting.Bool compare;
	private final Setting.Bool distance;

	private int shownId = Integer.MIN_VALUE;
	private float shown;
	private float trail;
	private long trailHold;
	private long lastFrame;

	public TargetHudMod() {
		super("target_hud", "Gegner-Anzeige", "target", ClientMod.Category.PVP, true, Anchor.CENTER, 132, 60,
			"Zeigt deinen Gegner mit Leben, Absorption, Rüstung und Abstand. Der Balken zeigt, wie viel dein letzter Treffer gemacht hat.");
		this.unit = this.choice("unit", "Leben in", "Herzen oder Lebenspunkte (1 Herz = 2 Punkte)", 0, "Herzen", "Punkte");
		this.compare = this.bool("compare", "Vergleich", "Zeigt, ob du gerade mehr Leben hast als dein Gegner", true);
		this.distance = this.bool("distance", "Abstand", "Zeigt, wie weit der Gegner weg ist", true);
	}

	@Override
	public boolean visible(boolean preview) {
		return preview || CombatTracker.target() != null;
	}

	@Override
	public Size measure(Gfx g, boolean preview) {
		return new Size(g.dpf(204), g.dpf(58));
	}

	@Override
	public void draw(Gfx g, float x, float y, Size size, boolean preview) {
		Minecraft mc = Minecraft.getInstance();
		LivingEntity target = CombatTracker.target();
		LocalPlayer player = mc.player;
		boolean sample = target == null;
		if (sample && !preview) {
			return;
		}
		float alpha = sample ? 1.0F : Math.max(preview ? 1.0F : 0.0F, CombatTracker.targetFreshness());
		if (alpha <= 0.01F) {
			return;
		}
		String name = sample ? "Gegner" : target.getDisplayName().getString();
		float health = sample ? 14.0F : target.getHealth();
		float max = sample ? 20.0F : Math.max(1.0F, target.getMaxHealth());
		float absorption = sample ? 4.0F : target.getAbsorptionAmount();
		int armor = sample ? 20 : target.getArmorValue();
		float dist = sample || player == null ? 3.1F : player.distanceTo(target);
		int hurt = sample ? 0 : target.hurtTime;
		int id = sample ? -1 : target.getId();
		this.animate(id, health);

		Rect box = new Rect(x, y, size.w(), size.h());
		g.round(box, g.dpf(9), Theme.withAlpha(HudStyle.BOX, Math.round(((HudStyle.BOX >>> 24) & 0xFF) * alpha)));
		g.border(box, g.dpf(9), Theme.withAlpha(HudStyle.BOX_BORDER, Math.round(((HudStyle.BOX_BORDER >>> 24) & 0xFF) * alpha)));
		int a255 = Math.round(255 * alpha);
		float pad = g.dpf(9);

		// face
		int face = g.dp(40);
		float fx = x + pad;
		float fy = y + (size.h() - face) / 2.0F;
		this.face(g, target, Math.round(fx), Math.round(fy), face, alpha);
		if (hurt > 0) {
			g.round(fx, fy, face, face, g.dpf(4), Theme.withAlpha(Theme.DANGER, Math.round(120 * alpha * hurt / 10.0F)));
		}

		// name and distance
		float tx = fx + face + g.dpf(10);
		float right = x + size.w() - pad;
		float nameY = y + pad + g.dpf(6);
		float distW = 0;
		if (this.distance.on()) {
			String d = String.format(Locale.GERMANY, "%.1f m", dist);
			distW = g.width(d, Fonts.SMALL) + g.dpf(8);
			g.textRight(d, Fonts.SMALL, right, nameY, Theme.withAlpha(HudStyle.LABEL, a255));
		}
		g.text(g.ellipsize(name, Fonts.BODY_B, right - tx - distW), Fonts.BODY_B, tx, nameY, Theme.withAlpha(0xFFF1F5F9, a255));

		// health bar: health, the trail of the last hit, then absorption in gold
		float barY = nameY + g.dpf(11);
		float barH = g.dpf(7);
		float barW = right - tx;
		float total = Math.max(max, health + absorption);
		float radius = barH / 2.0F;
		g.round(tx, barY, barW, barH, radius, Theme.withAlpha(0xFFFFFFFF, Math.round(26 * alpha)));
		float trailW = barW * Math.min(1.0F, this.trail / total);
		float healthW = barW * Math.min(1.0F, this.shown / total);
		if (trailW > healthW + 0.5F) {
			g.round(tx, barY, trailW, barH, radius, Theme.withAlpha(0xFFFFFFFF, Math.round(150 * alpha)));
		}
		if (healthW > 0.5F) {
			g.round(tx, barY, Math.max(barH, healthW), barH, radius, Theme.withAlpha(healthColor(health / max), a255));
		}
		if (absorption > 0) {
			float absW = barW * Math.min(1.0F, absorption / total);
			float ax = tx + Math.min(barW - absW, healthW);
			g.round(ax, barY, Math.max(barH, absW), barH, radius, Theme.withAlpha(Theme.GOLD, a255));
		}

		// numbers
		float rowY = barY + barH + g.dpf(10);
		int iconSize = g.dp(12);
		g.iconC("heart", tx + iconSize / 2.0F, rowY, iconSize, Theme.withAlpha(Theme.DANGER, a255));
		float hx = g.text(this.healthText(health + absorption), Fonts.SMALL_B, tx + iconSize + g.dpf(4), rowY, Theme.withAlpha(0xFFF1F5F9, a255));
		if (armor > 0) {
			float ax = hx + g.dpf(10);
			g.iconC("shield", ax + iconSize / 2.0F, rowY, iconSize, Theme.withAlpha(Theme.SKY, a255));
			g.text(String.valueOf(armor), Fonts.SMALL_B, ax + iconSize + g.dpf(4), rowY, Theme.withAlpha(0xFFF1F5F9, a255));
		}
		if (this.compare.on() && player != null) {
			float own = sample ? 18.0F : player.getHealth() + player.getAbsorptionAmount();
			float diff = own - (health + absorption);
			String label = diff > 2.0F ? "Vorteil" : diff < -2.0F ? "Nachteil" : "Gleich";
			int color = diff > 2.0F ? Theme.SUCCESS : diff < -2.0F ? Theme.DANGER : HudStyle.LABEL;
			float w = g.width(label, Fonts.TINY) + g.dpf(12);
			Rect chip = new Rect(right - w, rowY - g.dpf(8), w, g.dpf(16));
			g.round(chip, chip.h() / 2.0F, Theme.withAlpha(color, Math.round(40 * alpha)));
			g.textCenter(label, Fonts.TINY, chip.cx(), chip.cy(), Theme.withAlpha(color, a255));
		}
	}

	private String healthText(float points) {
		if (this.unit.index() == 0) {
			return String.format(Locale.GERMANY, "%.1f", points / 2.0F);
		}
		return String.format(Locale.GERMANY, "%.0f", points);
	}

	private static int healthColor(float ratio) {
		return ratio > 0.6F ? Theme.SUCCESS : ratio > 0.3F ? Theme.WARN : Theme.DANGER;
	}

	/** Moves the shown health towards the real value; the trail waits a moment, then follows. */
	private void animate(int id, float health) {
		long now = System.currentTimeMillis();
		float dt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
		this.lastFrame = now;
		if (id != this.shownId) {
			this.shownId = id;
			this.shown = health;
			this.trail = health;
			return;
		}
		if (health < this.shown - 0.01F && this.trail < this.shown) {
			this.trail = this.shown;
		}
		if (health < this.shown) {
			this.trailHold = now + 450L;
		}
		this.shown += (health - this.shown) * Math.min(1.0F, dt * 14.0F);
		if (now > this.trailHold) {
			this.trail += (this.shown - this.trail) * Math.min(1.0F, dt * 5.0F);
		}
		this.trail = Math.max(this.trail, this.shown);
	}

	private void face(Gfx g, @Nullable LivingEntity target, int x, int y, int size, float alpha) {
		if (target instanceof AbstractClientPlayer other) {
			PlayerFaceExtractor.extractRenderState(g.g, other.getSkin(), x, y, size, ARGB.white(alpha));
			return;
		}
		g.round(x, y, size, size, g.dpf(6), Theme.withAlpha(0xFFFFFFFF, Math.round(14 * alpha)));
		ItemStack egg = target == null ? ItemStack.EMPTY : SpawnEggItem.byId(target.getType()).map(holder -> new ItemStack(holder)).orElse(ItemStack.EMPTY);
		if (!egg.isEmpty() && alpha > 0.6F) {
			float s = size * 0.7F;
			g.item(egg, x + (size - s) / 2.0F, y + (size - s) / 2.0F, s);
		} else {
			g.iconC(target == null ? "user" : "skull", x + size / 2.0F, y + size / 2.0F, Math.round(size * 0.55F), Theme.withAlpha(HudStyle.LABEL, Math.round(255 * alpha)));
		}
	}
}
