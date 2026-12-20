package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.network.MinerpModVariables;

public class PayCashProcedure {
	public static void execute(Entity entity) {
		if (entity == null)
			return;
		{
			MinerpModVariables.PlayerVariables _vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
			_vars.PayCard = false;
			_vars.markSyncDirty();
		}
	}
}