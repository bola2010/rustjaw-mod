package dev.rustjaw.registry;

import dev.rustjaw.Rustjaw;
import dev.rustjaw.entity.RustjawEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class RustjawEntities {
	public static final ResourceKey<EntityType<?>> RUSTJAW_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Rustjaw.id("rustjaw"));

	// Hitbox stays player-sized so it can follow you through doors and 2-high tunnels;
	// the model itself renders taller (it hunches under low ceilings).
	public static final EntityType<RustjawEntity> RUSTJAW = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		RUSTJAW_KEY,
		EntityType.Builder.<RustjawEntity>of(RustjawEntity::new, MobCategory.MONSTER)
			.sized(0.85F, 1.95F)
			.eyeHeight(1.8F)
			.fireImmune()
			.clientTrackingRange(10)
			.build(RUSTJAW_KEY)
	);

	private RustjawEntities() {
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(RUSTJAW, RustjawEntity.createAttributes());
	}
}
