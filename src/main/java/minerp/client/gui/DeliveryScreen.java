package minerp.client.gui;

import java.util.*;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import minerp.world.inventory.*;

public final class DeliveryScreen extends Screen {
	private static final String[] TABS={"free","mine","new","track","history"};
	private static final String[] LABELS={"Заказы","В работе","Отправить","Трекинг","История"};
	private static final int LIGHT=0xffeef4ff, GOLD=0xffffd463, MUTED=0xffacc2da;
	private CompoundTag data;
	private String tab, message="", recipient="", point="";
	private int x,y,age;
	private boolean urgent;
	private final Set<Integer> selected=new LinkedHashSet<>();
	private EditBox nick;
	private long cancel=-1;

	private DeliveryScreen() { super(Component.literal("MineDelivery")); }
	private static void ask(String action) { CivicScreen.ask("delivery:"+action); }
	static void open(String tab) { ask("list|"+tab+"|0"); }

	static void receive(CompoundTag data) {
		var mc=Minecraft.getInstance();
		if(mc.player==null || !(mc.player.containerMenu instanceof TelefonMenu || mc.player.containerMenu instanceof NotebukScreenMenu
				|| mc.player.containerMenu instanceof PostamatMenu)) return;
		boolean existing=DeviceScreen.current() instanceof DeliveryScreen;
		var s=existing?(DeliveryScreen)DeviceScreen.current():new DeliveryScreen();
		s.data=data;
		s.tab=data.getString("tab");
		if(!data.getString("message").isBlank()) {
			s.message=data.getString("message");
			s.age=0;
		}
		s.cancel=-1;
		if(existing) s.rebuildWidgets(); else DeviceScreen.open(s);
	}

	@Override public boolean isPauseScreen(){return false;}
	@Override public void onClose(){DeviceScreen.close(this);}
	@Override public void tick(){
		if(++age>90) message="";
		if(!tab.equals("new") && cancel<0 && age%60==0) refresh(0);
	}

	private void refresh(int delta){ask("list|"+tab+"|"+(data.getInt("index")+delta));}
	private void button(String text,int dx,int dy,int w,Runnable run){
		addRenderableWidget(new SiteButton(font,Component.literal(text),x+dx,y+dy,w,17,0xff493925,GOLD,0xffb77913,run));
	}
	private ListTag rows(){return data.getList("rows",Tag.TAG_COMPOUND);}

	@Override protected void init(){
		if(DeviceScreen.phone()){initPhone();return;}
		x=(width-312)/2; y=(height-224)/2;
		if(!(net.minecraft.client.Minecraft.getInstance().screen instanceof DeviceScreen<?>)) button("×",286,4,20,this::onClose);
		for(int i=0;i<TABS.length;i++){
			int k=i;
			button(LABELS[i],6+i*60,26,59,()->{message="";open(TABS[k]);});
		}
		if(tab.equals("new")) { compose(); return; }
		if(data.getInt("index")>0) button("<",258,201,22,()->refresh(-1));
		if(data.getBoolean("more")) button(">",282,201,22,()->refresh(1));
		for(int i=0;i<rows().size();i++){
			var row=rows().getCompound(i);
			long id=row.getLong("id");
			int top=49+i*50;
			if(tab.equals("free")) button("Взять",240,top+14,63,()->ask("take|free|0|"+id));
			if(tab.equals("mine")){
				boolean picked=row.getBoolean("picked");
				button(picked?"Сдать":"Забрать",240,top+3,63,()->ask((picked?"finish":"pickup")+"|mine|0|"+id));
				button(cancel==id?"Точно?":"Отказ",240,top+24,63,()->{
					if(cancel==id) ask("lost|mine|0|"+id);
					else {cancel=id;message="Отказ без оплаты. Подтвердите";age=0;rebuildWidgets();}
				});
			}
		}
	}

	private int phoneRow;
	private void initPhone(){
		x=y=0;
		String[] labels={"Заказы","В работе","Трек","История"};
		int[] tabs={0,1,3,4};
		for(int i=0;i<4;i++){
			int k=i;
			button((tab.equals(TABS[tabs[i]])?"• ":"")+labels[i],5+i%2*70,23+i/2*19,68,()->{phoneRow=0;open(TABS[tabs[k]]);});
		}
		phoneRow=Math.clamp(phoneRow,0,Math.max(0,rows().size()-1));
		if(!rows().isEmpty()){
			var row=rows().getCompound(phoneRow);
			long id=row.getLong("id");
			if(tab.equals("free"))button("Взять заказ",6,149,136,()->ask("take|free|0|"+id));
			if(tab.equals("mine")){
				boolean picked=row.getBoolean("picked");
				button(picked?"Сдать":"Забрать",6,149,67,()->ask((picked?"finish":"pickup")+"|mine|0|"+id));
				button(cancel==id?"Точно?":"Отказ",75,149,67,()->{
					if(cancel==id) ask("lost|mine|0|"+id);
					else {cancel=id;rebuildWidgets();}
				});
			}
		}
		if(phoneRow>0 || data.getInt("index")>0)button("‹",6,181,29,()->{
			if(phoneRow>0){phoneRow--;rebuildWidgets();}else refresh(-1);
		});
		if(phoneRow+1<rows().size() || data.getBoolean("more"))button("›",113,181,29,()->{
			if(phoneRow+1<rows().size()){phoneRow++;rebuildWidgets();}else {phoneRow=0;refresh(1);}
		});
	}
	private void renderPhone(GuiGraphics g){
		PhoneAppStyle.title(g,font,16,"Доставка");
		if(rows().isEmpty())text(g,"Здесь пока нет заказов",8,96,132,MUTED);
		else{
			var row=rows().getCompound(phoneRow);
			g.fill(6,66,142,146,0xff1d283a);
			text(g,"№"+row.getLong("id")+" · "+row.getString("status"),10,70,128,GOLD);
			int line=83;
			for(String value:new String[]{row.getString("info"),"Из: "+row.getString("a"),"В: "+row.getString("b")}){
				var lines=font.split(Component.literal(value),128);
				for(int i=0;i<Math.min(lines.size(),2);i++){g.drawString(font,lines.get(i),10,line,LIGHT,false);line+=9;}
			}
		}
		text(g,message,6,169,136,GOLD);
		text(g,rows().isEmpty()?"":(phoneRow+1)+" / "+rows().size(),57,185,52,MUTED);
	}

	private void compose(){
		if(data.getString("here").isEmpty()) return;
		if(data.contains("quote")){
			button("Изменить",9,159,120,()->open("new"));
			button("Оплатить и отправить",133,159,170,()->{selected.clear();ask("send|track|0");});
			return;
		}
		var points=data.getCompound("points");
		var keys=new ArrayList<>(new TreeSet<>(points.getAllKeys()));
		if(!keys.contains(point)) point=keys.isEmpty()?"":keys.getFirst();
		nick=new EditBox(font,x+9,y+52,135,17,Component.literal("Получатель"));
		nick.setMaxLength(32);
		nick.setFilter(v->!v.contains("|"));
		nick.setHint(Component.literal("Ник или № паспорта"));
		nick.setValue(recipient);
		nick.setResponder(v->recipient=v);
		addRenderableWidget(nick);
		button("Адрес  ›",9,76,80,()->{
			if(!keys.isEmpty()) point=keys.get((keys.indexOf(point)+1)%keys.size());
		});
		button(urgent?"Срочно":"Обычно",9,133,98,()->{urgent=!urgent;rebuildWidgets();});
		button("Рассчитать",9,158,98,()->{
			if(selected.isEmpty() || point.isEmpty() || recipient.isBlank()){message="Укажите адрес, получателя и вещи";age=0;return;}
			String slots=selected.stream().map(String::valueOf).collect(Collectors.joining(","));
			ask("quote|new|0|"+point+"|"+recipient+"|"+slots+"|"+(urgent?1:0));
		});
	}

	private int slot(double mx,double my){
		double dx=mx-x-140,dy=my-y-105;
		if(dx<0 || dx>=162 || dy<0 || dy>=72) return -1;
		return ((int)dy/18*9+(int)dx/18+9)%36;
	}
	@Override public boolean mouseClicked(double mx,double my,int key){
		if(DeviceScreen.phone()) return super.mouseClicked(mx,my,key);
		int i=slot(mx,my);
		if(tab.equals("new") && !data.contains("quote") && !data.getString("here").isEmpty() && i>=0){
			if(!selected.remove(i) && selected.size()<9 && !minecraft.player.getInventory().getItem(i).isEmpty()) selected.add(i);
			return true;
		}
		return super.mouseClicked(mx,my,key);
	}

	@Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
		if(DeviceScreen.phone()){PhoneAppStyle.background(g);return;}
		g.fill(x,y,x+312,y+224,0xff201e24);
		g.fill(x,y,x+312,y+2,GOLD);
	}
	private void text(GuiGraphics g,String value,int dx,int dy,int width,int color){
		g.drawString(font,font.plainSubstrByWidth(value,width),x+dx,y+dy,color,false);
	}
	@Override public void render(GuiGraphics g,int mx,int my,float dt){
		super.render(g,mx,my,dt);
		if(DeviceScreen.phone()){renderPhone(g);return;}
		AppStoreScreen.icon(g,16,x+6,y+5,16);
		text(g,"MineDelivery",26,9,81,GOLD);
		text(g,data.getString("here").isEmpty()?"Служба доставки":"Постамат  /  "+data.getString("here"),110,9,170,MUTED);
		for(int i=0;i<TABS.length;i++) if(tab.equals(TABS[i])) g.fill(x+7+i*60,y+43,x+64+i*60,y+45,GOLD);
		text(g,message,8,205,248,GOLD);
		if(tab.equals("new")){
			if(data.getString("here").isEmpty()){
				text(g,"Отправка доступна у постамата",16,75,280,GOLD);
				text(g,"Откройте постамат → MineDelivery → Отправить.",16,97,286,LIGHT);
				text(g,"Нужны вещи и ник или номер паспорта адресата.",16,114,286,MUTED);
			}else if(data.contains("quote")){
				var q=data.getCompound("quote");
				text(g,"Кому: "+data.getString("recipient"),12,64,286,LIGHT);
				text(g,"Куда: "+q.getString("b"),12,86,286,LIGHT);
				text(g,q.getString("info"),12,109,286,GOLD);
				text(g,"Стопок к отправке: "+selected.size(),12,131,286,MUTED);
			}else{
				text(g,"До 9 целых стопок",158,57,145,MUTED);
				text(g,point.isEmpty()?"Нет второго постамата":data.getCompound("points").getString(point),95,80,208,LIGHT);
				text(g,"Выбрано: "+selected.size(),10,110,114,GOLD);
				for(int i=0;i<36;i++){
					int left=x+140+i%9*18,top=y+105+((i+27)%36)/9*18;
					g.fill(left,top,left+17,top+17,selected.contains(i)?0xffb8811d:0xff34485d);
					var stack=minecraft.player.getInventory().getItem(i);
					g.renderItem(stack,left,top);
					g.renderItemDecorations(font,stack,left,top);
				}
				int i=slot(mx,my);
				if(i>=0 && !minecraft.player.getInventory().getItem(i).isEmpty()) g.renderTooltip(font,minecraft.player.getInventory().getItem(i),mx,my);
			}
			return;
		}
		if(rows().isEmpty()) text(g,tab.equals("free")?"Нужны два постамата в разных чанках или новые заказы":"Здесь пока нет заказов",8,96,296,MUTED);
		for(int i=0;i<rows().size();i++){
			var row=rows().getCompound(i);
			int t=49+i*50;
			g.fill(x+6,y+t,x+237,y+t+46,0xff22364c);
			text(g,"№"+row.getLong("id")+"  "+row.getString("info"),10,t+3,224,GOLD);
			text(g,"Из: "+row.getString("a"),10,t+14,224,LIGHT);
			text(g,"В: "+row.getString("b"),10,t+25,224,LIGHT);
			text(g,row.getString("status")+" · "+row.getString("dim"),10,t+36,224,MUTED);
			if(mx>=x+6 && mx<x+237 && my>=y+t && my<y+t+46)
				g.renderTooltip(font,font.split(Component.literal(row.getString("info")+"\n"+row.getString("a")+" → "+row.getString("b")),230),mx,my);
		}
	}
}
