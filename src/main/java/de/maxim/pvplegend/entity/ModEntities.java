package de.maxim.pvplegend.entity;

import de.maxim.pvplegend.PvpLegend;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	public static final ResourceKey<EntityType<?>> BOT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, PvpLegend.id("bot"));

	/** Player-sized training bot. Never saved to disk, cannot be summoned with commands. */
	public static final EntityType<PvpBot> BOT = EntityType.Builder.<PvpBot>of(PvpBot::new, MobCategory.MISC)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.updateInterval(2)
			.noSave()
			.noSummon()
			.build(BOT_KEY);

	private ModEntities() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.ENTITY_TYPE, BOT_KEY, BOT);
		FabricDefaultAttributeRegistry.register(BOT, PvpBot.createAttributes());
	}
}
