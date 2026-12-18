package maxim.training.client.mods.list;

import maxim.training.client.mods.ClientMod;
import maxim.training.client.mods.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;

/** More hit particles on every hit that really lands, so each hit feels and looks clear. Only you see them. */
public final class HitParticlesMod extends ClientMod {
	private static HitParticlesMod instance;

	private final Setting.Slider amount;
	private final Setting.Bool crit;
	private final Setting.Bool magic;

	public HitParticlesMod() {
		super("hit_particles", "Treffer-Partikel", "sparkles", Category.PVP, false,
			"Mehr Partikel bei jedem Treffer, der wirklich trifft. So siehst du sofort, ob dein Schlag gesessen hat.");
		this.amount = this.slider("amount", "Menge", "Wie viele Partikel pro Treffer", 2.0F, 1.0F, 6.0F, 1.0F, "×");
		this.crit = this.bool("crit", "Krit-Partikel", "Sterne wie bei einem kritischen Treffer, bei jedem Treffer", true);
		this.magic = this.bool("magic", "Schärfe-Partikel", "Blaue Funken wie bei einem verzauberten Schwert", false);
		instance = this;
	}

	/** A hit of the player landed on {@code target}. */
	public static void onLanded(LivingEntity target) {
		HitParticlesMod mod = instance;
		if (mod == null || !mod.enabled()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		int n = Math.round(mod.amount.value());
		for (int i = 0; i < n; i++) {
			if (mod.crit.on()) {
				mc.particleEngine.createTrackingEmitter(target, ParticleTypes.CRIT);
			}
			if (mod.magic.on()) {
				mc.particleEngine.createTrackingEmitter(target, ParticleTypes.ENCHANTED_HIT);
			}
		}
	}
}
