package minerp.client.gui;

import minerp.data.AppLibrary;
import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

final class MedicalScreen extends Screen {
	private CompoundTag data=new CompoundTag();
	private String notice="";
	private long submitted;

	private MedicalScreen(){ super(Component.literal("MineHealth")); }

	static void open() {
		if(!OfflineNotice.connected()) return;
		var screen=new MedicalScreen();
		DeviceScreen.open(screen);
		screen.request("info");
	}

	static void receive(CompoundTag data) {
		var player=Minecraft.getInstance().player;
		if(player==null || !(player.containerMenu instanceof NotebukScreenMenu
				|| player.containerMenu instanceof minerp.world.inventory.TelefonMenu)
				|| !(DeviceScreen.current() instanceof MedicalScreen s)) return;
		s.data=data;
		s.submitted=0;
		s.notice=data.getString("message");
		s.rebuildWidgets();
	}

	@Override public boolean isPauseScreen(){ return false; }
	@Override public void onClose(){ DeviceScreen.close(this); }

	private void request(String action) {
		if(!OfflineNotice.connected()) return;
		if(action.equals("insure")) submitted=net.minecraft.Util.getMillis()+4000;
		CivicScreen.ask("medical:"+action);
	}

	private void button(int x,int y,int w,String text,Runnable run) {
		addRenderableWidget(new SiteButton(font,Component.literal(text),x,y,w,17,0xff234357,0xffedf6ff,0xff147963,run));
	}

	@Override protected void init() {
		button(width==148?6:230,width==148?91:3,width==148?136:61,"Обновить",()->request("info"));
		boolean phone=width==148;
		if(phone) {
			button(6,112,65,"Страх.",()->{ if(submitted<=net.minecraft.Util.getMillis()) request("insure"); });
			button(75,112,67,"Оплатить",()->request("pay"));
			button(6,133,136,"Вызов врача",()->request("help"));
		} else {
			button(7,118,95,"Страховка",()->{ if(submitted<=net.minecraft.Util.getMillis()) request("insure"); });
			button(107,118,96,"Оплатить долг",()->request("pay"));
			button(208,118,97,"Вызов врача",()->request("help"));
		}
	}

	private void line(GuiGraphics g,int y,String text,int color) {
		g.drawString(font,SiteButton.fit(font,text,width-16),8,y,color,false);
	}

	@Override public void render(GuiGraphics g,int mx,int my,float dt) {
		if(DeviceScreen.phone()){
			PhoneAppStyle.background(g);
			PhoneAppStyle.title(g,font,AppLibrary.HEALTH,"MineHealth");
			line(g,24,"Лечений "+data.getInt("visits"),0xffeef4ff);
			line(g,38,"Долг "+data.getInt("debt")+" Lr",data.getInt("debt")>0?0xffffb36b:0xffa4b7ce);
			line(g,52,"Страховка "+(data.getInt("policy")>0?data.getInt("policy")+" мин":"нет"),data.getInt("policy")>0?0xff71ecc1:0xffa4b7ce);
			line(g,66,injury(),0xffffd166);
			line(g,80,clinic(),0xffa4b7ce);
			line(g,160,notice,0xff71ecc1);
		} else {
			g.fill(0,0,312,170,0xff101d2e);
			g.fill(0,0,312,23,0xff0a1626);
			g.fill(0,0,312,2,0xff71ecc1);
			AppStoreScreen.icon(g,AppLibrary.HEALTH,5,5,16);
			g.drawString(font,"MineHealth",26,8,0xff71ecc1,false);
			line(g,28,"Состояние   "+injury(),0xffedf6ff);
			line(g,40,"Страховка   "+(data.getInt("policy")>0?data.getInt("policy")+" мин":"не оформлена"),0xffa4b7ce);
			line(g,52,"Лечений   "+data.getInt("visits")+"   ·   Долг   "+data.getInt("debt")+" Lr",0xffa4b7ce);
			line(g,64,clinic(),0xffa4b7ce);
			line(g,82,"Услуги больницы: 150 Lr · страховка 300 Lr / 24 ч",0xffa4b7ce);
			line(g,148,notice,0xff71ecc1);
		}
		for(var widget:renderables) widget.render(g,mx,my,dt);
	}

	private String injury() {
		if(data.getBoolean("bleed") && data.getBoolean("fracture")) return "Кровотечение · перелом";
		if(data.getBoolean("bleed")) return "Кровотечение";
		if(data.getBoolean("fracture")) return "Перелом";
		return "Всё в порядке";
	}

	private String clinic() {
		return data.getBoolean("hospital")?"Больница назначена":"Больница не назначена";
	}
}
