package minerp.procedures;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;

public class LapicDaggerPriUdariePoSushchnostiInstrumientomProcedure {
	public static void execute(Entity entity, Entity sourceentity) {
		if (entity == null || sourceentity == null)
			return;
		if (Math.random() <= 0.5) {
			if (sourceentity instanceof Player _player)
				_player.giveExperiencePoints((int) (Math.random() * 3));
		} else {
			if (Math.random() <= 0.9) {
				entity.setTicksFrozen(20);
			} else {
				if (sourceentity instanceof Player _player)
					_player.giveExperiencePoints(-((int) (Math.random() * 3)));
			}
		}
	}
}