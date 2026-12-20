package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.init.MinerpModItems;
import minerp.AtmHelper;

public class Buy4Procedure {
	public static void execute(Entity entity) {
		AtmHelper.purchaseItem(entity, MinerpModItems.CHOCOLATE.get(), 1, 150L);
	}
}
