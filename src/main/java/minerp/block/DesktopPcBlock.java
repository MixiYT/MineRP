package minerp.block;

import io.netty.buffer.Unpooled;
import minerp.data.PowerGrid;
import minerp.network.LaptopSyncMessage;
import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class DesktopPcBlock extends Block {
	public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;

	public DesktopPcBlock() {
		super(Properties.of().sound(SoundType.METAL).strength(2,8).noOcclusion());
		registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());
	}

	@Override
	public BlockState rotate(BlockState state,Rotation rotation) {
		return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState state,Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player entity,BlockHitResult hit) {
		if(entity instanceof ServerPlayer player) {
			if(!PowerGrid.powered(player.serverLevel(),pos)) {
				player.displayClientMessage(Component.translatable("gui.minerp.desktop_pc.unpowered"),true);
				return InteractionResult.SUCCESS;
			}
			LaptopSyncMessage.sendToPlayer(player);
			player.openMenu(new SimpleMenuProvider((id,inventory,p)->new NotebukScreenMenu(id,inventory,
					new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos).writeBoolean(true)),getName()),
					buf->buf.writeBlockPos(pos).writeBoolean(true));
		}
		return InteractionResult.SUCCESS;
	}
}
