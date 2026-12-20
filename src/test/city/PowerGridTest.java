package minerp.data;

import static minerp.init.MinerpModBlocks.*;
import minerp.block.FridgeBlock;
import minerp.block.entity.FridgeEntity;
import minerp.block.entity.LaptopBattery;
import minerp.init.MinerpModItems;
import minerp.world.inventory.BankomatsMenu;
import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class PowerGridTest {
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("GRID PASS "+name);
	}

	static void run(ServerPlayer p) {
		var w=p.serverLevel();
		var db=CitizenRegistry.get(p.server);
		String dim=w.dimension().location().toString();
		var panel=p.blockPosition().south(10).offset(6,0,0);
		w.setBlockAndUpdate(panel,POWER_PANEL.get().defaultBlockState());
		var area=new CompoundTag();
		area.putString("dim",dim);
		area.putLong("a",panel.offset(-5,-1,-2).asLong());
		area.putLong("b",panel.offset(3,3,2).asLong());
		PowerGrid.bind(p,panel,area);
		check(PowerGrid.panelFor(w,panel)==null,"non-admin cannot claim zone");
		p.server.getPlayerList().op(p.getGameProfile());
		try {
			Homes.mark(p,BlockPos.of(area.getLong("a")),false,false);
			Homes.mark(p,BlockPos.of(area.getLong("b")),true,false);
			Homes.bindPanel(p,panel);
		} finally {p.server.getPlayerList().deop(p.getGameProfile());}
		check(panel.equals(PowerGrid.panelFor(w,panel.west(4))),"manual survey");
		var tag=db.root.getCompound("power/"+dim).getCompound(Long.toString(panel.asLong()));
		var lamp=panel.west(2);
		w.setBlockAndUpdate(lamp,COPPERLAMP.get().defaultBlockState());
		tag.putString("fault","Авария");
		p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_INGOT));
		check(!PowerGrid.repair(p,panel),"remote repair rejected");
		var start=p.position();
		p.teleportTo(panel.getX()+1.5,panel.getY(),panel.getZ()+0.5);
		check(PowerGrid.repair(p,panel) && p.getMainHandItem().isEmpty(),"panel repair");
		p.teleportTo(start.x,start.y,start.z);
		var laptop=panel.west(3);
		w.setBlockAndUpdate(laptop,NOTE_BOUK.get().defaultBlockState());
		check(PowerGrid.charging(w,laptop),"laptop charge zone");
		var fridge=(FridgeBlock)FRIDGE.get();
		var base=panel.north();
		w.setBlockAndUpdate(base,fridge.defaultBlockState());
		fridge.setPlacedBy(w,base,fridge.defaultBlockState(),p,new ItemStack(fridge));
		var inventory=(FridgeEntity)w.getBlockEntity(base);
		tag.putLong("debt",17);
		PowerGrid.refresh(w);
		check(!PowerGrid.powered(w,base) && !PowerGrid.charging(w,laptop),"unpaid devices");
		check(!w.getBlockState(lamp).getValue(BlockStateProperties.LIT),"lamp outage");
		var v=p.getData(minerp.network.MinerpModVariables.PLAYER_VARIABLES);
		v.LRub=16;
		check(!PowerGrid.pay(db,tag,p,17,0) && v.LRub==16,"insufficient funds");
		v.LRub=100;
		check(PowerGrid.pay(db,tag,p,17,0) && v.LRub==83,"payment");
		check(!PowerGrid.pay(db,tag,p,17,0) && v.LRub==83,"duplicate payment");
		check(w.getBlockState(lamp).getValue(BlockStateProperties.LIT),"restored lamp");
		check(!inventory.stillValid(p),"powered fridge rejects remote access");
		
		p.teleportTo(base.getX()+1.5,base.getY(),base.getZ()+0.5);
		check(inventory.stillValid(p),"fridge restored");
		p.teleportTo(start.x,start.y,start.z);
		check(PowerGrid.charging(w,laptop),"laptop restored");
		check(PowerGrid.powered(w,laptop),"laptop zone restored");
		w.destroyBlock(base.above(),false);
		w.destroyBlock(base,false);
		w.removeBlock(laptop,false);
		w.removeBlock(lamp,false);
		w.removeBlock(panel,false);
	}
}
