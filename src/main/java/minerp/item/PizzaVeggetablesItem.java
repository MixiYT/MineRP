package minerp.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.food.FoodProperties;

public class PizzaVeggetablesItem extends Item {
	public PizzaVeggetablesItem() {
		super(new Item.Properties().stacksTo(8).food((new FoodProperties.Builder()).nutrition(3).saturationModifier(0.4f).alwaysEdible().build()));
	}
}