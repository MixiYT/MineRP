package minerp.event;

import java.util.Set;
import minerp.MinerpMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber
public final class MilitaryRules {
	private static final Set<String> CIVIL=Set.of(
		"power_station","fuel_generator","solar_panel","grid_battery","power_panel","power_cable",
		"power_pole","transformer","signal_tower","signal_jammer","layzon_warehouse","gov_terminal",
		"soda_machine","fridge","copper_trash_can","aluminum_trash_can","postamat","shop_stock",
		"shop_shelf","shop_register","shop_self","pulse_key","surveyor","home_key","door_lock",
		"sealed_parcel","passport","courier_bag","bandage","big_medkit","adrenalin");

	private static boolean disabled(ResourceLocation id) {
		return id.getNamespace().equals(MinerpMod.MODID) && CIVIL.contains(id.getPath());
	}

	@SubscribeEvent
	public static void block(PlayerInteractEvent.RightClickBlock event) {
		if(!MinerpMod.MILITARY) return;
		var block=event.getLevel().getBlockState(event.getPos()).getBlock();
		if(disabled(BuiltInRegistries.BLOCK.getKey(block)) || disabled(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem())))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void item(PlayerInteractEvent.RightClickItem event) {
		if(MinerpMod.MILITARY && disabled(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem())))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void entity(PlayerInteractEvent.EntityInteract event) {
		if(MinerpMod.MILITARY && disabled(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem())))
			event.setCanceled(true);
	}
}
