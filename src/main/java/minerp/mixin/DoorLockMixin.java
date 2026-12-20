package minerp.mixin;

import minerp.data.HomeDoors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DoorBlock.class)
public abstract class DoorLockMixin {
	@Inject(method="neighborChanged",at=@At("HEAD"),cancellable=true)
	private void minerp$checkLock(BlockState state,Level level,BlockPos pos,Block source,BlockPos from,boolean moving,CallbackInfo ci) {
		if(minerp.MinerpMod.MILITARY) return;
		if(level instanceof ServerLevel world && HomeDoors.locked(world,pos)) ci.cancel();
	}
}
