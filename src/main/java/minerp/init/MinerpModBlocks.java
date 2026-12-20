/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.resources.ResourceLocation;

import minerp.block.*;

import minerp.MinerpMod;

public class MinerpModBlocks {
	public static final DeferredRegister.Blocks REGISTRY = DeferredRegister.createBlocks(MinerpMod.MODID);
	public static final DeferredBlock<Block> POWER_STATION = REGISTRY.register("power_station", () -> new GridBlock("power_station"));
	public static final DeferredBlock<Block> FUEL_GENERATOR = REGISTRY.register("fuel_generator", () -> new GridBlock("fuel_generator"));
	public static final DeferredBlock<Block> SOLAR_PANEL = REGISTRY.register("solar_panel", () -> new GridBlock("solar_panel"));
	public static final DeferredBlock<Block> GRID_BATTERY = REGISTRY.register("grid_battery", () -> new GridBlock("grid_battery"));
	public static final DeferredBlock<Block> POWER_PANEL = REGISTRY.register("power_panel", () -> new GridBlock("power_panel"));
	public static final DeferredBlock<Block> POWER_CABLE = REGISTRY.register("power_cable", () -> new PowerCable());
	public static final DeferredBlock<Block> POWER_POLE = REGISTRY.register("power_pole", () -> new GridBlock("power_pole"));
	public static final DeferredBlock<Block> TRANSFORMER = REGISTRY.register("transformer", () -> new GridBlock("transformer"));
	public static final DeferredBlock<Block> GOV_TERMINAL;
	public static final DeferredBlock<Block> BANKOMAT;
	public static final DeferredBlock<Block> SODA_MACHINE;
	public static final DeferredBlock<Block> ALUMINUM_ORE;
	public static final DeferredBlock<Block> ALUMINUM_BLOCK;
	public static final DeferredBlock<Block> COPPER_GRID_BLOCK;
	public static final DeferredBlock<Block> ALUMINIUM_GRID_BLOCK;
	public static final DeferredBlock<Block> COPPER_STAIRS;
	public static final DeferredBlock<Block> ALUMINIUM_STAIRS;
	public static final DeferredBlock<Block> COPPER_SLAB;
	public static final DeferredBlock<Block> ALUMINIUM_SLAB;
	public static final DeferredBlock<Block> COPPERLAMP;
	public static final DeferredBlock<Block> ALUMINIUMLAMP;
	public static final DeferredBlock<Block> COPPERDOUBLEWINDOW;
	public static final DeferredBlock<Block> ALUMINIUMDOUBLEWINDOW;
	public static final DeferredBlock<Block> COPPERWINDOW;
	public static final DeferredBlock<Block> ALUMINIUMWINDOW;
	public static final DeferredBlock<Block> COPPERFOURWINDOW;
	public static final DeferredBlock<Block> ALUMINIUMFOURWINDOW;
	public static final DeferredBlock<Block> COPPER_BOX;
	public static final DeferredBlock<Block> FRIDGE;
	public static final DeferredBlock<Block> ALUMINIUM_BOX;
	public static final DeferredBlock<Block> NOTE_BOUK;
	public static final DeferredBlock<Block> DESKTOP_PC;
	public static final DeferredBlock<Block> RESTART_BLOCK;
	public static final DeferredBlock<Block> METAL_RESTART_BLOCK;
	public static final DeferredBlock<Block> COPPER_TRASH_CAN;
	public static final DeferredBlock<Block> ALUMINUM_TRASH_CAN;
	public static final DeferredBlock<Block> BRIKET;
	public static final DeferredBlock<Block> SIGNAL_TOWER = REGISTRY.register("signal_tower", () -> new SignalBlock(false));
	public static final DeferredBlock<Block> SIGNAL_JAMMER = REGISTRY.register("signal_jammer", () -> new SignalBlock(true));
	public static final DeferredBlock<Block> LAYZON_WAREHOUSE = REGISTRY.register("layzon_warehouse", LayzonWarehouseBlock::new);
	public static final DeferredBlock<Block> POSTAMAT;
	public static final DeferredBlock<Block> SERVER_RACK;
	public static final DeferredBlock<Block> SHOP_STOCK;
	public static final DeferredBlock<Block> SHOP_SHELF;
	public static final DeferredBlock<Block> SHOP_REGISTER;
	public static final DeferredBlock<Block> SHOP_SELF;
	static {
		GOV_TERMINAL = REGISTRY.register("gov_terminal", GovTerminalBlock::new);
		BANKOMAT = REGISTRY.register("bankomat", BankomatBlock::new);
		SODA_MACHINE = REGISTRY.register("soda_machine", SodaMachineBlock::new);
		ALUMINUM_ORE = REGISTRY.register("aluminum_ore", AluminumOreBlock::new);
		ALUMINUM_BLOCK = REGISTRY.register("aluminum_block", AluminumBlockBlock::new);
		COPPER_GRID_BLOCK = REGISTRY.register("copper_grid_block", CopperGridBlockBlock::new);
		ALUMINIUM_GRID_BLOCK = REGISTRY.register("aluminium_grid_block", AluminiumGridBlockBlock::new);
		COPPER_STAIRS = REGISTRY.register("copper_stairs", CopperStairsBlock::new);
		ALUMINIUM_STAIRS = REGISTRY.register("aluminium_stairs", AluminiumStairsBlock::new);
		COPPER_SLAB = REGISTRY.register("copper_slab", CopperSlabBlock::new);
		ALUMINIUM_SLAB = REGISTRY.register("aluminium_slab", AluminiumSlabBlock::new);
		COPPERLAMP = REGISTRY.register("copperlamp", CopperlampBlock::new);
		ALUMINIUMLAMP = REGISTRY.register("aluminiumlamp", AluminiumlampBlock::new);
		COPPERDOUBLEWINDOW = REGISTRY.register("copperdoublewindow", CopperdoublewindowBlock::new);
		ALUMINIUMDOUBLEWINDOW = REGISTRY.register("aluminiumdoublewindow", AluminiumdoublewindowBlock::new);
		COPPERWINDOW = REGISTRY.register("copperwindow", CopperwindowBlock::new);
		ALUMINIUMWINDOW = REGISTRY.register("aluminiumwindow", AluminiumwindowBlock::new);
		COPPERFOURWINDOW = REGISTRY.register("copperfourwindow", CopperfourwindowBlock::new);
		ALUMINIUMFOURWINDOW = REGISTRY.register("aluminiumfourwindow", AluminiumfourwindowBlock::new);
		COPPER_BOX = REGISTRY.register("copper_box", CopperBoxBlock::new);
		FRIDGE = REGISTRY.register("fridge", FridgeBlock::new);
		ALUMINIUM_BOX = REGISTRY.register("aluminium_box", AluminiumBoxBlock::new);
		DESKTOP_PC = REGISTRY.register("desktop_pc", DesktopPcBlock::new);
		NOTE_BOUK = REGISTRY.register("notebook", NoteBoukBlock::new);
		RESTART_BLOCK = REGISTRY.register("restart_block", RestartBlockBlock::new);
		METAL_RESTART_BLOCK = REGISTRY.register("metal_restart_block", MetalRestartBlockBlock::new);
		COPPER_TRASH_CAN = REGISTRY.register("copper_trash_can", CopperTrashCanBlock::new);
		ALUMINUM_TRASH_CAN = REGISTRY.register("aluminum_trash_can", AluminumTrashCanBlock::new);
		BRIKET = REGISTRY.register("briket", BriketBlock::new);
		SERVER_RACK = REGISTRY.register("server_rack", minerp.block.ServerRackBlock::new);
		POSTAMAT = REGISTRY.register("postamat", PostamatBlock::new);
		SHOP_STOCK = REGISTRY.register("shop_stock", () -> new ShopBlock("shop_stock"));
		SHOP_SHELF = REGISTRY.register("shop_shelf", ShopBlock.Shelf::new);
		SHOP_REGISTER = REGISTRY.register("shop_register", () -> new ShopBlock("shop_register"));
		SHOP_SELF = REGISTRY.register("shop_self", () -> new ShopBlock("shop_self"));
		REGISTRY.addAlias(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "note_bouk"), ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "notebook"));
	}
	// Start of user code block custom blocks
	// End of user code block custom blocks
}