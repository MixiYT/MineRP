package minerp.block.entity;

import minerp.data.PowerGrid;
import minerp.init.MinerpModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FridgeEntity extends BaseContainerBlockEntity {
	private NonNullList<ItemStack> items=NonNullList.withSize(27,ItemStack.EMPTY);

	public FridgeEntity(BlockPos pos,BlockState state) {
		super(MinerpModBlockEntities.FRIDGE.get(),pos,state);
	}

	@Override protected NonNullList<ItemStack> getItems() { return items; }
	@Override protected void setItems(NonNullList<ItemStack> stacks) { items=stacks; }
	@Override public int getContainerSize() { return items.size(); }
	@Override protected Component getDefaultName() { return Component.translatable("block.minerp.fridge"); }
	@Override protected ChestMenu createMenu(int id,Inventory inv) { return ChestMenu.threeRows(id,inv,this); }

	@Override
	public boolean stillValid(Player player) {
		return super.stillValid(player) && (!(level instanceof ServerLevel world) || PowerGrid.poweredStable(world,worldPosition));
	}

	@Override
	protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
		super.loadAdditional(tag,lookup);
		items.clear();
		ContainerHelper.loadAllItems(tag,items,lookup);
	}

	@Override
	protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
		super.saveAdditional(tag,lookup);
		ContainerHelper.saveAllItems(tag,items,lookup);
	}
}
