package minerp.client.gui;

import minerp.network.LaptopSyncMessage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class FieldMapScreen extends Screen {
	private int blocksPerPixel=4;

	private FieldMapScreen() { super(Component.literal("Карты")); }
	static void open() { DeviceScreen.open(new FieldMapScreen()); }
	@Override public void onClose() { DeviceScreen.close(this); }
	@Override public boolean isPauseScreen() { return false; }
	@Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
		blocksPerPixel=Math.clamp(dy>0?blocksPerPixel/2:blocksPerPixel*2,1,64);
		return true;
	}

	@Override public void render(GuiGraphics g,int mx,int my,float dt) {
		var player=minecraft.player;
		if(player==null) return;
		int cx=width/2,cy=height/2+3;
		g.fill(0,0,width,height,0xff0c1725);
		g.fill(0,0,width,21,0xff124d4e);
		AppStoreScreen.icon(g,4,5,3,15);
		g.drawString(font,"Карты",25,7,0xffffffff,false);
		g.fill(4,25,width-4,height-18,0xff132e3a);
		
		for(int x=4+Math.floorMod(cx-4,16);x<width-4;x+=16) g.fill(x,25,x+1,height-18,0xff204451);
		for(int y=25+Math.floorMod(cy-25,16);y<height-18;y+=16) g.fill(4,y,width-4,y+1,0xff204451);
		for(var point:LaptopSyncMessage.CLIENT_STATE.visiblePlayers()) {
			if(!point.dim().equals(player.level().dimension().location().getPath()) || point.name().equals(player.getScoreboardName())) continue;
			int x=cx+(point.x()-player.getBlockX())/blocksPerPixel;
			int y=cy+(point.z()-player.getBlockZ())/blocksPerPixel;
			if(x<7 || x>width-7 || y<38 || y>height-21) continue;
			g.fill(x-2,y-2,x+3,y+3,0xff6cedbc);
			g.drawCenteredString(font,point.name(),Math.clamp(x,53,width-53),y-12,0xffaffbe1);
		}
		g.fill(cx-3,cy-3,cx+4,cy+4,0xffeffaff);
		g.fill(cx-2,cy-2,cx+3,cy+3,0xff459cff);
		
		g.drawCenteredString(font,"N",cx,28,0xffcadde9);
		g.drawCenteredString(font,SiteButton.fit(font,"X "+player.getBlockX()+"  Z "+player.getBlockZ()+"  ·  ×"+blocksPerPixel,width-4),cx,height-13,0xffc7dce5);
	}
}
