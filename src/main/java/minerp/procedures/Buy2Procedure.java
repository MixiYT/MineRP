package minerp.procedures;

import net.minecraft.world.item.Item;
import net.minecraft.world.entity.Entity;

import minerp.init.MinerpModItems;
import minerp.AtmHelper;

public class Buy2Procedure {
	public static void execute(Entity entity) {
		Item chips = Math.random() > 0.5 ? MinerpModItems.CHIPS.get() : MinerpModItems.CHIPS_ONION.get();
		AtmHelper.purchaseItem(entity, chips, 1, 50L);
	}
}
