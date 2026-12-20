package minerp.block;

import minerp.block.entity.FridgeEntity;
import minerp.data.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import static net.minecraft.world.level.block.state.properties.DoubleBlockHalf.*;

public final class FridgeBlock extends Block implements EntityBlock {
	public FridgeBlock() {
		super(Properties.of().sound(SoundType.METAL).strength(2,10).pushReaction(PushReaction.BLOCK));
		registerDefaultState(stateDefinition.any().setValue(DOUBLE_BLOCK_HALF,LOWER).setValue(HORIZONTAL_FACING,Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
		builder.add(DOUBLE_BLOCK_HALF,HORIZONTAL_FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		var top=context.getClickedPos().above();
		if(context.getLevel().isOutsideBuildHeight(top) || !context.getLevel().getBlockState(top).canBeReplaced(context)) return null;
		return defaultBlockState().setValue(HORIZONTAL_FACING,context.getHorizontalDirection().getOpposite());
	}

	@Override
	public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack) {
		world.setBlockAndUpdate(pos.above(),state.setValue(DOUBLE_BLOCK_HALF,UPPER));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos,BlockState state) {
		return state.getValue(DOUBLE_BLOCK_HALF)==LOWER?new FridgeEntity(pos,state):null;
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player player,BlockHitResult hit) {
		if(player instanceof ServerPlayer p) {
			var base=state.getValue(DOUBLE_BLOCK_HALF)==UPPER?pos.below():pos;
			if(!PowerGrid.powered(p.serverLevel(),base)) p.displayClientMessage(Component.literal("Холодильник без питания"),true);
			else if(world.getBlockEntity(base) instanceof FridgeEntity fridge) p.openMenu(fridge);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void onRemove(BlockState state,Level world,BlockPos pos,BlockState next,boolean moving) {
		if(next.is(this) && state.getValue(DOUBLE_BLOCK_HALF)==next.getValue(DOUBLE_BLOCK_HALF)) return;
		boolean lower=state.getValue(DOUBLE_BLOCK_HALF)==LOWER;
		if(!world.isClientSide) {
			if(lower && world.getBlockEntity(pos) instanceof FridgeEntity fridge)
				Containers.dropContents(world,pos,fridge);
			var other=lower?pos.above():pos.below();
			var sibling=world.getBlockState(other);
			if(sibling.is(this) && sibling.getValue(DOUBLE_BLOCK_HALF)!=(lower?LOWER:UPPER))
				world.removeBlock(other,false);
		}
		super.onRemove(state,world,pos,next,moving);
	}
}
