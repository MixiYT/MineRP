package minerp.procedures;

import net.neoforged.neoforge.items.ItemHandlerHelper;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;

import minerp.network.MinerpModVariables;

import minerp.init.MinerpModItems;

public class Lrotnat100Procedure {
	public static void execute(Entity entity) {
		if (entity == null)
			return;
		if (hasEntityInInventory(entity, new ItemStack(MinerpModItems.SMARTPHONE.get())) || hasEntityInInventory(entity, new ItemStack(MinerpModItems.BANK_CARD.get()))
				|| hasEntityInInventory(entity, new ItemStack(MinerpModItems.CLASSIC_BANK_CARD.get()))) {
			if (entity.getData(MinerpModVariables.PLAYER_VARIABLES).LRub >= 100) {
				{
					MinerpModVariables.PlayerVariables _vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
					_vars.LRub = entity.getData(MinerpModVariables.PLAYER_VARIABLES).LRub - 100;
					_vars.markSyncDirty();
				}
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(MinerpModItems.LR_100.get()).copy();
					_setstack.setCount(1);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
			}
		}
	}

	private static boolean hasEntityInInventory(Entity entity, ItemStack itemstack) {
		if (entity instanceof Player player)
			return player.getInventory().contains(stack -> !stack.isEmpty() && ItemStack.isSameItem(stack, itemstack));
		return false;
	}
}