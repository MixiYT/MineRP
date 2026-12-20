package minerp.client.gui;

import minerp.network.PulsePacket;
import minerp.data.PulseGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PulseScreen extends Screen {
	private PulsePacket state;
	private boolean sent;

	private PulseScreen(PulsePacket state) {
		super(Component.literal("Импульс"));
		this.state=state;
	}

	public static void receive(PulsePacket msg) {
		var mc=Minecraft.getInstance();
		if(msg.round()==0) mc.setScreen(new PulseScreen(msg));
		else if(mc.screen instanceof PulseScreen screen && screen.state.id()==msg.id()) {
			screen.state=msg;
			screen.sent=false;
		}
	}

	@Override public boolean isPauseScreen() { return false; }
	private long elapsed() { return minecraft.level.getGameTime()-state.start(); }

	private void press() {
		if(state.round()<0 || elapsed()>=PulseGame.TIMEOUT) { onClose(); return; }
		if(sent || elapsed()<0) return;
		sent=true;
		PacketDistributor.sendToServer(new PulsePacket.Press(state.id(),state.round()));
	}

	@Override public boolean keyPressed(int key,int scan,int mods) {
		if(key==32 || key==257) { press(); return true; }
		return super.keyPressed(key,scan,mods);
	}

	@Override public boolean mouseClicked(double x,double y,int button) {
		if(button==0 && Math.abs(x-width/2)<=100 && y>=height/2+27 && y<height/2+48) {
			press();
			return true;
		}
		return super.mouseClicked(x,y,button);
	}

	@Override public void render(GuiGraphics g,int mx,int my,float delta) {
		super.render(g,mx,my,delta);
		int x=width/2,y=height/2,r=state.round();
		long t=elapsed();
		boolean end=r<0 || t>=PulseGame.TIMEOUT;
		int gold=0xffffc65a;
		UiStyle.drawPanel(g,x-116,y-58,232,116,0xff172335,0xff53667c);
		g.drawCenteredString(font,r==0?"Ограбление · "+state.message():"Импульс",x,y-47,gold);
		if(end) g.drawCenteredString(font,r<0?state.message():"Время истекло",x,y-5,0xffffffff);
		else if(r==0) {
			g.drawCenteredString(font,"Три попадания в зелёную зону",x,y-26,0xffffffff);
			g.drawCenteredString(font,"Старт включит сигнализацию",x,y-9,0xffff8980);
			g.drawCenteredString(font,"Перерыв 30 минут · Esc для выхода",x,y+8,0xffc5d5e6);
		} else {
			g.drawCenteredString(font,"Этап "+r+" / 3    ·    "+((Math.max(0,PulseGame.TIMEOUT-t)+19)/20)+" с",x,y-28,0xffc5d5e6);
			int center=x-100+state.zone(),rad=PulseGame.radius(r);
			g.fill(x-100,y-9,x+100,y+9,0xff081220);
			g.fill(center-rad,y-9,center+rad,y+9,0xff14835b);
			int marker=x-100+PulseGame.marker(t,r);
			g.fill(marker-2,y-13,marker+2,y+13,0xffffffff);
		}
		boolean hover=Math.abs(mx-x)<=100 && my>=y+27 && my<y+48;
		UiStyle.drawPanel(g,x-100,y+27,200,21,hover?0xff455e7a:0xff2a405a,0xff537090);
		g.drawCenteredString(font,end?"Закрыть":sent?"…":r==0?"Начать":"Стоп · пробел",x,y+34,0xffffffff);
	}
}
