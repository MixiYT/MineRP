package minerp.block;

import minerp.data.PowerGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class GridBlock extends Block {
	public final String kind;
	public GridBlock(String kind) {
		super(Properties.of().sound(SoundType.METAL).strength(3,10).noOcclusion()
				.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
		this.kind=kind;
	}

	@Override
	protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx) {
		return switch(kind) {
			case "solar_panel" -> box(0,0,0,16,6,16);
			case "power_panel" -> box(1,0,1,15,16,15);
			case "power_pole" -> Shapes.or(box(4,0,4,12,3,12),box(6,3,6,10,16,10),box(0,11,6,16,13,10));
			default -> Shapes.block();
		};
	}

	@Override
	protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
		super.onPlace(state,level,pos,old,moving);
		if(level instanceof ServerLevel world && !old.is(this)) PowerGrid.change(world,pos,kind,true);
	}

	@Override
	protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
		if(level instanceof ServerLevel world && !next.is(this)) PowerGrid.change(world,pos,kind,false);
		super.onRemove(state,level,pos,next,moving);
	}

	@Override
	public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack) {
		super.setPlacedBy(level,pos,state,placer,stack);
		if(!minerp.MinerpMod.MILITARY && placer instanceof ServerPlayer player) PowerGrid.owner(player,pos);
	}

	@Override
	public InteractionResult useWithoutItem(BlockState state,Level world,BlockPos pos,Player player,BlockHitResult hit) {
		if(player instanceof ServerPlayer p)
			p.displayClientMessage(Component.literal(PowerGrid.interact(p,pos)),true);
		return InteractionResult.SUCCESS;
	}
}
