package minerp.data;

import minerp.block.entity.LaptopBattery;
import minerp.init.MinerpModItems;
import minerp.world.inventory.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber
public final class DeviceCharge {
	public static final int FULL=3600;
	private static final String KEY="minerpBattery";

	public static int read(ItemStack stack) {
		if(minerp.MinerpMod.MILITARY) return FULL;
		var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
		return tag.contains(KEY)?Math.clamp(tag.getInt(KEY),0,FULL):FULL;
	}

	public static void write(ItemStack stack,int charge) {
		CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{
			if(charge>=FULL) tag.remove(KEY);
			else tag.putInt(KEY,Math.max(0,charge));
		});
	}

	public static int next(int charge,boolean powered,boolean active) {
		return Math.clamp(charge+(powered?12:active?-1:0),0,FULL);
	}

	public static int indicator(int charge,boolean powered) {
		return (charge+35)/36+(powered?128:0);
	}

	public static boolean ready(ServerPlayer player,int charge) {
		if(minerp.MinerpMod.MILITARY) return true;
		if(charge>0) return true;
		player.displayClientMessage(Component.translatable("gui.minerp.battery.empty"),true);
		return false;
	}

	private static boolean phone(ItemStack item) {
		return item.is(MinerpModItems.SMARTPHONE.get());
	}

	@SubscribeEvent
	public static void tick(PlayerTickEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer player)) return;
		var menu=player.containerMenu;
		if(menu instanceof NotebukScreenMenu laptop && !laptop.desktop) {
			var pos=new BlockPos(laptop.x,laptop.y,laptop.z);
			if(player.level().getBlockEntity(pos) instanceof LaptopBattery battery) {
				battery.inUseUntil=player.level().getGameTime()+20;
				laptop.battery.set(indicator(battery.charge,battery.powered));
				if(!ready(player,battery.charge)) player.closeContainer();
			}
		}

		boolean active=menu instanceof TelefonMenu || menu instanceof BankMenu || menu instanceof LayBankMenu
				|| menu instanceof LayZoneMenu || menu instanceof PhoneVpnMenu || menu instanceof PhoneTgramMenu;
		var main=player.getMainHandItem();
		var off=player.getOffhandItem();
		var device=menu instanceof TelefonMenu home && home.offHand?off:phone(main)?main:off;
		if(active && (!phone(device) || !ready(player,read(device)))) {
			player.closeContainer();
			return;
		}
		if(player.tickCount%20!=0) return;
		Boolean powered=null;
		for(int i=0;i<player.getInventory().getContainerSize();i++) {
			var item=player.getInventory().getItem(i);
			if(!phone(item) && !item.is(MinerpModItems.NOTE_BOUK.get())) continue;
			boolean using=active && device==item;
			int old=read(item);
			if(old==FULL && !using) continue;
			if(powered==null) powered=PowerGrid.charging(player.serverLevel(),player.blockPosition());
			int charge=next(old,powered,using);
			if(old!=charge) write(item,charge);
			if(using && menu instanceof TelefonMenu home) home.battery.set(indicator(charge,powered));
			if(using && !ready(player,charge)) player.closeContainer();
		}
	}
}
