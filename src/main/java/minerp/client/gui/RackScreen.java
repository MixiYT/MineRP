package minerp.client.gui;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import minerp.world.inventory.NotebukScreenMenu;

final class RackScreen extends Screen {
	private static final String[] PARTS={"Плата","ЦП","ОЗУ","HDD","GPU A","GPU B","Охлаждение","Батарея"};
	private static final String[] MODES={"Стоп","Майнинг","Хостинг"};
	private static final int LIGHT=0xffe6f4ff, DIM=0xffadc3dc, CYAN=0xff65e3cf;
	private CompoundTag d;
	private int x,y,blade,age;
	private String message="";

	private RackScreen(){super(Component.literal("Серверная стойка"));}
	private boolean remote(){return d.getBoolean("remote");}
	static void receive(CompoundTag data){
		var mc=Minecraft.getInstance();
		boolean existing=DeviceScreen.current() instanceof RackScreen;
		if (mc.player==null || data.getBoolean("remote") && !(mc.player.containerMenu instanceof NotebukScreenMenu)) return;
		if (!existing && !data.getBoolean("opening")) return;
		var s=existing?(RackScreen)DeviceScreen.current():new RackScreen();
		s.d=data;
		if (!data.getString("msg").isBlank() && (!data.contains("msgTab") || s.tab==data.getInt("msgTab"))) {
			s.message=data.getString("msg");
			s.age=0;
		}
		if (existing) s.rebuildWidgets();
		else if (s.remote()) DeviceScreen.open(s);
		else mc.setScreen(s);
	}
	@Override public boolean isPauseScreen(){return false;}
	@Override public void onClose(){if(remote()) DeviceScreen.close(this); else super.onClose();}
	@Override public void tick(){
		age++;
		if(confirmUntil!=0 && net.minecraft.Util.getMillis()>=confirmUntil) {confirmUntil=0;rebuildWidgets();}
		if(age%100==0) send("refresh",0);
	}
	private void send(String action,int n){
		CivicScreen.ask("rack:"+d.getString("key")+(remote()?"/r/":"/l/")+action+"/"+n);
	}
	private int tab;
	private long confirmUntil;
	private static final String[] TABS={"Серверы","Питание","Доход"};
	private SiteButton button(int dx,int dy,int w,String label,Runnable task){
		return addRenderableWidget(new SiteButton(font,Component.literal(label),x+dx,y+dy,w,17,0xff19394b,LIGHT,0xff087884,task));
	}
	private int tier(int slot){return d.getCompound("tiers").getInt(""+slot);}
	@Override protected void init(){
		x=(width-312)/2; y=(height-170)/2;
		if(remote()) button(204,4,88,"Другая стойка ›",()->send("next",0));
		for(int i=0;i<3;i++){
			int k=i;
			button(8+i*99,26,97,TABS[i],()->{tab=k;confirmUntil=0;message="";rebuildWidgets();}).selected(()->tab==k);
		}
		if(tab==0){
			for(int i=0;i<3;i++){
				int k=i;
				button(8+i*99,48,97,"Сервер "+(i+1),()->{blade=k;message="";rebuildWidgets();}).selected(()->blade==k);
				button(8+i*99,126,97,MODES[i],()->send("mode",blade*3+k)).selected(()->d.getInt("mode"+blade)==k);
			}
			for(int i=0;i<8;i++){
				int slot=i<6?blade*6+i:i+12;
				String value=tier(slot)==0?"–":i<3?""+tier(slot):"+";
				var b=button(i<6?8+i*49:8+(i-6)*148,i<6?90:108,i<6?48:146,PARTS[i]+" "+value,()->{if(!remote())send("part",slot);});
				b.selected(()->tier(slot)>0);
				b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(remote()?"Замена у стойки":tier(slot)>0?"Снять деталь":"Установить из руки")));
			}
		} else if(tab==1) {
			if(d.getBoolean("managed")) button(8,126,295,"Оплата через MineHome",()->{}).active=false;
			else if(confirmUntil==0) button(8,126,295,"Пополнить энергосчёт на 100 Lr",()->{
				confirmUntil=net.minecraft.Util.getMillis()+5000;
				rebuildWidgets();
			});
			else {
				button(8,126,108,"Списать 100 Lr",()->{
					if(net.minecraft.Util.getMillis()<confirmUntil) send("pay",0);
					confirmUntil=0;
					rebuildWidgets();
				});
				button(120,126,183,"Отмена",()->{confirmUntil=0;rebuildWidgets();});
			}
		}
		else button(8,126,295,"Забрать доход",()->send("take",0)).selected(()->true);
	}
	@Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
		g.fill(x,y,x+312,y+170,0xff101d2e);
		g.fill(x,y,x+312,y+2,CYAN);
		if(tab!=0) for(int i=0;i<3;i++) g.fill(x+8,y+50+i*25,x+303,y+72+i*25,0xff192f45);
	}
	private void line(GuiGraphics g,int dy,int color,String text,Object... args){
		g.drawString(font,SiteButton.fit(font,String.format(Locale.ROOT,text,args),292),x+10,y+dy,color,false);
	}
	private double v(String name){return d.getDouble(name);}
	@Override public void render(GuiGraphics g,int mx,int my,float dt){
		super.render(g,mx,my,dt);
		AppStoreScreen.icon(g,15,x+7,y+5,16);
		g.drawString(font,"RackControl  /  "+font.plainSubstrByWidth(d.getString("label"),100),x+27,y+9,CYAN,false);
		String hint;
		if(tab==0){
			for(int i=0;i<6;i++){
				int t=tier(blade*6+i),sx=x+24+i*49;
				if(t==0){g.renderOutline(sx,y+69,16,16,0xff54748e);continue;}
				String id=i>=4?"rack_gpu":i==3?"brain_hdd":new String[]{"brain","genius","super_genius","ultra_genius"}[Math.min(t,4)-1]+"_"+new String[]{"mother_plate","processor","ram"}[i];
				var part=new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("minerp:"+id)));
				g.renderItem(part,sx,y+69);
				if(mx>=sx && mx<sx+16 && my>=y+69 && my<y+85)
					g.renderTooltip(font,font.split(part.getHoverName(),195),mx,my);
			}
			hint=!d.getString("tenant"+blade).isBlank() ? "Арендатор: "+d.getString("tenant"+blade)+" · "+d.getString("status") : !d.getBoolean("ready"+blade)?"Нужны плата, ЦП, ОЗУ и диск":v("balance")<=0 && v("rpower")<=0?"Откройте «Питание» и пополните счёт":d.getString("status")+"  ·  "+(d.getBoolean("random")?"Случайные блоки":"Стабильная добыча");
		} else if(tab==1){
			line(g,57,CYAN,"Питание   %s   ·   Резерв %.0f%%",d.getString("status"),400*v("rpower"));
			line(g,82,LIGHT,"Общий счёт   %.2f Lr   ·   %.2f Lr/ч",v("balance"),v("hour"));
			line(g,107,LIGHT,"Стойка   %.2f кВт   ·   мощность %.0f%%",v("rkw"),100*v("rspeed"));
			hint=d.getBoolean("managed")?"Расход входит в счёт здания":"Оплата из LayBank. Подключение автоматическое";
		} else {
			line(g,57,CYAN,"К выдаче   %.3f OreBit   +   %.2f Lr",v("ore"),v("income"));
			line(g,82,LIGHT,"Стойка   %.3f OreBit   ·   %.2f Lr   ·   NPC ×%d",v("rore"),v("rincome"),d.getInt("users"));
			line(g,107,LIGHT,"Работа %.2f ч   ·   энергия %.2f Lr",v("ruptime"),v("rcost"));
			hint=d.getString("placement");
		}
		line(g,153,DIM,"%s",age<95 && !message.isBlank()?message:hint);
	}
}
