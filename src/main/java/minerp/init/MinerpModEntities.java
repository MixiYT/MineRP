/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.Registries;

import minerp.entity.MegaPearlProjectileEntity;
import minerp.entity.DiaPearlProjectileEntity;

import minerp.MinerpMod;

public class MinerpModEntities {
	public static final DeferredRegister<EntityType<?>> REGISTRY = DeferredRegister.create(Registries.ENTITY_TYPE, MinerpMod.MODID);
	public static final DeferredHolder<EntityType<?>, EntityType<DiaPearlProjectileEntity>> DIA_PEARL_PROJECTILE = register("dia_pearl_projectile",
			EntityType.Builder.<DiaPearlProjectileEntity>of(DiaPearlProjectileEntity::new, MobCategory.MISC).setShouldReceiveVelocityUpdates(true).setTrackingRange(64).setUpdateInterval(1).sized(0.5f, 0.5f));
	public static final DeferredHolder<EntityType<?>, EntityType<MegaPearlProjectileEntity>> MEGA_PEARL_PROJECTILE = register("mega_pearl_projectile",
			EntityType.Builder.<MegaPearlProjectileEntity>of(MegaPearlProjectileEntity::new, MobCategory.MISC).setShouldReceiveVelocityUpdates(true).setTrackingRange(64).setUpdateInterval(1).sized(0.5f, 0.5f));

	// Start of user code block custom entities
	// End of user code block custom entities
	private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String registryname, EntityType.Builder<T> entityTypeBuilder) {
		return REGISTRY.register(registryname, () -> (EntityType<T>) entityTypeBuilder.build(registryname));
	}
}