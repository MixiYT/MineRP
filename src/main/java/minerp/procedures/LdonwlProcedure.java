package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.network.MinerpModVariables;

public class LdonwlProcedure {
	public static boolean execute(Entity entity) {
		if (entity == null)
			return false;
		if (entity.getData(MinerpModVariables.PLAYER_VARIABLES).BuyBank == true) {
			return true;
		}
		return false;
	}
}