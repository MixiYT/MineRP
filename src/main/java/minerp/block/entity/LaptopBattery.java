package minerp.block.entity;

import minerp.data.DeviceCharge;
import minerp.data.PowerGrid;
import minerp.init.MinerpModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class LaptopBattery extends BlockEntity {
	public int charge=DeviceCharge.FULL;
	public long inUseUntil=-1;
	public boolean powered;

	public LaptopBattery(BlockPos pos,BlockState state) {
		super(MinerpModBlockEntities.LAPTOP_BATTERY.get(),pos,state);
	}

	public void update(ServerLevel world) {
		if(minerp.MinerpMod.MILITARY) return;
		long now=world.getGameTime();
		if(now%20!=0 || (charge==DeviceCharge.FULL && inUseUntil<now)) return;
		powered=PowerGrid.charging(world,worldPosition);
		int next=DeviceCharge.next(charge,powered,inUseUntil>=now);
		if(next!=charge) {
			charge=next;
			setChanged();
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
		super.saveAdditional(tag,lookup);
		tag.putInt("Charge",charge);
	}

	@Override
	protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
		super.loadAdditional(tag,lookup);
		charge=tag.contains("Charge")?Math.clamp(tag.getInt("Charge"),0,DeviceCharge.FULL):DeviceCharge.FULL;
	}
}
