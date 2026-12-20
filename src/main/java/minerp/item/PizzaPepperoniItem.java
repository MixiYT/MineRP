package minerp.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.food.FoodProperties;

public class PizzaPepperoniItem extends Item {
	public PizzaPepperoniItem() {
		super(new Item.Properties().stacksTo(8).food((new FoodProperties.Builder()).nutrition(4).saturationModifier(0.5f).alwaysEdible().build()));
	}
}