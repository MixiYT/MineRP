package minerp.data;

import minerp.block.DesktopPcBlock;
import minerp.init.MinerpModBlocks;
import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.server.level.ServerPlayer;

public final class ComputerTest {
	public static void run(ServerPlayer p) {
		var world=p.serverLevel();
		var pos=p.blockPosition().north();
		if(!world.isEmptyBlock(pos)) throw new AssertionError("Expected free PC test location");
		var block=(DesktopPcBlock)MinerpModBlocks.DESKTOP_PC.get();
		world.setBlockAndUpdate(pos,block.defaultBlockState());
		block.useWithoutItem(world.getBlockState(pos),world,pos,p,null);
		if(!(p.containerMenu instanceof NotebukScreenMenu menu) || !menu.desktop || !menu.stillValid(p))
			throw new AssertionError("Desktop PC failed to open MineOS");
		world.removeBlock(pos,false);
		if(menu.stillValid(p)) throw new AssertionError("PC must close when removed");
		p.closeContainer();

		var phone=minerp.init.MinerpModItems.SMARTPHONE.get().getDefaultInstance();
		if(DeviceCharge.read(phone)!=DeviceCharge.FULL) throw new AssertionError("Unmarked phone must start full");
		DeviceCharge.write(phone,0);
		if(DeviceCharge.read(phone.copy())!=0) throw new AssertionError("Phone did not retain charge");

		var laptop=MinerpModBlocks.NOTE_BOUK.get();
		var item=laptop.asItem().getDefaultInstance();
		DeviceCharge.write(item,723);
		world.setBlockAndUpdate(pos,laptop.defaultBlockState());
		laptop.setPlacedBy(world,pos,laptop.defaultBlockState(),p,item);
		var entity=world.getBlockEntity(pos);
		if(!(entity instanceof minerp.block.entity.LaptopBattery battery) || battery.charge!=723)
			throw new AssertionError("Placement lost laptop charge");
		var drops=net.minecraft.world.level.block.Block.getDrops(world.getBlockState(pos),world,pos,entity,p,
				net.minecraft.world.item.ItemStack.EMPTY);
		if(drops.size()!=1 || DeviceCharge.read(drops.getFirst())!=723)
			throw new AssertionError("Mining lost laptop charge");
		world.removeBlock(pos,false);
		System.out.println("CITY PASS phone and laptop charge");
		System.out.println("CITY PASS desktop MineOS");
	}
}
