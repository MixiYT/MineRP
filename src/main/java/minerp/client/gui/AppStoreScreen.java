package minerp.client.gui;

import minerp.data.AppLibrary;
import minerp.network.MinerpModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.function.IntConsumer;

final class AppStoreScreen extends Screen {
	static final String[] names={"Браузер","TGram","VPN","Таймер","Карты","Калькулятор","Заметки","Рулетка","Блэкджек","Биржа","Paint","Пары","LayBank","LayZon","Огоньки","Стойки","Доставка","База МВД","MineHome","LayBank","LayZon","VPN","TGram","Калькулятор","Заметки","Паспорт","Доставка","MineHome","MineJobs","MineHealth"};
	private static final String[] icons={"app_browser","app_tgram","app_vpn","app_timer","app_maps","app_calc","app_notes","app_roulette","app_blackjack","app_exchange","app_paint","app_pairs","laybank","layzone","app_lights","rack","delivery","police","minehome","laybank","layzone","app_vpn","app_tgram","app_calc","app_notes","passport","delivery","minehome","minejobs","app_health"};
	private static final String[] details={"Поиск и сайты","Чаты и каналы","Защита сети","Обратный отсчёт","Город и метки","Вычисления","Личные записи","Игра на Lr","Карточная игра","Акции и крипта","Рисование","Игра на память","Счёт и платежи","Покупки","Головоломка","Майнинг и хостинг","Заказы курьера","Для сотрудников","Жильё и аренда","Счёт и платежи","Покупки","Защита сети","Чаты и каналы","Вычисления","Личные записи","Документы","Заказы курьера","Жильё и аренда","Работа и объявления","Страховка и долги"};
	private final boolean phone;
	private final int accent, panel;
	private final IntConsumer launch;
	private final ArrayList<Integer> rows=new ArrayList<>();
	private int x,y,page,filter,pending=-1,age,confirm=-1;
	private String query="";
	private boolean dirty;
	private EditBox search;
	private AppStoreScreen(boolean phone,IntConsumer launch) {
		super(Component.literal(phone?"Lay Market":"Minecrosoft Store"));
		this.phone=phone;
		this.launch=launch;
		accent=phone?0xff185e55:0xff225ccd;
		panel=phone?0xff334155:0xffe1ecff;
	}
	static void open(boolean phone,IntConsumer launch) { DeviceScreen.open(new AppStoreScreen(phone,launch)); CivicScreen.ask("install:status"); }
	static boolean has(int id) { return AppLibrary.has(Minecraft.getInstance().player.getData(MinerpModVariables.PLAYER_VARIABLES),id); }
	static void icon(GuiGraphics g,int id,int x,int y,int size) {
		if(id>=0 && id!=15 && id!=17 && id!=AppLibrary.JOBS && id!=AppLibrary.HEALTH) {
			g.blit(ResourceLocation.parse("minerp:textures/screens/"+icons[id]+".png"),x,y,0,0,size,size,size,size);
			return;
		}
		g.pose().pushPose();
		g.pose().translate(x,y,0);
		g.pose().scale(size/16f,size/16f,1);
		int bg=id==AppLibrary.JOBS?0xff08786e:id==AppLibrary.HEALTH?0xffb3243c:id==15?0xff14293d:id==17?0xff243f97:id==-2?0xff00866b:0xff1666da;
		g.fill(1,0,15,16,bg); g.fill(0,1,16,15,bg);
		if(id==AppLibrary.HEALTH) {
			g.fill(7,3,9,13,0xffffffff);
			g.fill(3,7,13,9,0xffffffff);
		} else if(id==AppLibrary.JOBS) {
			g.fill(5,2,11,5,0xffb5fff2);
			g.fill(6,3,10,5,bg);
			g.fill(2,5,14,13,0xff073c48);
			g.fill(2,4,14,8,0xffffda80);
			g.fill(2,9,14,12,0xffef9c39);
			g.fill(7,7,9,10,0xffffffff);
		} else if(id==15) {
			for(int i=2;i<=10;i+=4) { g.fill(2,i,14,i+3,0xff85c4e7);g.fill(3,i+1,9,i+2,bg);g.fill(11,i+1,13,i+2,0xff02ffaf); }
		} else if(id==17) {
			g.fill(3,3,13,10,0xffffcd61);g.fill(4,10,12,12,0xffffcd61);g.fill(6,12,10,14,0xffffcd61);
			g.fill(7,4,9,10,bg);g.fill(5,6,11,8,bg);
		} else {
			g.renderOutline(5,2,6,6,-1);g.fill(2,5,14,14,-1);
			if(id==-2) {g.fill(5,8,7,10,bg);g.fill(7,9,9,12,bg);g.fill(9,7,11,10,bg);}
			else for(int i=0;i<4;i++) g.fill(5+i%2*4,7+i/2*3,8+i%2*4,9+i/2*3,new int[]{0xfff35325,0xff81bc06,0xff05a6f0,0xffffba08}[i]);
		}
		g.pose().popPose();
	}
	@Override public boolean isPauseScreen(){return false;}
	@Override public void onClose(){DeviceScreen.close(this);}
	private SiteButton button(String text,int dx,int dy,int w,boolean strong,Runnable run) {
		return addRenderableWidget(new SiteButton(font,Component.literal(text),x+dx,y+dy,w,17,strong?accent:panel,strong || phone?-1:accent,accent,run));
	}
	private int percent,ping;
	private String status="";
	private int count(){return 3;}
	private int wide(){return phone?148:306;}
	static void progress(net.minecraft.nbt.CompoundTag d){
		if(DeviceScreen.current() instanceof AppStoreScreen s){
			s.pending=d.getInt("id");
			s.percent=Math.min(100,d.getInt("percent"));
			s.ping=d.getInt("ping");
			s.status=d.getString("message");
			s.age=0;
			s.dirty=true;
		}
	}
	private boolean paid(int id){
		return AppLibrary.cost(id)>0 && !minecraft.player.getData(MinerpModVariables.PLAYER_VARIABLES).ownsLayZon;
	}
	private void choose(int id) {
		if(has(id)){
			if(filter==0){onClose();launch.accept(id);return;}
			if(confirm!=id){confirm=id;rebuildWidgets();return;}
			CivicScreen.ask("install:remove/"+id);
			confirm=-1;return;
		}
		if(pending>=0)return;
		if(paid(id) && confirm!=id){confirm=id;rebuildWidgets();return;}
		confirm=-1;
		CivicScreen.ask("install:"+id);
	}
	private int previous=-1;
	@Override public void tick(){
		int mask=0;
		for(int i=1;i<AppLibrary.END;i++) if(has(i))mask|=1<<i;
		if(previous!=mask){previous=mask;dirty=true;}
		if(++age>60) status="";
		if(dirty){
			dirty=false;
			boolean focus=search.isFocused();
			int cursor=search.getCursorPosition();
			rebuildWidgets();
			if(focus){setFocused(search);search.setFocused(true);search.moveCursorTo(cursor,false);}
		}
	}
	@Override protected void init(){
		int w=wide();
		x=0;y=0;
		if(!(net.minecraft.client.Minecraft.getInstance().screen instanceof DeviceScreen<?>)) button("×",w-22,4,18,false,this::onClose);
		search=addRenderableWidget(new EditBox(font,8,27,w-16,16,Component.literal("Поиск")));
		search.setValue(query);
		search.setHint(Component.literal("Поиск приложений"));
		search.setResponder(q->{query=q;page=0;dirty=true;});
		for(int i=0;i<2;i++){
			int k=i;
			button(i==0?"Каталог":phone?"Мои":"Мои приложения",6+i*((w-12)/2),47,(w-14)/2,filter==i,()->{filter=k;page=0;confirm=-1;rebuildWidgets();});
		}
		rows.clear();
		for(int i=1;i<AppLibrary.END;i++)
			if(phone==AppLibrary.mobile(i) && (filter==0 || has(i)) && names[i].toLowerCase(java.util.Locale.ROOT).contains(query.toLowerCase(java.util.Locale.ROOT))) rows.add(i);
		page=Math.min(page,Math.max(0,(rows.size()-1)/count()));
		for(int i=0;i<count() && page*count()+i<rows.size();i++){
			int id=rows.get(page*count()+i);
			String label=has(id)?filter==0?"Открыть":confirm==id?"Точно?":"Удалить":id==pending?percent+"%":id==confirm?"Купить":paid(id)?"250 Lr":"Скачать";
			button(label,w-59,71+i*(phone?32:25),54,!has(id)||filter==1,()->choose(id)).active=pending<0 || has(id);
		}
		if(page>0) button("‹",5,height-20,20,false,()->{page--;rebuildWidgets();});
		if((page+1)*count()<rows.size()) button("›",w-25,height-20,20,false,()->{page++;rebuildWidgets();});
	}
	@Override public void render(GuiGraphics g,int mx,int my,float dt){
		int w=wide();
		if(phone){
			PhoneAppStyle.background(g);
			PhoneAppStyle.title(g,font,-2,"Lay Market");
		} else {
			g.fill(0,0,w,height,0xfff6f9fd);
			g.fill(0,0,w,24,panel);
			icon(g,-1,6,3,18);
			g.drawString(font,title,29,8,accent,false);
		}
		for(int i=0;i<count() && page*count()+i<rows.size();i++){
			int id=rows.get(page*count()+i),t=67+i*(phone?32:25);
			g.fill(4,t,w-4,t+(phone?31:24),phone?0xff1d283a:-1);
			icon(g,id,6,t+3,18);
			g.drawString(font,SiteButton.fit(font,names[id],phone?61:92),26,t+(phone?5:9),phone?0xffeef4ff:0xff162942,false);
			g.drawString(font,SiteButton.fit(font,details[id],phone?80:116),phone?7:120,t+(phone?21:9),phone?0xffa4b7ce:0xff526379,false);
		}
		if(rows.isEmpty()) UiStyle.drawCenteredText(g,font,"Пока пусто",w/2,104,phone?0xffa4b7ce:accent);
		String footer=pending>=0?percent+"% · "+ping+" мс":status.isEmpty()?(page+1)+" / "+Math.max(1,(rows.size()+count()-1)/count()):status;
		if(pending>=0)g.fill(5,height-24,5+(w-10)*percent/100,height-22,accent);
		UiStyle.drawCenteredText(g,font,footer,w/2,height-15,phone?0xffa4b7ce:accent);
		super.render(g,mx,my,dt);
	}
	@Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){}
}
