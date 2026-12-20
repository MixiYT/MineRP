package minerp.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

final class EnergyScreen extends Screen {
	private static final int LIGHT=0xffedf6ff, MUTED=0xffb3c9df, GREEN=0xff7be5bc, AMBER=0xffffbe72;
	private final CompoundTag data;
	private final int index,count;
	private final long debt;

	private EnergyScreen(CompoundTag data) {
		super(Component.literal("MineHome"));
		this.data=data;
		index=data.getInt("index");
		count=data.getInt("count");
		debt=data.getLong("debt");
	}
	static void receive(CompoundTag data) {
		if(DeviceScreen.current() instanceof HomeScreen || DeviceScreen.current() instanceof EnergyScreen)
			DeviceScreen.open(new EnergyScreen(data));
	}
	@Override public void onClose() { DeviceScreen.close(this); }
	@Override public boolean isPauseScreen() { return false; }
	private void button(String text,int x,int y,int w,Runnable run) {
		addRenderableWidget(new SiteButton(font,Component.literal(text),x,y,w,17,0xff205063,LIGHT,0xff007e72,run));
	}
	@Override protected void init() {
		button("‹ Жильё",6,4,52,HomeScreen::open);
		if(index>0) button("‹",6,27,18,()->HomeScreen.ask("energy|"+(index-1)));
		if(index+1<count) button("›",width-24,27,18,()->HomeScreen.ask("energy|"+(index+1)));
		if(debt>0) button("Оплатить "+debt+" Lr",6,height-23,width-12,()->
			HomeScreen.ask("energy|"+index+"|"+data.getLong("pos")+"|"+debt+"|"+data.getLong("due")));
		else button("Обновить",6,height-23,width-12,()->HomeScreen.ask("energy|"+index));
	}
	private void line(GuiGraphics g,String text,int y,int color) {
		g.drawString(font,SiteButton.fit(font,text,width-16),8,y,color,false);
	}
	@Override public void render(GuiGraphics g,int mx,int my,float dt) {
		g.fill(0,0,width,height,0xff0e1c2a);
		g.fill(0,0,width,24,0xff153745);
		g.fill(0,0,width,2,GREEN);
		g.drawString(font,width==148?"Энергия":"MineHome   /   Электроэнергия",65,9,GREEN,false);
		if(count==0) {
			line(g,"Нет подключений",52,LIGHT);
			line(g,"Установите щиток",72,MUTED);
			line(g,"внутри здания.",84,MUTED);
		} else {
			g.drawCenteredString(font,SiteButton.fit(font,data.getString("address"),width-54),width/2,31,LIGHT);
			int step=width==148?18:13;
			g.fill(5,46,width-5,46+step,0xff19394b);
			line(g,data.getString("source"),49,debt>0?AMBER:GREEN);
			line(g,"Нагрузка   "+data.getInt("load")+" ед./с",49+step,LIGHT);
			line(g,"Сеть   "+data.getLong("usage")+" ед.",49+2*step,MUTED);
			line(g,"Солнце   "+data.getLong("saved")+" ед.",49+3*step,MUTED);
			line(g,debt>0?"Долг   "+debt+" Lr":"До счёта   "+data.getLong("days")+" дн.",49+4*step,debt>0?AMBER:LIGHT);
			line(g,"LayBank   "+data.getLong("balance")+" Lr",49+5*step,LIGHT);
			String message=data.getString("message");
			line(g,message.isEmpty()?"600 ед. = 1 Lr":message,height-37,message.isEmpty()?MUTED:debt>0?AMBER:GREEN);
		}
		for(var widget:renderables) widget.render(g,mx,my,dt);
	}
}
