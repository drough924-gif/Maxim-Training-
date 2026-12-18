package maxim.training.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import maxim.training.client.mods.list.GraphicsMods;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** "Trank-Partikel": skips the effect swirls of your own player; this branch only runs on the client side. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@WrapOperation(
		method = "tickEffects",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V")
	)
	private void maximtraining$effectParticle(Level level, ParticleOptions particle, double x, double y, double z, double xa, double ya, double za,
		Operation<Void> original) {
		if (!GraphicsMods.PotionParticles.hides((LivingEntity) (Object) this)) {
			original.call(level, particle, x, y, z, xa, ya, za);
		}
	}
}
