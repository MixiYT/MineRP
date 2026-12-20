package minerp.block;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import minerp.world.inventory.PostamatMenu;
import minerp.data.MinerpNetworkData;

import io.netty.buffer.Unpooled;

public class PostamatBlock extends Block {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

	public PostamatBlock() {
		super(BlockBehaviour.Properties.of().sound(SoundType.METAL).strength(2.0f, 10f));
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context);
		if (state == null)
			return null;
		return state.setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	public BlockState rotate(BlockState state, Rotation rot) {
		return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
	}

	public BlockState mirror(BlockState state, Mirror mirrorIn) {
		return state.rotate(mirrorIn.getRotation(state.getValue(FACING)));
	}

	@Override
	public void setPlacedBy(Level world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(world, pos, state, placer, stack);
		if (world instanceof ServerLevel sl) {
			MinerpNetworkData.get(sl.getServer()).registerCluster(world, pos);
		}
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player entity, BlockHitResult hit) {
		if (entity instanceof ServerPlayer player) {
			MinerpNetworkData data = MinerpNetworkData.get(player.server);
			MinerpNetworkData.PostamatCluster cluster = data.registerCluster(world, pos);
			String label = cluster.displayLabel();
			player.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.literal(label);
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player p) {
					FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
					buf.writeBlockPos(pos);
					buf.writeUtf(cluster.customName == null ? "Postamat" : cluster.customName);
					return new PostamatMenu(id, inventory, buf);
				}
			}, buf -> {
				buf.writeBlockPos(pos);
				buf.writeUtf(cluster.customName == null ? "Postamat" : cluster.customName);
			});
		}
		return InteractionResult.SUCCESS;
	}
}
