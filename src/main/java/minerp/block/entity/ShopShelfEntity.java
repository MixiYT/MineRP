package minerp.block.entity;

import minerp.init.MinerpModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ShopShelfEntity extends BlockEntity {
	private ItemStack sample = ItemStack.EMPTY;

	public ShopShelfEntity(BlockPos pos, BlockState state) {
		super(MinerpModBlockEntities.SHOP_SHELF.get(), pos, state);
	}

	public ItemStack sample() { return sample; }

	public void show(ItemStack stack) {
		// The shelf is visual only. Never copy inventories or private data from merchandise.
		sample = stack.isEmpty() ? ItemStack.EMPTY : new ItemStack(stack.getItem());
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
		super.saveAdditional(tag, lookup);
		if (!sample.isEmpty()) tag.put("sample", sample.save(lookup));
	}

	@Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
		super.loadAdditional(tag, lookup);
		sample = ItemStack.parseOptional(lookup, tag.getCompound("sample"));
	}

	@Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
		return saveWithoutMetadata(lookup);
	}

	@Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
