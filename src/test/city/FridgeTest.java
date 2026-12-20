package minerp.data;

import minerp.block.FridgeBlock;
import minerp.block.entity.FridgeEntity;
import minerp.init.MinerpModBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

final class FridgeTest {
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("FRIDGE PASS "+name);
	}

	static void run(ServerPlayer p) {
		var level=p.serverLevel();
		var fridge=(FridgeBlock)MinerpModBlocks.FRIDGE.get();
		for(int i=1;i<=2;i++) {
			var base=p.blockPosition().west(i+1);
			level.setBlockAndUpdate(base,fridge.defaultBlockState());
			fridge.setPlacedBy(level,base,fridge.defaultBlockState(),p,new ItemStack(fridge));
			var upper=base.above();
			var inventory=(FridgeEntity)level.getBlockEntity(base);
			check(level.getBlockState(upper).is(fridge) && inventory.getContainerSize()==27,"two halves");
			inventory.setItem(26,new ItemStack(Items.APPLE,7));
			var copy=new FridgeEntity(base,fridge.defaultBlockState());
			copy.loadWithComponents(inventory.saveWithFullMetadata(level.registryAccess()),level.registryAccess());
			check(copy.getItem(26).getCount()==7,"persistent");
			var clicked=i==1?upper:base;
			fridge.useWithoutItem(level.getBlockState(clicked),level,clicked,p,null);
			check(p.containerMenu!=p.inventoryMenu && p.containerMenu.getSlot(26).getItem().getCount()==7,"same inventory");
			p.closeContainer();
			level.destroyBlock(clicked,true);
			check(level.isEmptyBlock(base) && level.isEmptyBlock(upper),"paired removal");
			var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(base).inflate(2));
			check(drops.stream().filter(e->e.getItem().is(Items.APPLE)).mapToInt(e->e.getItem().getCount()).sum()==7,"one inventory drop");
			check(drops.stream().filter(e->e.getItem().is(fridge.asItem())).mapToInt(e->e.getItem().getCount()).sum()==1,"one fridge");
			for(var e:drops) if(e.getItem().is(Items.APPLE) || e.getItem().is(fridge.asItem())) e.discard();
		}
	}
}
