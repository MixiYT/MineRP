package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.init.MinerpModItems;
import minerp.AtmHelper;

public class Buy1Procedure {
	public static void execute(Entity entity) {
		AtmHelper.purchaseItem(entity, MinerpModItems.BOTTLE_WATER.get(), 1, 10L);
	}
}
