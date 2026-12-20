package minerp.client.gui;

import minerp.network.CitySignalPacket;
import minerp.network.LaptopSyncMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(Dist.CLIENT)
public final class OfflineNotice {
	private static long until;

	static void show() {
		until=Util.getMillis()+2200;
	}

	static String balance(String live) {
		if(CitySignalPacket.bars>0) return live;
		return LaptopSyncMessage.hasSnapshot() ? (long)LaptopSyncMessage.CLIENT_STATE.balance()+" LR" : "— LR";
	}

	static boolean connected() {
		if(CitySignalPacket.bars>0) return true;
		show();
		return false;
	}

	@SubscribeEvent
	public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
		LaptopSyncMessage.clearClient();
		until=0;
	}

	@SubscribeEvent
	public static void render(ScreenEvent.Render.Post event) {
		if(Util.getMillis()>=until) return;
		var g=event.getGuiGraphics();
		var font=Minecraft.getInstance().font;
		String text=CitySignalPacket.jammed?"Сигнал заглушён":"Нет связи. Нужна сеть";
		int x=event.getScreen().width/2, half=font.width(text)/2+7;
		g.pose().pushPose();
		g.pose().translate(0,0,500);
		g.fill(x-half,4,x+half,21,0xff131d2a);
		g.fill(x-half,20,x+half,21,0xffffad76);
		g.drawCenteredString(font,text,x,8,0xffffcf99);
		g.pose().popPose();
	}
}
