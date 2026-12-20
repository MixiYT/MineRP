package minerp.block;

import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;

public final class PowerCable extends GridBlock {
	public PowerCable() { super("power_cable"); }

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
		for(var property:PipeBlock.PROPERTY_BY_DIRECTION.values()) builder.add(property);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		var state=defaultBlockState();
		for(var d:Direction.values())
			state=state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),
					context.getLevel().getBlockState(context.getClickedPos().relative(d)).getBlock() instanceof GridBlock);
		return state;
	}

	@Override
	protected BlockState updateShape(BlockState state,Direction d,BlockState neighbor,LevelAccessor world,BlockPos pos,BlockPos other) {
		return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),neighbor.getBlock() instanceof GridBlock);
	}

	@Override
	protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) {
		var shape=box(6,6,6,10,10,10);
		for(var d:Direction.values()) if(state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) {
			int x=d.getStepX()*6,y=d.getStepY()*6,z=d.getStepZ()*6;
			shape=Shapes.or(shape,box(6+Math.min(x,0),6+Math.min(y,0),6+Math.min(z,0),
					10+Math.max(x,0),10+Math.max(y,0),10+Math.max(z,0)));
		}
		return shape;
	}
}
