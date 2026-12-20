package minerp.client.gui;

import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

final class MineJobsScreen extends Screen {
	private static final String[] TABS={"free","mine","ads","work"};
	private static final String[] NAMES={"Заказы","Мои","Доска","Работа"};
	private static final String[] TYPES={"hire","build","sell","buy","rent"};
	private static final String[] LABELS={"Найм","Стройка","Продам","Куплю","Аренда"};
	private static final int LIGHT=0xffedf6ff, DIM=0xffb0c6d9, GREEN=0xff71ecc1;
	private CompoundTag data=new CompoundTag();
	private String tab="free",form="",notice="",quantity="1",price="",body="";
	private int page,slot,category;
	private long submitted;

	private MineJobsScreen() { super(Component.literal("MineJobs")); }

	static void open() {
		if(!OfflineNotice.connected()) return;
		var screen=new MineJobsScreen();
		DeviceScreen.open(screen);
		screen.request("list",false);
	}

	static void receive(CompoundTag data) {
		var player=Minecraft.getInstance().player;
		if(player==null || !(player.containerMenu instanceof NotebukScreenMenu
				|| player.containerMenu instanceof minerp.world.inventory.TelefonMenu)
				|| !(DeviceScreen.current() instanceof MineJobsScreen s)) return;
		s.data=data;
		s.submitted=0;
		s.tab=data.getString("tab");
		s.page=data.getInt("index");
		s.notice=data.getString("message");
		s.form="";
		s.rebuildWidgets();
	}

	@Override public boolean isPauseScreen() { return false; }
	@Override public void onClose() {
		if(!form.isEmpty()) compose("");
		else DeviceScreen.close(this);
	}

	private void request(String action,String... args) { request(action,true,args); }

	private void request(String action,boolean guard,String... args) {
		if(!OfflineNotice.connected()) return;
		if(guard && (action.equals("ad") || action.equals("post"))) submitted=net.minecraft.Util.getMillis()+4000;
		CivicScreen.ask("jobs:"+action+"|"+tab+"|"+page+(args.length==0?"":"|"+String.join("|",args)));
	}

	private void compose(String next) {
		form=next;
		notice="";
		rebuildWidgets();
	}

	private SiteButton button(int x,int y,int w,String text,Runnable run) {
		return addRenderableWidget(new SiteButton(font,Component.literal(text),x,y,w,17,0xff234357,LIGHT,0xff147963,run));
	}

	private void field(int x,int y,int w,String label,String initial,int max,java.util.function.Consumer<String> save) {
		var box=addRenderableWidget(new EditBox(font,x,y,w,17,Component.literal(label)));
		box.setMaxLength(max);
		box.setFilter(v->!v.contains("|") && (max==90 || v.matches("[0-9]*")));
		box.setValue(initial);
		box.setResponder(save);
	}

	private ListTag rows() { return data.getList("rows",Tag.TAG_COMPOUND); }

	@Override protected void init() {
		if(!form.isEmpty()) {
			button(231,3,61,"Назад",()->compose(""));
			if(form.equals("post")) {
				for(int i=0;i<9;i++) {
					int index=i;
					button(7+i*33,37,29,"",()->slot=index).selected(()->slot==index);
				}
				field(7,86,86,"Количество",quantity,2,v->quantity=v);
				field(107,86,105,"Сумма",price,7,v->price=v);
			} else {
				for(int i=0;i<TYPES.length;i++) {
					int index=i;
					button(6+i*60,29,58,LABELS[i],()->category=index).selected(()->category==index);
				}
				field(7,64,298,"Текст объявления",body,90,v->body=v);
			}
			button(194,126,111,"Опубликовать",this::submit);
			return;
		}
		for(int i=0;i<TABS.length;i++) {
			String key=TABS[i];
			button(25+i*52,4,50,NAMES[i],()->CivicScreen.ask("jobs:list|"+key+"|0")).selected(()->tab.equals(key));
		}
		button(233,4,59,"Обновить",()->request("list"));
		if(tab.equals("work")) {
			boolean joined=data.getBoolean("electric");
			button(7,123,150,joined?"Уйти с работы":"Стать электриком",()->request(joined?"quit":"join"));
			if(data.getBoolean("officer")) button(161,123,144,"На вызов",()->request("respond"));
			if(!rows().isEmpty()) button(7,26,96,"Показать заказы",()->CivicScreen.ask("jobs:list|free|0"));
			return;
		}
		boolean ads=tab.equals("ads");
		button(5,25,108,ads?"+ Объявление":"+ Заказ",()->compose(ads?"ad":"post"));
		if(page>0) button(232,25,24,"<",()->CivicScreen.ask("jobs:list|"+tab+"|"+(page-1)));
		if(data.getBoolean("more")) button(284,25,24,">",()->CivicScreen.ask("jobs:list|"+tab+"|"+(page+1)));
		for(int i=0;i<rows().size();i++) {
			var row=rows().getCompound(i);
			String action=row.getString("action"),id=Long.toString(row.getLong("id"));
			String request=row.getString("request");
			String name=request.isEmpty()?switch(action) {
				case "take" -> "Взять";
				case "finish" -> "Сдать";
				case "cancel" -> "Отменить";
				case "leave" -> "Отказ";
				case "collect" -> "Получить";
				default -> "";
			}:switch(request.substring(0,request.indexOf('|'))) {
				case "repair" -> "Ремонт";
				case "respond" -> "Выезд";
				default -> "";
			};
			int y=49+i*26;
			if(!name.isEmpty()) button(247,y,59,name,()->{
				if(request.isEmpty()) request(action,id);
				else CivicScreen.ask("jobs:"+request.substring(0,request.indexOf('|'))+"|"+tab+"|"+page+"|"+request.substring(request.indexOf('|')+1));
			});
			if(row.getBoolean("canLeave") && !action.equals("leave"))
				button(200,y,45,"Отказ",()->request("leave",id));
		}
	}

	private void submit() {
		if(submitted>net.minecraft.Util.getMillis()) return;
		if(form.equals("ad")) {
			if(body.isBlank()) { notice="Введите текст объявления"; return; }
			request("ad",TYPES[category],body.strip());
		} else {
			if(minecraft.player.getInventory().getItem(slot).isEmpty()) { notice="Выберите образец на панели"; return; }
			int count=quantity.isEmpty()?0:Integer.parseInt(quantity);
			int amount=price.isEmpty()?0:Integer.parseInt(price);
			if(count<1 || count>64 || amount<1 || amount>1000000) { notice="Допустимо 1–64 шт. и 1–1 000 000 Lr"; return; }
			request("post",Integer.toString(slot),quantity,price);
		}
	}

	private void text(GuiGraphics g,String value,int x,int y,int w,int color) {
		g.drawString(font,SiteButton.fit(font,value,w),x,y,color,false);
	}

	@Override public void render(GuiGraphics g,int mx,int my,float delta) {
		g.fill(0,0,312,170,0xff101d2e);
		g.fill(0,0,312,23,0xff0a1626);
		g.fill(0,0,312,2,GREEN);
		AppStoreScreen.icon(g,minerp.data.AppLibrary.JOBS,5,5,16);
		String hover="";
		if(form.equals("post")) {
			text(g,"Заказ на поставку",26,8,214,GREEN);
			text(g,"Образец из быстрого доступа",7,25,298,DIM);
			var sample=minecraft.player.getInventory().getItem(slot);
			text(g,sample.isEmpty()?"Пустой слот":sample.getHoverName().getString(),7,57,298,LIGHT);
			text(g,"Штук",7,74,90,DIM);
			text(g,"Всего, Lr",107,74,105,DIM);
			text(g,"Вся сумма резервируется при публикации",7,110,298,DIM);
		} else if(form.equals("ad")) {
			text(g,"Новое объявление",26,8,214,GREEN);
			text(g,"Описание   "+body.length()+" / 90",7,52,290,DIM);
			g.drawWordWrap(font,Component.literal(body),7,87,296,LIGHT);
		} else if(tab.equals("work")) {
			text(g,"Выполнено заказов   "+data.getInt("completed"),7,31,297,GREEN);
			g.drawWordWrap(font,Component.literal(data.getString("jobs")),7,46,298,LIGHT);
			if(!rows().isEmpty()) {
				for(int i=0;i<Math.min(3,rows().size());i++) {
					var row=rows().getCompound(i);
					int y=56+i*14;
					text(g,row.getString("title")+"  ·  "+row.getString("detail"),7,y,296,LIGHT);
				}
			} else {
				g.drawWordWrap(font,Component.literal("Выберите заказ. Для поставки соберите вещи в инвентаре и нажмите «Сдать» в разделе «Мои». Для выезда следуйте по координатам."),7,62,298,DIM);
			}
		} else {
			text(g,"MineJobs",121,30,98,GREEN);
			if(page>0 || data.getBoolean("more")) text(g,Integer.toString(page+1),261,30,22,DIM);
			if(rows().isEmpty()) text(g,tab.equals("ads")?"Объявлений пока нет":"Нет заказов",8,80,288,DIM);
			for(int i=0;i<rows().size();i++) {
				var row=rows().getCompound(i);
				int y=45+i*26,w=row.getBoolean("canLeave")?188:row.getString("action").isEmpty()?294:234;
				g.fill(4,y,308,y+25,i%2==0?0xff1a3348:0xff162a40);
				text(g,row.getString("title"),8,y+3,w,LIGHT);
				text(g,row.getString("detail"),8,y+14,w,DIM);
				if(mx>=4 && mx<8+w && my>=y && my<y+25 && (font.width(row.getString("title"))>w || font.width(row.getString("detail"))>w))
					hover=row.getString("title")+" · "+row.getString("detail");
			}
		}
		text(g,notice,6,155,300,GREEN);
		if(my>=152 && font.width(notice)>300) hover=notice;
		for(var widget:renderables) widget.render(g,mx,my,delta);
		if(form.equals("post")) for(int i=0;i<9;i++) g.renderItem(minecraft.player.getInventory().getItem(i),13+i*33,37);
		if(!hover.isEmpty()) {
			g.pose().pushPose();
			g.pose().translate(0,0,350);
			int y=my>93?25:99;
			g.fill(3,y,309,y+49,0xff06101e);
			g.drawWordWrap(font,Component.literal(hover),8,y+5,296,LIGHT);
			g.pose().popPose();
		}
	}
}
