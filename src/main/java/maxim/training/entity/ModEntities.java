package maxim.training.entity;

import maxim.training.MaximTraining;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final EntityType<TrainingBot> TRAINING_BOT = register("training_bot",
		EntityType.Builder.<TrainingBot>of((type, level) -> TrainingBot.factory.create(type, level), MobCategory.MISC)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.updateInterval(2)
			.noSave()
			.noSummon()
			.noLootTable());

	public static final EntityType<AimTargetEntity> AIM_TARGET = register("aim_target",
		EntityType.Builder.<AimTargetEntity>of(AimTargetEntity::new, MobCategory.MISC)
			.sized(0.5F, 0.5F)
			.clientTrackingRange(4)
			.updateInterval(20)
			.noSave()
			.noSummon()
			.noLootTable());

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MaximTraining.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(TRAINING_BOT, TrainingBot.createAttributes());
	}
}
