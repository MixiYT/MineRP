package minerp.init;

import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(Dist.CLIENT)
public final class ClothingColors {
	private ClothingColors() {
	}

	@SubscribeEvent
	public static void inventory(RegisterColorHandlersEvent.Item event) {
		event.register((stack, layer) -> layer == 0 ? DyedItemColor.getOrDefault(stack, -1) : -1, UrbanClothing.dyeableItems());
	}
}
