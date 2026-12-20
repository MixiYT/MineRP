package minerp.client.gui;

import minerp.network.CivicPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CivicScreen extends Screen {
	private CompoundTag data;
	private String page;
	private int x, y;
	private static final int PAPER = 0xffecf2f6, INK = 0xff162738, MINT = 0xff73e2c3;
	private EditBox reason, value, duration;
	private boolean layered;
	private String action = "note";
	

	private CivicScreen() { super(Component.literal("Городские службы")); }

	static void ask(String message) {
		PacketDistributor.sendToServer(new CivicPacket.Request(message));
	}

	public static void receive(CompoundTag data) {
		if(data.getString("page").equals("vpnRental")) { PhoneVpnScreen.notice(data.getString("message")); return; }
		if (data.getString("page").equals("offline")) { OfflineNotice.show(); return; }
		if (data.getString("page").equals("download")) { AppStoreScreen.progress(data); return; }
		if (data.getString("page").equals("shop")) { ShopScreen.receive(data); return; }
		if (data.getString("page").equals("jobs")) { MineJobsScreen.receive(data); return; }
		if (data.getString("page").equals("medical")) { MedicalScreen.receive(data); return; }
		if (data.getString("page").equals("rack")) { RackScreen.receive(data); return; }
		if (data.getString("page").equals("energy")) { EnergyScreen.receive(data); return; }
		if (data.getString("page").equals("home")) { HomeScreen.receive(data); return; }
		if (data.getString("page").equals("delivery")) { DeliveryScreen.receive(data); return; }
		var mc = Minecraft.getInstance();
		if (mc.player == null) return;
		boolean existing = DeviceScreen.current() instanceof CivicScreen;
		if (data.contains("holder") && !data.getString("holder").equals(mc.player.getGameProfile().getName()) && mc.screen != null) {
			mc.player.displayClientMessage(Component.literal("Вам предъявили паспорт. Закройте меню для просмотра."), true);
			return;
		}
		var screen = existing ? (CivicScreen)DeviceScreen.current() : new CivicScreen();
		screen.data = data;
		screen.page = data.getString("page");
		
		if (existing) screen.rebuildWidgets();
		else { screen.layered = mc.screen != null; if (screen.layered) DeviceScreen.open(screen); else mc.setScreen(screen); }
	}

	@Override public boolean isPauseScreen() { return false; }
	@Override public void onClose() { if (layered) DeviceScreen.close(this); else super.onClose(); }

	private void button(String label, int left, int top, int width, Runnable click) {
		addRenderableWidget(new SiteButton(font,Component.literal(label),x+left,y+top,width,17,0xff244572,0xffebf4ff,0xff4173ac,click));
	}

	private EditBox field(String hint, int left, int top, int width, int length) {
		var box = new EditBox(font,x+left,y+top,width,17,Component.literal(hint));
		box.setHint(Component.literal(hint));
		box.setMaxLength(length);
		box.setFilter(s -> !s.contains("|"));
		return addRenderableWidget(box);
	}

	private String owner() { return data.getUUID("owner").toString(); }
	private ListTag rows() { return data.getList("rows", Tag.TAG_COMPOUND); }
	private void navigate(int n) {
		ask(switch (page) {
			case "view" -> "view|"+owner()+"|"+n;
			case "audit" -> "audit|"+n;
			case "bank" -> "bank|"+n+"|";
			default -> "search|"+n+"|"+data.getString("query");
		});
	}

	@Override protected void init() {
		if(DeviceScreen.phone() && page.equals("phone")){x=y=0;return;}
		x = (width-304)/2;
		y = (height-220)/2;
		if(!(net.minecraft.client.Minecraft.getInstance().screen instanceof DeviceScreen<?>)) button("×",278,5,20,this::onClose);
		switch (page) {
			case "terminal" -> {
				if (data.contains("number")) {
					button("Перевыпустить бесплатно",48,146,208,() -> ask("issue|"+data.getString("number")));
				} else {
					var name = field("Имя",24,72,122,16);
					var surname = field("Фамилия",156,72,122,20);
					var birth = field("Дата рождения · ДД.ММ.ГГГГ",24,101,254,10);
					button("Получить паспорт",24,144,254,() -> {
						String full = name.getValue().strip()+" "+surname.getValue().strip();
						if (minerp.data.CitizenRegistry.valid(full,birth.getValue())) ask("issue|"+full+"|"+birth.getValue());
						else data.putString("error","Проверьте имя, фамилию и дату рождения");
					});
				}
				return;
			}
			case "book", "phone" -> { return; }
			case "search" -> {
				var search = field("Фамилия, номер или ник",8,30,155,40);
				search.setValue(data.getString("query"));
				button("Найти",167,30,55,() -> ask("search|0|"+search.getValue().strip()));
				if (data.getBoolean("fsb")) button("Журнал",226,30,70,() -> ask("audit|0"));
				for (int i=0;i<rows().size();i++) {
					var row = rows().getCompound(i);
					button("Открыть",229,54+i*27,66,() -> ask("view|"+row.getUUID("owner")+"|0"));
				}
			}
			case "bank" -> {
				for (int i=0;i<rows().size();i++) {
					var row = rows().getCompound(i);
					button("Оплатить",229,54+i*27,66,() -> ask("bank|"+data.getInt("offset")+"|"+row.getString("id")));
				}
			}
			case "form" -> {
				reason = field("Причина или текст записи",12,65,280,80);
				value = field(action.equals("fine") ? "100–500 Lr" : "Уровень 0–3",12,95,132,3);
				duration = field("Минуты · 1–10080",150,95,142,5);
				value.visible = action.equals("fine") || action.equals("wanted");
				duration.visible = action.equals("wanted");
				button("Назад",12,172,90,() -> navigateView());
				button("Подтвердить",108,172,184,() -> {
					int n = parse(value), minutes = parse(duration);
					if (reason.getValue().isBlank() || action.equals("fine") && (n<100 || n>500)
							|| action.equals("wanted") && (n<0 || n>3 || n>0 && (minutes<1 || minutes>10080))) {
						data.putString("error","Проверьте заполнение полей");
						return;
					}
					ask(action+"|"+owner()+"|0|"+data.getLong("revision")+"|"+n+"|"+minutes+"|"+reason.getValue().strip());
				});
				return;
			}
			default -> {
				button("Поиск",8,195,49,() -> ask("search|0|"));
				if (page.equals("view") && !minecraft.player.getUUID().equals(data.getUUID("owner"))) {
					form("Запись","note",59,48);
					form("Нарушение","offense",109,68);
					form("Штраф","fine",179,46);
					if (data.getBoolean("fsb")) form("Розыск","wanted",227,67);
				}
			}
		}
		int index = data.getInt("offset");
		if (index>0) button("<",227,5,20,() -> navigate(index-1));
		if (data.getBoolean("more")) button(">",251,5,20,() -> navigate(index+1));
	}

	private static int parse(EditBox box) {
		try { return Integer.parseInt(box.getValue()); } catch (NumberFormatException e) { return -1; }
	}

	private void navigateView() { ask("view|"+owner()+"|0"); }
	private void form(String title, String type, int left, int width) {
		button(title,left,195,width,() -> {
			action = type;
			page = "form";
			data.putString("form",title);
			rebuildWidgets();
		});
	}

	private void text(GuiGraphics g,String s,int dx,int dy,int w,int color) {
		g.drawString(font,font.plainSubstrByWidth(s,w),x+dx,y+dy,color,false);
		if (font.width(s)>w && mouseX>=x+dx && mouseX<x+dx+w && mouseY>=y+dy && mouseY<y+dy+10)
			tooltip=s;
	}
	private int mouseX, mouseY;
	private String tooltip;

	@Override public void render(GuiGraphics g,int mx,int my,float dt) {
		mouseX=mx; mouseY=my; tooltip=null;
		super.render(g,mx,my,dt);
		if(DeviceScreen.phone() && page.equals("phone")){
			PhoneAppStyle.title(g,font,25,"Мой паспорт");
			if(!data.hasUUID("owner")){text(g,"Получите паспорт",12,64,126,PAPER);text(g,"в терминале госуслуг",12,79,126,PAPER);return;}
			g.fill(7,25,141,196,0xfff3ead4);
			var id=data.getUUID("owner");
			var info=minecraft.getConnection().getPlayerInfo(id);
			PlayerFaceRenderer.draw(g,(info==null?DefaultPlayerSkin.get(id):info.getSkin()).texture(),54,34,40);
			int line=83;
			for(String key:new String[]{"name","birth","number"}){
				text(g,key.equals("name")?"Владелец":key.equals("birth")?"Дата рождения":"Номер",13,line,122,0xff744b38);
				text(g,data.getString(key),13,line+11,122,INK);
				line+=31;
			}
			text(g,"Документ действителен",13,178,122,0xff247451);
			return;
		}
		String title = switch(page) {
			case "terminal" -> "ГОСУСЛУГИ    /    Паспорта";
			case "book" -> "ПАСПОРТ    /    MineRP";
			case "phone" -> "Мой паспорт    /    Электронная копия";
			case "bank" -> "LayBank    /    Штрафы";
			case "audit" -> "ФСБ    /    Журнал действий";
			case "form" -> data.getString("form")+"    /    "+data.getString("name");
			default -> "МВД    /    Реестр граждан";
		};
		AppStoreScreen.icon(g,page.equals("bank")?19:java.util.Set.of("terminal","book","phone").contains(page)?25:17,x+6,y+5,16);
		text(g,title,26,10,195,MINT);
		if (page.equals("book") || page.equals("phone")) {
			if (!data.contains("owner")) text(g,"Получите паспорт в терминале госуслуг",18,92,270,PAPER);
			else {
				g.fill(x+8,y+34,x+296,y+191,0xff682833);
				g.fill(x+12,y+38,x+292,y+187,0xfff3ead4);
				g.fill(x+112,y+38,x+115,y+187,0xffcbbd9e);
				var id=data.getUUID("owner");
				var info=minecraft.getConnection().getPlayerInfo(id);
				var skin=info == null ? DefaultPlayerSkin.get(id) : info.getSkin();
				PlayerFaceRenderer.draw(g,skin.texture(),x+30,y+62,64);
				text(g,data.getString("nick"),22,141,87,INK);
				int line=50;
				for (String key : new String[]{"name","birth","number"}) {
					text(g,key.equals("name")?"ВЛАДЕЛЕЦ":key.equals("birth")?"ДАТА РОЖДЕНИЯ":"НОМЕР",126,line,158,0xff8a563e);
					text(g,data.getString(key),126,line+15,158,INK);
					line+=42;
				}
				text(g,"Документ действителен",126,171,160,0xff247451);
				if(data.contains("holder")) text(g,"Предъявил: "+data.getString("holder"),12,199,275,PAPER);
			}
		} else if(page.equals("terminal")) {
			text(g,data.contains("number")?"Восстановление · "+data.getString("number"):"Регистрация гражданина",24,44,260,PAPER);
			if(data.contains("number")) text(g,"Прежняя книжка станет недействительной.",24,90,260,PAPER);
		} else if(page.equals("form")) {
			text(g,"Укажите основание для записи",12,43,275,PAPER);
			if(action.equals("wanted")) text(g,"Уровень 0 снимает розыск",12,122,275,MINT);
		} else {
			if(page.equals("bank")) text(g,"Баланс   "+data.getLong("balance")+" Lr",10,33,270,PAPER);
			if(page.equals("view")) {
				text(g,data.getString("name")+" · "+data.getString("birth")+" · "+data.getString("number"),9,27,284,PAPER);
				text(g,data.contains("wanted")?data.getString("wanted"):"В розыске не числится",9,39,285,0xffffc57a);
			}
			if(rows().isEmpty()) text(g,page.equals("bank")?"Неоплаченных штрафов нет":"Нет записей",14,95,265,PAPER);
			for(int i=0;i<rows().size();i++){
				var row=rows().getCompound(i);
				int top=52+i*27;
				boolean search=page.equals("search");
				int w=search||page.equals("bank")?208:280;
				g.fill(x+6,y+top,x+9+w,y+top+24,0xff22374b);
				text(g,search?row.getString("name"):row.getString("title")+(row.getBoolean("paid")?" · оплачен":"")+"  "+row.getString("time"),10,top+2,w,PAPER);
				text(g,search?row.getString("nick")+" · "+row.getString("number"):row.getString("reason"),10,top+13,w,0xffa4c6df);
			}
		}
		text(g,data.getString("error"),12,199,280,0xffff9588);
		if(tooltip!=null) g.renderTooltip(font,font.split(Component.literal(tooltip),220),mx,my);
	}

	@Override public void renderBackground(GuiGraphics g,int mx,int my,float dt) {
		if(DeviceScreen.phone() && page.equals("phone")){PhoneAppStyle.background(g);return;}
		g.fill(x,y,x+304,y+220,0xff101f30);
		g.fill(x,y,x+304,y+2,0xff649cf5);
	}
}
