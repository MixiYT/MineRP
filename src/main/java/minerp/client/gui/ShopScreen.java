package minerp.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class ShopScreen extends Screen {
	private static final int PAPER=0xffeff4fa, INK=0xff132944, MUTED=0xff506881, GREEN=0xff00745f,
			MINT=0xffb5f3df, WHITE=0xffffffff, BLUE=0xffdce9f8;
	private static final int PAGE=4;
	private enum Tab {
		GOODS("Товары"), CART("Корзина"), RECEIPTS("Чеки"), STOCK("Склад"), HISTORY("Продажи"),
		STAFF("Кассир"), QUEUE("Заказы"), SAMPLE("Витрина");
		final String title;
		Tab(String title) { this.title=title; }
	}
	private final List<Tab> tabs=new ArrayList<>();
	private final List<CompoundTag> rows=new ArrayList<>();
	private final ItemStack[] icons=new ItemStack[PAGE];
	private CompoundTag data;
	private Tab tab;
	private boolean shelf, stock, owner, staffed;
	private int x,y,page;
	private EditBox input;
	private String price="", nick="";
	private String confirm="";
	private boolean waiting;
	private int waitTicks;

	private ShopScreen() { super(Component.literal("Магазин")); }

	static void receive(CompoundTag data) {
		var mc=Minecraft.getInstance();
		if(mc.player==null) return;
		boolean initial=data.getBoolean("initial");
		if(!initial && !(mc.screen instanceof ShopScreen)) return;
		boolean existing=mc.screen instanceof ShopScreen;
		var screen=existing?(ShopScreen)mc.screen:new ShopScreen();
		screen.data=data;
		screen.waiting=false;
		screen.confirm="";
		if(initial) {
			screen.page=0;
			screen.tab=null;
			screen.price=screen.nick="";
		}
		if(existing) screen.rebuildWidgets(); else mc.setScreen(screen);
	}

	private void send(String action) {
		if(waiting) return;
		waiting=true;
		waitTicks=0;
		CivicScreen.ask("shop:"+data.getLong("token")+" "+action);
	}

	@Override public boolean isPauseScreen() { return false; }
	@Override public void onClose() { CivicScreen.ask("shop:"+data.getLong("token")+" close"); super.onClose(); }
	@Override public void tick() { if(waiting && ++waitTicks>100) waiting=false; }

	private void change(Tab next,int index) {
		tab=next;
		page=index;
		confirm="";
		rebuildWidgets();
	}
	private void verify(String action) {
		if(confirm.equals(action)) send(action);
		else { confirm=action; rebuildWidgets(); }
	}
	private SiteButton button(String label,int dx,int dy,int w,boolean strong,Runnable run) {
		return addRenderableWidget(new SiteButton(font,Component.literal(label),x+dx,y+dy,w,17,
				strong?MINT:BLUE,strong?GREEN:INK,GREEN,run));
	}
	private void command(String label,int dx,int dy,int w,String action,boolean check) {
		boolean asking=check && confirm.equals(action);
		button(asking?"Точно?":label,dx,dy,w,true,()->{if(check) verify(action); else send(action);});
	}
	private void field(boolean money,int dx,int dy,int w) {
		String hint=money?"Цена, Lr":"Ник игрока";
		input=addRenderableWidget(new EditBox(font,x+dx,y+dy,w,17,Component.literal(hint)));
		input.setHint(Component.literal(hint));
		input.setMaxLength(money?9:16);
		input.setFilter(s->s.matches(money?"[0-9]*":"[A-Za-z0-9_]*"));
		input.setValue(money?price:nick);
		input.setResponder(s->{if(money) price=s; else nick=s;});
	}
	private boolean products() { return tab==Tab.GOODS || tab==Tab.STOCK || tab==Tab.CART || tab==Tab.SAMPLE; }
	private int pages() { return Math.max(1,(rows.size()+PAGE-1)/PAGE); }
	private int count() { return Math.min(PAGE,rows.size()-page*PAGE); }

	@Override protected void init() {
		x=(width-312)/2;
		y=(height-230)/2;
		String kind=data.getString("kind");
		shelf=kind.equals("shop_shelf");
		stock=kind.equals("shop_stock");
		staffed=kind.equals("shop_register");
		owner=data.getBoolean("owner");
		tabs.clear();
		if(stock) {
			tabs.add(Tab.STOCK);
			if(owner || data.getBoolean("admin")) tabs.add(Tab.HISTORY);
		} else {
			tabs.add(Tab.GOODS);
			tabs.add(Tab.CART);
			if(!shelf) tabs.add(Tab.RECEIPTS);
			if(staffed && data.getBoolean("staff")) tabs.add(Tab.QUEUE);
			if(staffed && owner) tabs.add(Tab.STAFF);
			if(shelf && owner) tabs.add(Tab.SAMPLE);
		}
		if(!tabs.contains(tab)) tab=tabs.getFirst();
		button("Обновить",224,5,60,false,()->send("refresh"));
		button("×",287,5,18,false,this::onClose);
		int w=298/tabs.size();
		for(int i=0;i<tabs.size();i++) {
			Tab target=tabs.get(i);
			button(target.title,7+i*w,27,w-2,false,()->change(target,0)).selected(()->tab==target);
		}
		rows.clear();
		String key=switch(tab) {
			case RECEIPTS -> "receipts";
			case QUEUE -> "pending";
			case HISTORY -> "history";
			case STAFF -> "";
			default -> "products";
		};
		for(var tag:data.getList(key,Tag.TAG_COMPOUND)) {
			var row=(CompoundTag)tag;
			if(tab==Tab.CART && row.getInt("qty")==0) continue;
			if(tab==Tab.GOODS && shelf && row.getInt("id")!=data.getInt("sample")) continue;
			rows.add(row);
		}
		page=Math.clamp(page,0,pages()-1);
		for(int i=0;i<count();i++) {
			var row=rows.get(page*PAGE+i);
			if(products()) icons[i]=ItemStack.parseOptional(minecraft.player.registryAccess(),row.getCompound("item"));
			int t=53+29*i, id=row.getInt("id");
			long receipt=row.getLong("id");
			switch(tab) {
				case CART, GOODS -> {
					button("−",225,t,20,false,()->send("sub "+id)).active=row.getInt("qty")>0;
					button("+",280,t,20,true,()->send("add "+id)).active=row.getInt("qty")<Math.min(64,row.getInt("stock")) && (!shelf || id==data.getInt("sample"));
				}
				case SAMPLE -> {
					boolean shown=id==data.getInt("sample");
					command(shown?"Снять":"Выставить",225,t,75,"sample "+(shown?-1:id),false);
				}
				case STOCK -> {
					if(owner) {
						button("Цена",201,t,42,false,()->send("price "+id+" "+price))
							.setTooltip(Tooltip.create(Component.literal("Ввести цену внизу и нажать здесь")));
						if(row.getInt("stock")==0) command("Убрать",245,t,55,"delist "+id,true);
						else command("Забрать",245,t,55,"take "+id,false);
					}
				}
				case RECEIPTS -> command("Возврат",235,t,65,"refund "+receipt,true);
				case QUEUE -> {
					command("Принять",189,t,56,"approve "+receipt,true);
					command("Отказ",247,t,53,"deny "+receipt,false);
				}
				default -> {}
			}
		}
		if(pages()>1) {
			button("<",226,166,19,false,()->change(tab,page-1)).active=page>0;
			button(">",285,166,19,false,()->change(tab,page+1)).active=page+1<pages();
		}
		switch(tab) {
			case STOCK -> {
				if(owner) {
					field(true,8,189,72);
					button("На склад",84,189,75,true,()->send("deposit "+price))
						.setTooltip(Tooltip.create(Component.literal("Вся стопка из руки. Цена за штуку в Lr")));
					command("Вывести в LayBank",163,189,141,"withdraw",true);
				}
			}
			case STAFF -> {
				field(false,13,99,167);
				button("Назначить игрока",185,99,114,true,()->send("hire "+nick));
				command("Нанять NPC",13,125,133,"npc",false);
				command("Уволить",151,125,148,"fire",true);
			}
			case CART -> {
				command(data.getBoolean("waiting")?"Отменить":"Очистить",8,189,79,"clear",false);
				if(!shelf) {
					boolean open=!data.getBoolean("waiting") && data.getLong("total")>0 && (!staffed || !data.getString("seller").isBlank());
					button(confirm.equals("cash")?"Подтвердить":"Наличными",91,189,104,true,()->verify("cash")).active=open;
					button(confirm.equals("card")?"Подтвердить":"Картой",199,189,105,true,()->verify("card")).active=open;
				}
			}
			case GOODS -> button("К корзине  →",198,189,106,true,()->change(Tab.CART,0));
			default -> {}
		}
	}

	private void label(GuiGraphics g,String text,int dx,int dy,int w,int color) {
		g.drawString(font,SiteButton.fit(font,text,w),x+dx,y+dy,color,false);
	}
	private String seller() {
		String name=data.getString("seller");
		return !staffed?"Самообслуживание":name.isBlank()?"Касса закрыта":"Кассир · "+name;
	}
	private String hint() {
		if(waiting) return "Запрос отправлен…";
		if(!confirm.isEmpty()) return "Нажмите ещё раз для подтверждения";
		if(data.getBoolean("waiting")) return "Ожидаем кассира. Закрытие окна отменит запрос";
		if(!data.getString("message").isBlank()) return data.getString("message");
		return switch(tab) {
			case GOODS, CART -> shelf?"Оплата на кассе магазина":seller();
			case STOCK -> "Цена за 1 шт. · На склад поступает стопка из руки";
			case QUEUE -> "Нажмите «Обновить», чтобы увидеть новые заказы";
			case STAFF -> "Зарплату сотруднику выплачивает владелец";
			case HISTORY -> "Налог перечисляется в казну после срока возврата";
			case SAMPLE -> "Выберите товар для этой полки";
			case RECEIPTS -> "Возврат по чеку действует 15 активных минут";
		};
	}
	@Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {
		g.fill(0,0,width,height,0x99091222);
		g.fill(x,y,x+312,y+230,PAPER);
		g.fill(x,y,x+312,y+25,INK);
		g.fill(x,y+210,x+312,y+230,INK);
		g.fill(x+7,y+6,x+10,y+19,MINT);
		for(int i=0;i<count();i++) {
			int top=y+48+29*i;
			g.fill(x+7,top,x+305,top+27,WHITE);
			g.fill(x+7,top,x+9,top+27,products() && rows.get(page*PAGE+i).getInt("stock")==0?0xffdb7852:MINT);
		}
	}

	@Override public void render(GuiGraphics g,int mx,int my,float dt) {
		super.render(g,mx,my,dt);
		String title=stock?"Склад":shelf?"Полка":staffed?"Касса":"Самообслуживание";
		label(g,title+"  /  "+data.getString("name"),15,9,205,WHITE);
		String tooltip="";
		ItemStack preview=ItemStack.EMPTY;
		for(int i=0;i<count();i++) {
			int top=48+i*29;
			boolean hover=mx>=x+9 && mx<x+199 && my>=y+top && my<y+top+27;
			var row=rows.get(page*PAGE+i);
			if(products()) {
				var item=icons[i];
				g.renderItem(item,x+14,y+top+5);
				if(hover) preview=item;
				int qty=row.getInt("qty"), price=row.getInt("price"), left=row.getInt("stock");
				String detail=price+" Lr  ·  "+(tab==Tab.CART?"Сумма "+(long)qty*price+" Lr":"Остаток "+left);
				if(tab==Tab.SAMPLE && row.getInt("id")==data.getInt("sample")) detail+="  ·  На полке";
				label(g,item.getHoverName().getString(),36,top+4,tab==Tab.STOCK?162:186,INK);
				label(g,detail,36,top+15,tab==Tab.STOCK?162:186,left<=3?0xff934118:MUTED);
				if(tab==Tab.GOODS || tab==Tab.CART) label(g,""+qty,251,top+9,28,GREEN);
			} else {
				int space=tab==Tab.HISTORY?282:tab==Tab.QUEUE?171:216;
				String info=row.getString("text"), lines=row.getString("lines");
				label(g,info,14,top+(lines.isBlank()?9:4),space,INK);
				label(g,lines,14,top+15,space,MUTED);
				if(hover) tooltip=info+(lines.isBlank()?"":"\n"+lines);
			}
		}
		if(rows.isEmpty() && tab!=Tab.STAFF) {
			String empty=switch(tab) {
				case CART -> "Корзина пуста";
				case QUEUE -> "Нет заказов на подтверждение";
				case RECEIPTS -> "Нет чеков для возврата";
				case HISTORY -> "Продаж пока нет";
				case GOODS -> shelf?"Полка пуста":"Нет товаров";
				default -> "Склад пока пуст";
			};
			label(g,empty,17,89,277,MUTED);
		}
		if(pages()>1) label(g,(page+1)+"/"+pages(),250,171,34,INK);
		int summary=pages()>1?214:294;
		switch(tab) {
			case GOODS, CART -> {
				label(g,"В корзине   "+data.getLong("total")+" Lr",9,171,summary,GREEN);
				if(tab==Tab.GOODS) label(g,"+  добавить    −  убрать",9,194,183,MUTED);
				else if(shelf) label(g,"Перейдите к кассе для оплаты",96,194,209,MUTED);
			}
			case STAFF -> {
				label(g,seller(),13,58,286,INK);
				label(g,"Введите ник игрока в сети или выберите NPC",13,78,286,MUTED);
				label(g,"Налог этой кассы   "+data.getInt("tax")+"%",13,164,286,GREEN);
			}
			case STOCK, HISTORY -> {
				if(owner) label(g,"Доступно "+data.getLong("balance")+"  ·  Резерв "+data.getLong("held")+" Lr",9,171,summary,GREEN);
				if(tab==Tab.HISTORY && data.getBoolean("admin")) label(g,"Казна   "+data.getLong("treasury")+" Lr",9,194,294,MUTED);
			}
			case RECEIPTS, QUEUE -> label(g,"Наведите на строку для деталей",9,171,summary,MUTED);
			default -> {}
		}
		label(g,hint(),9,216,294,MINT);
		if(my>=y+210 && my<y+230 && mx>=x && mx<x+312 && font.width(hint())>294) tooltip=hint();
		if(!preview.isEmpty()) g.renderTooltip(font,preview,mx,my);
		else if(!tooltip.isEmpty()) g.renderTooltip(font,font.split(Component.literal(tooltip),235),mx,my);
	}
}
