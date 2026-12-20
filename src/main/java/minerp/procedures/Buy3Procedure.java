package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.init.MinerpModItems;
import minerp.AtmHelper;

public class Buy3Procedure {
	public static void execute(Entity entity) {
		AtmHelper.purchaseItem(entity, MinerpModItems.MOTOCOLA.get(), 1, 100L);
	}
}
