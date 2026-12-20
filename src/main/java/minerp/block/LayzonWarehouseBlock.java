package minerp.block;

import minerp.data.Delivery;
import minerp.data.MinerpNetworkData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class LayzonWarehouseBlock extends Block {
	public LayzonWarehouseBlock() {
		super(Properties.of().sound(SoundType.METAL).strength(3,10));
	}

	@Override
	protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
		super.onPlace(state,level,pos,old,moving);
		if(level instanceof ServerLevel world && !old.is(this))
			MinerpNetworkData.get(world.getServer()).warehouse(level,pos,true);
	}

	@Override
	protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
		if(level instanceof ServerLevel world && !next.is(this))
			MinerpNetworkData.get(world.getServer()).warehouse(level,pos,false);
		super.onRemove(state,level,pos,next,moving);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
		if(player instanceof ServerPlayer courier)
			courier.displayClientMessage(Component.literal(Delivery.collect(courier,MinerpNetworkData.warehouseKey(level,pos))),true);
		return InteractionResult.SUCCESS;
	}
}
