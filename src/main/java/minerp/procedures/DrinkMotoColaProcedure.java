package minerp.procedures;

import net.minecraft.world.entity.Entity;

import minerp.event.PlayerNeeds;

public class DrinkMotoColaProcedure {
	public static void execute(Entity entity) {
		PlayerNeeds.drink(entity,1);
	}
}