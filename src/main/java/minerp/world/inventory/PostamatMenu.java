package minerp.world.inventory;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.Container;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;

import minerp.init.MinerpModMenus;
import minerp.data.MinerpNetworkData;

public class PostamatMenu extends AbstractContainerMenu {
	private final Container lockerContainer;
	public final BlockPos pos;
	public final String initialName;

	public PostamatMenu(int id, Inventory inv, FriendlyByteBuf extraData) {
		super(MinerpModMenus.POSTAMAT.get(), id);
		BlockPos readPos = BlockPos.ZERO;
		String readName = "Postamat";
		if (extraData != null) {
			readPos = extraData.readBlockPos();
			if (extraData.readableBytes() > 0) {
				readName = extraData.readUtf();
			}
		}
		this.pos = readPos;
		this.initialName = readName;

		if (inv.player instanceof ServerPlayer serverPlayer) {
			MinerpNetworkData data = MinerpNetworkData.get(serverPlayer.server);
			NonNullList<ItemStack> locker = data.getLocker(serverPlayer.level(), this.pos, serverPlayer.getUUID());
			this.lockerContainer = new Container() {
				@Override
				public int getContainerSize() {
					return MinerpNetworkData.POSTAMAT_SLOTS;
				}

				@Override
				public boolean isEmpty() {
					return locker.stream().allMatch(ItemStack::isEmpty);
				}

				@Override
				public ItemStack getItem(int slot) {
					return locker.get(slot);
				}

				@Override
				public ItemStack removeItem(int slot, int amount) {
					ItemStack stack = locker.get(slot);
					if (stack.isEmpty())
						return ItemStack.EMPTY;
					ItemStack split = stack.split(amount);
					if (stack.isEmpty())
						locker.set(slot, ItemStack.EMPTY);
					setChanged();
					return split;
				}

				@Override
				public ItemStack removeItemNoUpdate(int slot) {
					ItemStack stack = locker.get(slot);
					if (stack.isEmpty())
						return ItemStack.EMPTY;
					locker.set(slot, ItemStack.EMPTY);
					return stack;
				}

				@Override
				public void setItem(int slot, ItemStack stack) {
					locker.set(slot, stack);
					setChanged();
				}

				@Override
				public void setChanged() {
					data.setDirty();
				}

				@Override
				public boolean stillValid(Player p) {
					return true;
				}

				@Override
				public void clearContent() {
					for (int i = 0; i < locker.size(); i++)
						locker.set(i, ItemStack.EMPTY);
					setChanged();
				}
			};
		} else {
			this.lockerContainer = new SimpleContainer(MinerpNetworkData.POSTAMAT_SLOTS);
		}

		// 3 rows of 9 Postamat slots (shifted down slightly for rename bar)
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(this.lockerContainer, col + row * 9, 8 + col * 18, 36 + row * 18) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return false; // Pick-up only locker
					}
				});
			}
		}

		// Player inventory
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 102 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(inv, col, 8 + col * 18, 160));
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem())
			return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		if (index < MinerpNetworkData.POSTAMAT_SLOTS) {
			if (!this.moveItemStackTo(stack, MinerpNetworkData.POSTAMAT_SLOTS, this.slots.size(), true))
				return ItemStack.EMPTY;
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty())
			slot.setByPlayer(ItemStack.EMPTY);
		else
			slot.setChanged();
		return copy;
	}
}
