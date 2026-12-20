package minerp.item.inventory;

import net.neoforged.neoforge.items.ComponentItemHandler;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;

import minerp.world.inventory.BackpackMenu;

import minerp.item.SmallBackpackItem;

import javax.annotation.Nonnull;

@EventBusSubscriber
public class SmallBackpackInventoryCapability extends ComponentItemHandler {
	@SubscribeEvent
	public static void onItemDropped(ItemTossEvent event) {
		if (event.getEntity().getItem().getItem() instanceof SmallBackpackItem) {
			Player player = event.getPlayer();
			if (player.containerMenu instanceof BackpackMenu)
				player.closeContainer();
		}
	}

	public SmallBackpackInventoryCapability(MutableDataComponentHolder parent) {
		this(parent, 19);
	}

	public SmallBackpackInventoryCapability(MutableDataComponentHolder parent, int size) {
		super(parent, DataComponents.CONTAINER, size);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (minerp.data.Delivery.marker(getStackInSlot(slot)).getInt("side") > 1) return ItemStack.EMPTY;
		return super.extractItem(slot, amount, simulate);
	}

	@Override
	public int getSlotLimit(int slot) {
		return 64;
	}

	@Override
	public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
		return minerp.data.Delivery.marker(stack).getInt("side") <= 1 && !(stack.getItem() instanceof SmallBackpackItem) && super.isItemValid(slot, stack);
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return super.getStackInSlot(slot).copy();
	}
}