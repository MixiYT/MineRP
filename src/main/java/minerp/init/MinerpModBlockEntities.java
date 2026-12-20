/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;

import minerp.block.entity.CopperTrashCanBlockEntity;
import minerp.block.entity.CopperBoxBlockEntity;
import minerp.block.entity.AluminumTrashCanBlockEntity;
import minerp.block.entity.AluminiumBoxBlockEntity;

import minerp.MinerpMod;

@EventBusSubscriber
public class MinerpModBlockEntities {
	public static final DeferredRegister<BlockEntityType<?>> REGISTRY = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MinerpMod.MODID);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperBoxBlockEntity>> COPPER_BOX = register("copper_box", MinerpModBlocks.COPPER_BOX, CopperBoxBlockEntity::new);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AluminiumBoxBlockEntity>> ALUMINIUM_BOX = register("aluminium_box", MinerpModBlocks.ALUMINIUM_BOX, AluminiumBoxBlockEntity::new);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperTrashCanBlockEntity>> COPPER_TRASH_CAN = register("copper_trash_can", MinerpModBlocks.COPPER_TRASH_CAN, CopperTrashCanBlockEntity::new);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AluminumTrashCanBlockEntity>> ALUMINUM_TRASH_CAN = register("aluminum_trash_can", MinerpModBlocks.ALUMINUM_TRASH_CAN, AluminumTrashCanBlockEntity::new);

	// Start of user code block custom block entities
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<minerp.block.entity.FridgeEntity>> FRIDGE = register("fridge", MinerpModBlocks.FRIDGE, minerp.block.entity.FridgeEntity::new);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<minerp.block.entity.LaptopBattery>> LAPTOP_BATTERY = register("laptop_battery", MinerpModBlocks.NOTE_BOUK, minerp.block.entity.LaptopBattery::new);
	public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<minerp.block.entity.ShopShelfEntity>> SHOP_SHELF = register("shop_shelf", MinerpModBlocks.SHOP_SHELF, minerp.block.entity.ShopShelfEntity::new);
	// End of user code block custom block entities
	private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> register(String registryname, DeferredHolder<Block, Block> block, BlockEntityType.BlockEntitySupplier<T> supplier) {
		return REGISTRY.register(registryname, () -> BlockEntityType.Builder.of(supplier, block.get()).build(null));
	}

	@SubscribeEvent
	public static void registerCapabilities(RegisterCapabilitiesEvent event) {
		event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, COPPER_BOX.get(), SidedInvWrapper::new);
		event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ALUMINIUM_BOX.get(), SidedInvWrapper::new);
		event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, COPPER_TRASH_CAN.get(), SidedInvWrapper::new);
		event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ALUMINUM_TRASH_CAN.get(), SidedInvWrapper::new);
	}
}