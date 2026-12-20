package minerp.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import static minerp.network.MinerpModVariables.PLAYER_VARIABLES;

@EventBusSubscriber(Dist.CLIENT)
public final class NeedsOverlay {
	@SubscribeEvent
	public static void render(RenderGuiEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		var mc=Minecraft.getInstance();
		var p=mc.player;
		if(p==null || p.isCreative() || p.isSpectator() || mc.options.hideGui || mc.screen!=null
				|| mc.getDebugOverlay().showDebugScreen()) return;
		var v=p.getData(PLAYER_VARIABLES);
		var g=event.getGuiGraphics();
		int y=g.guiHeight()-31;
		if(g.guiWidth()<365) y-=36;
		bar(g,y,"Вода",v.thirsty/4,0xff51c7ff);
		bar(g,y+13,"Силы",1-v.fatigue/100,0xffffbd56);
	}

	private static void bar(GuiGraphics g,int y,String label,double ratio,int color) {
		g.fill(5,y,81,y+12,0xc0131d2a);
		g.drawString(Minecraft.getInstance().font,label,8,y+2,ratio<=0.1?0xffff8980:0xfff0f5ff,false);
		for(int i=0;i<10;i++) g.fill(40+i*4,y+3,43+i*4,y+9,i<Math.ceil(ratio*10)?color:0xff435064);
	}
}
