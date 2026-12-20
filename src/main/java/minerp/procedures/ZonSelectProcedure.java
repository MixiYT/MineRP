package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.network.MinerpModVariables;

public class ZonSelectProcedure {
	public static boolean execute(Entity entity) {
		if (entity == null)
			return false;
		if (entity.getData(MinerpModVariables.PLAYER_VARIABLES).BuyZon == true) {
			return true;
		}
		return false;
	}
}