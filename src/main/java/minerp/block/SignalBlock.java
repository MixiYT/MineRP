package minerp.block;

import minerp.data.CitySignal;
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

public final class SignalBlock extends Block {
	private final boolean jammer;

	public SignalBlock(boolean jammer) {
		super(Properties.of().sound(SoundType.METAL).strength(3,10).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
		this.jammer=jammer;
	}

	@Override
	protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
		super.onPlace(state,level,pos,old,moving);
		if(level instanceof ServerLevel world && !old.is(this))
			CitySignal.change(world,pos,jammer,true);
	}

	@Override
	protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
		if(level instanceof ServerLevel world && !next.is(this))
			CitySignal.change(world,pos,jammer,false);
		super.onRemove(state,level,pos,next,moving);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
		if(player instanceof ServerPlayer p)
			p.displayClientMessage(Component.literal(CitySignal.interact(p,pos,jammer)),true);
		return InteractionResult.SUCCESS;
	}
}
