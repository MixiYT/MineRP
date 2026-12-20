package minerp.client.gui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;

public final class HomeScreen extends Screen {
	private static final int LIGHT=0xffeff6ff, ACCENT=0xff7be5bc, MUTED=0xffb3c9df;
	private static final String[] MODES={"off","sale","rent"}, KINDS={"building","flat","house"};
	private CompoundTag d;
	private String view="",message="",address="",price="",mode="off",kind="building",pin="";
	private int x,y,parent=-1,index;
	private EditBox field;
	private String hover;
	private boolean layered;
	private int mx,my;

	private HomeScreen() {super(Component.literal("MineHome"));}
	static void ask(String request) {CivicScreen.ask("home:"+request);}
	static void open(){ask("list|mine|0");}
	static void receive(CompoundTag data) {
		var mc=Minecraft.getInstance();
		if(mc.player==null) return;
		boolean existing=DeviceScreen.current() instanceof HomeScreen;
		var s=existing?(HomeScreen)DeviceScreen.current():new HomeScreen();
		String page=data.getString("view");
		if(page.equals("close")) {if(existing) s.onClose(); return;}
		if(page.equals("error")) {
			if(existing) s.message=data.getString("text");
			else mc.player.displayClientMessage(Component.literal(data.getString("text")),true);
			return;
		}
		s.view=page;
		s.message=data.getString("message");
		s.d=data;
		s.index=0;
		s.pin="";
		if(page.equals("detail")) {s.price="";s.mode="off";}
		if(existing) s.rebuildWidgets(); else { s.layered=mc.screen!=null; if(s.layered) DeviceScreen.open(s); else mc.setScreen(s); }
	}
	@Override public boolean isPauseScreen(){return false;}
	@Override public void onClose(){if(layered) DeviceScreen.close(this); else super.onClose();}
	private void page(String next){view=next;message="";index=0;rebuildWidgets();}
	private ListTag rows(String key){return d.getList(key,Tag.TAG_COMPOUND);}
	private int id(){return d.getInt("id");}
	private boolean building(){return d.getString("kind").equals("building");}
	private String offer(){return switch(d.getString("mode")){
		case "sale" -> "Продажа · "+d.getInt("price")+" Lr";
		case "rent" -> "Аренда · "+d.getInt("price")+" Lr";
		default -> d.getBoolean("occupied")?"Сдано в аренду":"Без объявления";
	};}
	private void button(String text,int left,int top,int width,Runnable action) {
		var control=new SiteButton(font,Component.literal(text),x+left,y+top,width,17,0xff205063,LIGHT,0xff007e72,action);
		if(DeviceScreen.phone() && !view.equals("mine") && !view.equals("catalog")) placePhone(control);
		addRenderableWidget(control);
	}
	private EditBox input(String hint,int left,int top,int w,int max,String value) {
		var box=new EditBox(font,x+left,y+top,w,17,Component.literal(hint));
		if(DeviceScreen.phone()) placePhone(box);
		box.setHint(Component.literal(hint));
		box.setMaxLength(max);
		box.setFilter(s->!s.contains("|"));
		box.setValue(value);
		return addRenderableWidget(box);
	}
	private int phoneControl,phoneRow;
	private void placePhone(AbstractWidget widget){
		int slot=phoneControl++;
		widget.setWidth(67);
		widget.setPosition(6+69*(slot%2),88+19*(slot/2));
	}
	private void initPhoneList(){
		x=y=0;
		button("Моё жильё",6,23,67,()->{phoneRow=0;open();});
		button("Каталог",75,23,67,()->{phoneRow=0;ask("list|catalog|0");});
		button("Энергия",6,43,136,()->ask("energy|0"));
		var list=rows("rows");
		phoneRow=Math.clamp(phoneRow,0,Math.max(0,list.size()-1));
		if(!list.isEmpty()){
			int id=list.getCompound(phoneRow).getInt("id");
			button("Открыть объект",6,147,136,()->ask("view|"+id));
		}
		int page=d.getInt("index");
		if(phoneRow>0 || page>0) button("‹",6,180,28,()->{
			if(phoneRow>0){phoneRow--;rebuildWidgets();}else ask("list|"+view+"|"+(page-1));
		});
		if(phoneRow+1<list.size() || d.getBoolean("more")) button("›",114,180,28,()->{
			if(phoneRow+1<list.size()){phoneRow++;rebuildWidgets();}else {phoneRow=0;ask("list|"+view+"|"+(page+1));}
		});
	}
	private void renderPhone(GuiGraphics g){
		PhoneAppStyle.title(g,font,18,"MineHome");
		if(view.equals("mine") || view.equals("catalog")){
			var list=rows("rows");
			if(list.isEmpty()) draw(g,"Пока нет объектов",9,89,130,MUTED);
			else {
				var row=list.getCompound(phoneRow);
				g.fill(6,63,142,141,0xff1d283a);
				draw(g,row.getString("name"),11,67,126,LIGHT);
				draw(g,row.getString("location"),11,80,126,MUTED);
				String mode=row.getString("mode");
				if(mode.equals("rent") || mode.equals("sale")){
					draw(g,mode.equals("rent")?"Аренда":"Продажа",11,92,126,ACCENT);
					draw(g,row.getInt("price")+" Lr",11,108,126,LIGHT);
				}
				draw(g,(phoneRow+1)+" / "+list.size(),56,184,55,MUTED);
			}
		} else {
			draw(g,d.getString("name"),8,25,132,LIGHT);
			draw(g,d.getString("location"),8,39,132,MUTED);
			if(view.equals("access")) draw(g,"PIN "+d.getString("pin")+" · "+d.getLong("pinMinutes")+" мин",8,53,132,ACCENT);
			else draw(g,offer(),8,53,132,ACCENT);
			if(d.getBoolean("resident")) draw(g,"Долг "+d.getLong("debt")+" Lr",8,67,132,LIGHT);
			if(view.equals("history") || view.equals("grants")){
				var list=rows(view);
				for(int i=0;i<5 && index+i<list.size();i++)draw(g,list.getCompound(index+i).getString("text"),8,28+i*11,132,LIGHT);
			}
		}
		draw(g,message,6,197,136,0xffffd08e);
		if(hover!=null)g.renderTooltip(font,font.split(Component.literal(hover),132),mx,my);
	}
	private void mode(int top) {
		for(int i=0;i<3;i++){
			int k=i;
			button((mode.equals(MODES[i])?"• ":"")+List.of("Скрыто","Продажа","Аренда").get(i),10+i*67,top,65,()->{
				mode=MODES[k];rebuildWidgets();
			});
		}
		var box=input("Цена Lr",213,top,86,9,price);
		box.setResponder(s->price=s);
		box.active=!mode.equals("off");
	}
	private String rate(){return mode.equals("off")?"0":price;}
	private void back(){button("‹ Объект",9,174,79,()->ask("view|"+id()));}
	private void survey() {
		for(int i=0;i<3;i++) {
			int k=i;
			button((kind.equals(KINDS[i])?"• ":"")+List.of("Многоэтажка","Квартира","Частный дом").get(i),10+i*98,53,96,()->{
				kind=KINDS[k];address="";parent=-1;rebuildWidgets();
			});
		}
		boolean flat=kind.equals("flat");
		if(flat) {
			var parents=rows("parents");
			String label=parent<0?"Выберите дом":parents.getCompound(parent).getString("name");
			button(font.plainSubstrByWidth(label,159)+" ›",10,81,184,()->{
				if(!parents.isEmpty()){parent=(parent+1)%parents.size();rebuildWidgets();}
				else message="Сначала зарегистрируйте многоэтажку";
			});
		}
		input(flat?"№ квартиры":"Адрес дома",flat?199:10,81,flat?100:289,flat?12:36,address).setResponder(s->address=s);
		if(!kind.equals("building")) mode(112);
		button("Проверить границы",10,170,289,()->{
			if(flat && parent<0 || address.isBlank()) {message="Заполните адрес и выберите дом для квартиры";return;}
			page("confirm");
		});
	}
	private void catalog() {
		button("Моё жильё",9,31,77,HomeScreen::open);
		button("Каталог",89,31,67,()->ask("list|catalog|0"));
		button("Энергия",159,31,79,()->ask("energy|0"));
		if(d.getInt("index")>0) button("‹",245,31,24,()->ask("list|"+view+"|"+(d.getInt("index")-1)));
		if(d.getBoolean("more")) button("›",274,31,24,()->ask("list|"+view+"|"+(d.getInt("index")+1)));
		for(int i=0;i<rows("rows").size();i++) {
			int id=rows("rows").getCompound(i).getInt("id");
			button("Открыть",231,62+35*i,67,()->ask("view|"+id));
		}
	}
	private void detail(){
		button("Моё жильё",9,174,90,HomeScreen::open);
		button("Каталог",103,174,80,()->ask("list|catalog|0"));
		if(building()) return;
		if(!d.getBoolean("owner") && !d.getString("mode").equals("off"))
			button(d.getString("mode").equals("rent")?"Снять":"Купить",10,114,135,()->page("deal"));
		if(d.getBoolean("owner") && !d.getBoolean("occupied")) button("Объявление",10,114,135,()->page("offer"));
		if(d.getBoolean("tenant")) button("Завершить аренду",10,114,135,()->page("leave"));
		if(d.getBoolean("manager")) button("Доступ",151,114,147,()->page("access"));
		if(d.getBoolean("resident")) {
			button("Вкл. свет",10,138,84,()->ask("light|"+id()+"|on"));
			button("Выкл. свет",97,138,86,()->ask("light|"+id()+"|off"));
			if(d.getLong("debt")>0 && d.getBoolean("manager"))
				button("Оплатить счёт",187,138,111,()->ask("pay|"+id()+"|"+d.getLong("debt")));
		}
		if(d.contains("history") || d.getBoolean("resident") || d.getBoolean("owner"))
			button("История",187,174,111,()->page("history"));
	}
	private void access(){
		field=input("Ник или номер паспорта",10,59,289,36,"");
		button("Выдать карту",10,81,139,()->ask("card|"+id()+"|"+field.getValue().strip()));
		button("Добавить жильца",153,81,146,()->ask("member|"+id()+"|"+field.getValue().strip()));
		var minutes=input("Минуты",10,128,73,5,"60");
		button("Новый PIN",88,128,99,()->ask("code|"+id()+"|"+minutes.getValue()));
		button("Отозвать PIN",191,128,108,()->ask("cancel|"+id()));
		button("Жильцы и карты",96,174,203,()->page("grants"));
		back();
	}
	private void history(){
		var list=rows(view);
		for(int i=0;i<5 && index+i<list.size() && view.equals("grants");i++){
			var g=list.getCompound(index+i);
			button("Отозвать",226,38+i*26,73,()->ask("revoke|"+id()+"|"+g.getString("type")+"|"+g.getString("uid")));
		}
		if(index>0) button("‹",240,174,25,()->{index-=5;rebuildWidgets();});
		if(index+5<list.size()) button("›",271,174,25,()->{index+=5;rebuildWidgets();});
		back();
	}

	@Override protected void init(){
		if(DeviceScreen.phone() && (view.equals("mine") || view.equals("catalog"))){initPhoneList();return;}
		x=(width-310)/2;y=(height-220)/2;
		phoneControl=0;
		if(DeviceScreen.phone()){x=y=0;}
		if(!(net.minecraft.client.Minecraft.getInstance().screen instanceof DeviceScreen<?>)) button("×",282,5,21,this::onClose);
		switch(view){
			case "survey" -> survey();
			case "confirm" -> {
				button("Назад",10,170,85,()->page("survey"));
				button("Зарегистрировать",99,170,199,()->{
					int building=parent<0?0:rows("parents").getCompound(parent).getInt("id");
					ask("create|"+kind+"|"+building+"|"+address+"|"+mode+"|"+(kind.equals("building")?"0":rate()));
				});
			}
			case "mine","catalog" -> catalog();
			case "detail" -> detail();
			case "access" -> access();
			case "history","grants" -> history();
			case "offer" -> {
				mode(91);back();
				button("Сохранить",96,174,203,()->ask("offer|"+id()+"|"+mode+"|"+rate()));
			}
			case "leave","deal" -> {
				back();
				button("Подтверждаю",96,174,203,()->ask(view.equals("leave")?"leave|"+id():
						"deal|"+id()+"|"+d.getString("mode")+"|"+d.getInt("price")+"|"+d.getLong("version")));
			}
			case "pin" -> {
				field=input("6 цифр",78,88,154,6,pin);
				field.setResponder(s->pin=s);
				setInitialFocus(field);
				button("Открыть",78,120,154,()->ask("pin|"+field.getValue()));
			}
		}
	}

	private void line(GuiGraphics g,String value,int top,int color){draw(g,value,11,top,287,color);}
	private void draw(GuiGraphics g,String s,int dx,int dy,int w,int color){
		g.drawString(font,font.plainSubstrByWidth(s,w),x+dx,y+dy,color,false);
		if(font.width(s)>w && mx>=x+dx && mx<x+dx+w && my>=y+dy && my<y+dy+10) hover=s;
	}
	@Override public void renderBackground(GuiGraphics g,int mx,int my,float dt){
		if(DeviceScreen.phone()){PhoneAppStyle.background(g);return;}
		g.fill(x,y,x+310,y+220,0xff0e1c2a);
		g.fill(x,y,x+310,y+26,0xff153745);
		g.fill(x,y,x+310,y+2,ACCENT);
		if(view.equals("mine") || view.equals("catalog"))
			for(int i=0;i<rows("rows").size();i++) g.fill(x+8,y+54+35*i,x+301,y+86+35*i,0xff213749);
	}
	@Override public void render(GuiGraphics g,int mouseX,int mouseY,float dt){
		mx=mouseX;my=mouseY;hover=null;
		super.render(g,mx,my,dt);
		if(DeviceScreen.phone()){renderPhone(g);return;}
		String heading=switch(view){
			case "survey" -> "Регистратор";
			case "confirm" -> "Проверка участка";
			case "catalog" -> "Каталог";
			case "mine" -> "Моё жильё";
			case "pin" -> "Гостевой вход";
			case "access","grants" -> "Доступ";
			case "history" -> "История";
			case "offer" -> "Объявление";
			case "deal" -> "Подтверждение сделки";
			case "leave" -> "Завершение аренды";
			default -> "Объект №"+id();
		};
		AppStoreScreen.icon(g,18,x+7,y+5,16);
		draw(g,"MineHome   /   "+heading,28,10,254,ACCENT);
		switch(view) {
			case "survey","confirm" -> {
				line(g,d.getString("bounds")+"   ·   "+d.getString("size"),34,MUTED);
				if(view.equals("confirm")){
					line(g,parent<0?address:rows("parents").getCompound(parent).getString("name")+", кв. "+address,68,LIGHT);
					line(g,d.getString("dim"),88,MUTED);
					line(g,kind.equals("building")?"Многоэтажка · общая территория":mode.equals("off")?"Без объявления":
							(mode.equals("sale")?"Продажа":"Аренда")+" · "+price+" Lr",110,ACCENT);
					line(g,"Границы включают оба отмеченных блока.",142,MUTED);
				} else line(g,kind.equals("building")?"Квартиры выделяются отдельно после регистрации.":"Включите обе половины входной двери.",145,MUTED);
			}
			case "mine","catalog" -> {
				if(rows("rows").isEmpty()) line(g,"Пока нет объектов",91,MUTED);
				for(int i=0;i<rows("rows").size();i++){
					var row=rows("rows").getCompound(i);
					int t=57+i*35;
					draw(g,row.getString("name"),13,t,212,LIGHT);
					draw(g,row.getString("location"),13,t+10,212,MUTED);
					String type=row.getString("kind").equals("building")?"Многоэтажка":row.getString("mode").equals("sale")?"Продажа":
							row.getString("mode").equals("rent")?"Аренда":row.getBoolean("tenant")?"Снимаю":row.getBoolean("owner")?"Собственность":"Жилец";
					draw(g,type+(row.getInt("price")>0 && !row.getString("mode").equals("off")?" · "+row.getInt("price")+" Lr":""),13,t+20,212,ACCENT);
				}
			}
			case "history","grants" -> {
				var list=rows(view);
				if(list.isEmpty()) line(g,"Нет записей",90,MUTED);
				for(int i=0;i<5 && index+i<list.size();i++)
					draw(g,list.getCompound(index+i).getString("text"),10,42+26*i,view.equals("grants")?210:287,LIGHT);
			}
			case "pin" -> {line(g,d.getString("text"),42,LIGHT);line(g,"Введите временный PIN-код",65,MUTED);}
			case "access" -> {
				line(g,"Карта даёт вход, жилец может строить.",38,LIGHT);
				line(g,"Гостевой PIN "+d.getString("pin")+" · осталось "+d.getLong("pinMinutes")+" мин",111,MUTED);
			}
			case "offer" -> {
				line(g,d.getString("name"),43,LIGHT);
				line(g,"Аренда за "+d.getInt("period")+" мин активного мира",68,MUTED);
				line(g,"Скрыто — снять с публикации",123,MUTED);
			}
			case "leave" -> {
				line(g,d.getString("name"),45,LIGHT);
				line(g,"Заберите свои вещи перед выездом.",78,ACCENT);
				line(g,"Ключи и права жильцов будут отозваны.",98,MUTED);
			}
			default -> {
				line(g,d.getString("name"),33,LIGHT);
				line(g,d.getString("location")+" · "+d.getString("dim"),48,MUTED);
				if(building()) line(g,"Разметьте каждую квартиру инструментом.",82,ACCENT);
				else {
					line(g,offer()+(d.getBoolean("occupied")?" · "+d.getInt("rent")+" Lr":""),63,ACCENT);
					line(g,"Коммунальные: "+d.getInt("utility")+" Lr · период "+d.getInt("period")+" мин",78,MUTED);
					if(d.getBoolean("resident")) line(g,"Долг: "+d.getLong("debt")+" Lr · счёт через "+d.getLong("minutes")+" мин",93,LIGHT);
					if(d.getBoolean("blocked")) line(g,"Свет недоступен до оплаты",159,0xffffae80);
					if(view.equals("deal")) line(g,"Сумма сделки спишется со счёта LayBank.",125,LIGHT);
				}
			}
		}
		line(g,message,202,0xffffd08e);
		if(hover!=null) g.renderTooltip(font,font.split(Component.literal(hover),230),mx,my);
	}
}
