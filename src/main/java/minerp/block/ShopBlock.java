package minerp.block;

import minerp.block.entity.ShopShelfEntity;
import minerp.data.ShopData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class ShopBlock extends Block {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public final String kind;
	private final VoxelShape outline;

	public ShopBlock(String kind) {
		super(Properties.of().sound(SoundType.METAL).strength(2, 10).noOcclusion().pushReaction(PushReaction.BLOCK));
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		outline = switch (kind) {
			case "shop_register" -> Shapes.or(box(1,0,1,15,5,15), box(2,5,2,14,13,14));
			case "shop_self" -> box(1,0,1,15,16,15);
			default -> Shapes.block();
		};
	}

	@Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return outline;
	}

	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override public BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override public BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (placer instanceof ServerPlayer player) ShopData.place(player, pos, kind);
	}

	@Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
		if (!replacement.is(this) && level instanceof ServerLevel server) ShopData.remove(server, pos);
		super.onRemove(state, level, pos, replacement, moving);
	}

	@Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) ShopData.open(serverPlayer, pos);
		return InteractionResult.SUCCESS;
	}

	public static void display(ServerLevel level, BlockPos pos, ItemStack sample) {
		if (level.getBlockEntity(pos) instanceof ShopShelfEntity shelf) shelf.show(sample);
	}

	public static final class Shelf extends ShopBlock implements EntityBlock {
		public Shelf() { super("shop_shelf"); }

		@Override public ShopShelfEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new ShopShelfEntity(pos, state);
		}
	}
}
