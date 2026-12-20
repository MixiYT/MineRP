package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.network.MinerpModVariables;

public class LrubProcedure {
	public static String execute(Entity entity) {
		if (entity == null)
			return "";
		return entity.getData(MinerpModVariables.PLAYER_VARIABLES).LRub + " LR";
	}
}