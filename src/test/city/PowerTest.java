package minerp.data;

import static minerp.init.MinerpModBlocks.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class PowerTest {
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("POWER PASS "+name);
	}

	static void run(ServerPlayer p) {
		var world=p.serverLevel();
		var db=CitizenRegistry.get(p.server);
		var location=p.blockPosition().south(3);
		var sun=location.east(3);
		var lamp=location.west();
		var home=new net.minecraft.nbt.CompoundTag();
		home.putInt("id",999);
		home.putString("owner",p.getStringUUID());
		home.putString("kind","building");
		home.putString("dim",Homes.dimension(p));
		home.putLong("a",location.offset(-18,-1,-1).asLong());
		home.putLong("b",location.offset(1,9,1).asLong());
		Homes.all(db).add(home);
		world.setBlockAndUpdate(lamp,COPPERLAMP.get().defaultBlockState());
		world.setBlockAndUpdate(location,POWER_PANEL.get().defaultBlockState());
		check(location.equals(PowerGrid.panelFor(world,location.west(18))),"whole building");
		check(PowerGrid.panelFor(world,location.east(2))==null,"neighbour outside");
		var tag=db.root.getCompound("power/"+Homes.dimension(p)).getCompound(Long.toString(location.asLong()));
		world.setBlockAndUpdate(sun,SOLAR_PANEL.get().defaultBlockState());
		PowerGrid.interact(p,location);
		PowerGrid.interact(p,sun);
		check(tag.contains("link"),"solar linked");
		long time=world.getDayTime();
		world.setDayTime(6000);
		PowerGrid.step(world);
		check(tag.getLong("meter")==0 && tag.getLong("saved")>0,"solar daylight");
		world.setDayTime(18000);
		PowerGrid.step(world);
		check(tag.getLong("meter")>0,"night consumption");
		world.setDayTime(time);
		world.removeBlock(sun,false);
		check(!tag.contains("link"),"solar removal");
		var invoice=new net.minecraft.nbt.CompoundTag();
		PowerGrid.accrue(invoice,0,600,false);
		PowerGrid.accrue(invoice,PowerGrid.MONTH-1,600,false);
		check(invoice.getLong("debt")==0,"no early bill");
		PowerGrid.accrue(invoice,PowerGrid.MONTH,100,true);
		check(invoice.getLong("debt")==2,"bill by usage");
		world.removeBlock(location,false);
		world.removeBlock(lamp,false);
		Homes.all(db).remove(home);
		PowerGrid.invalidate(db);
	}
}
