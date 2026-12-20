package minerp.block;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import minerp.world.inventory.NotebukScreenMenu;
import minerp.network.LaptopSyncMessage;

import com.google.common.collect.ImmutableMap;
import io.netty.buffer.Unpooled;

import minerp.block.entity.LaptopBattery;
import minerp.data.DeviceCharge;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public class NoteBoukBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
	@Override
	public BlockEntity newBlockEntity(BlockPos pos,BlockState state) {
		return new LaptopBattery(pos,state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
		if(!(level instanceof ServerLevel server)) return null;
		return (world,pos,current,entity)->{
			if(entity instanceof LaptopBattery battery) battery.update(server);
		};
	}

	@Override
	public void setPlacedBy(Level world,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,ItemStack item) {
		super.setPlacedBy(world,pos,state,placer,item);
		if(world.getBlockEntity(pos) instanceof LaptopBattery battery) {
			battery.charge=DeviceCharge.read(item);
			battery.setChanged();
		}
	}

	@Override
	public java.util.List<ItemStack> getDrops(BlockState state,LootParams.Builder params) {
		var drops=super.getDrops(state,params);
		if(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof LaptopBattery battery && battery.charge<DeviceCharge.FULL)
			for(var item:drops) if(item.is(asItem())) DeviceCharge.write(item,battery.charge);
		return drops;
	}
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	private final ImmutableMap<BlockState, VoxelShape> shapes = this.makeShapes();

	public NoteBoukBlock() {
		super(BlockBehaviour.Properties.of().sound(SoundType.METAL).strength(1f, 10f).noOcclusion().isRedstoneConductor((bs, br, bp) -> false));
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
	}

	private ImmutableMap<BlockState, VoxelShape> makeShapes() {
		return this.getShapeForEachState(state -> {
			if (!state.getValue(OPEN))
				return state.getValue(FACING).getAxis() == Direction.Axis.Z ? box(2, 0, 3, 14, 2, 13) : box(3, 0, 2, 13, 2, 14);
			return switch (state.getValue(FACING)) {
				case NORTH -> Shapes.or(box(2, 0, 3, 14, 1, 13), box(2, 1, 12, 14, 9, 13));
				case EAST -> Shapes.or(box(3, 0, 2, 13, 1, 14), box(3, 1, 2, 4, 9, 14));
				case WEST -> Shapes.or(box(3, 0, 2, 13, 1, 14), box(12, 1, 2, 13, 9, 14));
				default -> Shapes.or(box(2, 0, 3, 14, 1, 13), box(2, 1, 3, 14, 9, 4));
			};
		});
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return shapes.get(state);
	}

	@Override
	public VoxelShape getVisualShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING, OPEN);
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
	public InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player entity, BlockHitResult hit) {
		if (entity instanceof ServerPlayer player) {
			if (!state.getValue(OPEN) || player.isShiftKeyDown()) {
				world.setBlockAndUpdate(pos, state.cycle(OPEN));
				world.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON, net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, state.getValue(OPEN) ? 0.7f : 1.2f);
				return InteractionResult.SUCCESS;
			}
			if(world.getBlockEntity(pos) instanceof LaptopBattery battery && !DeviceCharge.ready(player,battery.charge))
				return InteractionResult.SUCCESS;
			LaptopSyncMessage.sendToPlayer(player);
			player.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.translatable("block.minerp.notebook");
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player p) {
					return new NotebukScreenMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos));
				}
			}, pos);
		}
		return InteractionResult.SUCCESS;
	}
}