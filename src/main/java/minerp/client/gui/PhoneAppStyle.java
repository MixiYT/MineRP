package minerp.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

final class PhoneAppStyle {
	static void battery(GuiGraphics g,int x,int y,int value) {
		int percent=value&127;
		int color=value>=128?0xff66eac1:percent<15?0xffff6969:0xffe6edf7;
		g.fill(x,y,x+16,y+8,color);
		g.fill(x+16,y+2,x+18,y+6,color);
		g.fill(x+1,y+1,x+15,y+7,0xff172332);
		g.fill(x+2,y+2,x+2+(percent*12+99)/100,y+6,color);
		if(value>=128) {
			g.fill(x+7,y+1,x+9,y+7,0xff172332);
			g.fill(x+5,y+3,x+11,y+5,0xff172332);
		}
	}

	static void signal(GuiGraphics g,int x,int y) {
		int bars=minerp.network.CitySignalPacket.bars;
		g.fill(x-2,y-1,x+13,y+9,0xc0131d2a);
		for(int i=0;i<4;i++) {
			int color=bars==0?(minerp.network.CitySignalPacket.jammed?0xffffaa55:0xffff6363):i<bars?0xff72e5bf:0xff556679;
			g.fill(x+3*i,y+6-2*i,x+3*i+2,y+8,color);
		}
	}

	static void background(GuiGraphics g) {
		g.fill(0,0,148,206,0xff0f172a);
		g.fill(0,0,148,18,0xff334155);
	}
	static void title(GuiGraphics g,Font font,int icon,String title){
		AppStoreScreen.icon(g,icon,6,2,14);
		g.drawString(font,title,26,5,0xffeef4ff,false);
	}
}
