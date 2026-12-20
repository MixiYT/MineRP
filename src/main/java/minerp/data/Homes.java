package minerp.data;

import static net.minecraft.commands.Commands.*;
import static minerp.data.CitizenRegistry.list;

import java.util.*;
import com.mojang.brigadier.arguments.*;
import minerp.init.MinerpModItems;
import minerp.network.*;
import minerp.world.inventory.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber
public final class Homes {
	static final long MINUTE = 60000L;
	private static final Map<ServerPlayer,CompoundTag> selections = new WeakHashMap<>();
	static ListTag all(CitizenRegistry db) { return list(db.root,"homes"); }
	static String dimension(ServerPlayer p) { return p.level().dimension().location().toString(); }
	static boolean admin(ServerPlayer p) { return p.hasPermissions(2); }
	static boolean tool(ServerPlayer p) { return p.getMainHandItem().is(MinerpModItems.SURVEYOR.get()); }
	static boolean building(CompoundTag h) { return h.getString("kind").equals("building"); }
	static String user(CompoundTag h) { return h.getString(h.contains("tenant")?"tenant":"owner"); }
	static boolean resident(CompoundTag h, String id) {
		return id.equals(user(h)) || h.getCompound("members").contains(id);
	}
	static void tell(ServerPlayer p,String s) { p.sendSystemMessage(Component.literal(s)); }
	static CompoundTag find(CitizenRegistry db,int id) {
		for(var entry:all(db)) if(((CompoundTag)entry).getInt("id")==id) return (CompoundTag)entry;
		return null;
	}
	static CompoundTag at(CitizenRegistry db,String dim,BlockPos pos) {
		CompoundTag common=null;
		for(var entry:all(db)) {
			var h=(CompoundTag)entry;
			if(!dim.equals(h.getString("dim")) || !HomePlot.read(h).contains(pos)) continue;
			if(!building(h)) return h;
			common=h;
		}
		return common;
	}

	static void bindPanel(ServerPlayer p,BlockPos pos) {
		tell(p,PowerGrid.bind(p,pos,selections.get(p)));
	}

	static void mark(ServerPlayer p,BlockPos pos,boolean second,boolean gui) {
		if(!admin(p)) {tell(p,"Регистрация доступна администратору");return;}
		var selection=selections.computeIfAbsent(p,k->new CompoundTag());
		if(!second) {
			selection.putString("dim",dimension(p));
			selection.putLong("a",pos.asLong());
			selection.remove("b");
		} else {
			if(!dimension(p).equals(selection.getString("dim"))) {tell(p,"Сначала отметьте первый угол в этом мире");return;}
			selection.putLong("b",pos.asLong());
		}
		tell(p,(second?"Вторая":"Первая")+" точка: "+pos.toShortString());
		if(gui && second) survey(p);
	}

	static void survey(ServerPlayer p) {
		if(!admin(p) || !tool(p)) return;
		var selection=selections.get(p);
		if(selection==null || !selection.contains("b") || !dimension(p).equals(selection.getString("dim"))) {
			tell(p,"ПКМ — первый угол, Shift + ПКМ — второй угол");return;
		}
		var response=selection.copy();
		response.putString("bounds",BlockPos.of(selection.getLong("a")).toShortString()+" → "+BlockPos.of(selection.getLong("b")).toShortString());
		response.putString("size",HomePlot.read(selection).dimensions());
		var parents=new ListTag();
		for(var entry:all(CitizenRegistry.get(p.server))) {
			var h=(CompoundTag)entry;
			if(building(h) && dimension(p).equals(h.getString("dim"))) {
				var row=new CompoundTag();
				row.putInt("id",h.getInt("id"));
				row.putString("name",h.getString("name"));
				parents.add(row);
			}
		}
		response.put("parents",parents);
		response.putString("view","survey");
		CivicPacket.show(p,"home",response);
	}

	static void require(boolean ok,String message) {
		if(!ok) throw new IllegalArgumentException(message);
	}
	static void checkBounds(CitizenRegistry db,CompoundTag s,int parent) {
		var plot=HomePlot.read(s);
		if(parent!=0) {
			var house=find(db,parent);
			require(house!=null && building(house) && house.getString("dim").equals(s.getString("dim"))
					&& HomePlot.read(house).covers(plot),"Квартира выходит за границы выбранного дома");
		}
		for(var entry:all(db)) {
			var h=(CompoundTag)entry;
			if(h.getInt("id")!=parent && h.getString("dim").equals(s.getString("dim")))
				require(!plot.intersects(HomePlot.read(h)),"Пересечение: "+h.getString("name"));
		}
	}

	private static CompoundTag create(ServerPlayer p,String kind,int parent,String name,String mode,int price) {
		var db=CitizenRegistry.get(p.server);
		var s=selections.get(p);
		require(admin(p) && s!=null && s.contains("b") && dimension(p).equals(s.getString("dim")),"Отметьте оба угла");
		require(List.of("flat","house","building").contains(kind) && (kind.equals("flat")?parent>0:parent==0),"Выберите дом вручную");
		require(!name.isBlank() && name.length()<=36 && !name.matches(".*[|§].*"),"Укажите адрес или номер");
		require(kind.equals("building") || HomePlot.read(s).volume()<=131072,"Жильё превышает 131072 блока");
		checkBounds(db,s,parent);
		var h=s.copy();
		h.putInt("parent",parent);
		h.putString("kind",kind);
		require(!kind.equals("flat") || name.length()<=12,"Номер до 12 символов");
		String address=parent==0?name:find(db,parent).getString("name")+", кв. "+name;
		for(var entry:all(db)) require(!((CompoundTag)entry).getString("name").equalsIgnoreCase(address),"Адрес занят");
		h.putString("name",address);
		h.putInt("id",db.root.getInt("homeCounter")+1);
		if(!building(h)) offer(h,mode,price);
		db.root.putInt("homeCounter",h.getInt("id"));
		all(db).add(h);
		PowerGrid.invalidate(db);
		db.setDirty();
		selections.remove(p);
		return h;
	}

	private static void offer(CompoundTag h,String mode,int price) {
		require(!building(h) && !h.contains("tenant") && h.getLong("debt")==0,"Объект занят или есть долг");
		require(List.of("sale","rent","off").contains(mode) && (mode.equals("off") || price>0 && price<=100000000),"Цена от 1 до 100 000 000 Lr");
		h.putString("mode",mode);
		h.putInt("price",mode.equals("off")?0:price);
	}

	private static void charge(ServerPlayer p,long sum) {
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		require(sum>=0 && Double.isFinite(vars.LRub) && vars.LRub>=sum && (sum==0 || vars.LRub-sum<vars.LRub),"Недостаточно средств");
		vars.LRub-=sum;
		vars.markSyncDirty();
	}

	private static CompoundTag bucket(CitizenRegistry db,String key) {
		if(!db.root.contains(key)) db.root.put(key,new CompoundTag());
		return db.root.getCompound(key);
	}
	private static void credit(ServerPlayer actor,String id,long amount) {
		if(id.isEmpty() || amount==0) return;
		var db=CitizenRegistry.get(actor.server);
		var pending=bucket(db,"homeIncome");
		pending.putLong(id,pending.getLong(id)+amount);
		db.setDirty();
		var online=actor.server.getPlayerList().getPlayer(UUID.fromString(id));
		if(online!=null) collect(online);
	}
	static void notify(ServerPlayer actor,String id,String message) {
		if(id.isEmpty()) return;
		var p=actor.server.getPlayerList().getPlayer(UUID.fromString(id));
		if(p!=null) tell(p,message);
		else {
			var db=CitizenRegistry.get(actor.server);
			var mail=list(bucket(db,"homeMail"),id);
			mail.add(message(message));
			if(mail.size()>30) mail.remove(0);
			db.setDirty();
		}
	}
	static CompoundTag message(String text) {
		var row=new CompoundTag();
		row.putString("text",text);
		return row;
	}
	private static void collect(ServerPlayer p) {
		var db=CitizenRegistry.get(p.server);
		var pending=bucket(db,"homeIncome");
		String id=p.getStringUUID();
		long value=pending.getLong(id);
		if(value>0) {
			var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
			vars.LRub+=value;
			vars.markSyncDirty();
			pending.remove(id);
			tell(p,"MineHome · Получено "+value+" Lr");
			db.setDirty();
		}
		var mail=bucket(db,"homeMail");
		if(mail.contains(id)) {
			for(var m:list(mail,id)) tell(p,((CompoundTag)m).getString("text"));
			mail.remove(id);
			db.setDirty();
		}
	}
	@SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p) collect(p);
	}

	static void bill(CompoundTag h,long now,long period,int utilities) {
		long due=h.getLong("due");
		if(user(h).isEmpty() || due<=0 || now<due) return;
		long count=1+(now-due)/period;
		int cycles=(int)Math.min(count,Math.max(0,2-h.getInt("cycles")));
		long rent=h.getInt("rent");
		if(cycles>0 && rent+utilities>0) {
			if(h.getLong("debt")==0) h.putLong("since",due);
			h.putLong("debt",h.getLong("debt")+cycles*(rent+utilities));
			h.putLong("rentDue",h.getLong("rentDue")+cycles*rent);
			h.putInt("cycles",h.getInt("cycles")+cycles);
		}
		h.putLong("due",due+count*period);
	}

	static boolean blocked(CompoundTag h,long now) {
		return h.getLong("debt")>0 && now>=h.getLong("since")+HomeConfig.GRACE.get()*MINUTE;
	}
	static void log(CompoundTag h,String text) {
		var history=list(h,"history");
		history.add(0,message(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm"))+" · "+text));
		if(history.size()>60) history.remove(history.size()-1);
	}
	private static void revoke(CompoundTag h) {
		h.remove("members");
		h.remove("keys");
		h.remove("pin");
		h.remove("pinUntil");
	}

	private static void act(ServerPlayer p,CitizenRegistry db,CompoundTag h,String[] a) {
		String id=p.getStringUUID(),owner=h.getString("owner");
		boolean manager=id.equals(user(h)) || admin(p) && user(h).isEmpty();
		boolean landlord=id.equals(owner) || admin(p) && owner.isEmpty();
		long now=db.now();
		switch(a[0]) {
			case "deal" -> {
				require(db.citizens.contains(id),"Получите паспорт");
				String mode=h.getString("mode");
				int price=h.getInt("price");
				require(!id.equals(owner) && !h.contains("tenant") && h.getLong("debt")==0
						&& (mode.equals("sale") || mode.equals("rent")) && mode.equals(a[2])
						&& price==Integer.parseInt(a[3]) && price>0 && h.getLong("version")==Long.parseLong(a[4]),"Условия изменились");
				charge(p,price);
				credit(p,owner,price);
				revoke(h);
				if(mode.equals("sale")) h.putString("owner",id);
				else { h.putString("tenant",id); h.putInt("rent",price); }
				h.putString("mode","off");
				h.putLong("due",now+HomeConfig.PERIOD.get()*MINUTE);
				log(h,(mode.equals("sale")?"Покупка":"Аренда")+" · "+price+" Lr · "+p.getGameProfile().getName());
			}
			case "offer" -> {
				require(landlord,"Только собственник");
				offer(h,a[2],Integer.parseInt(a[3]));
			}
			case "leave" -> {
				require(id.equals(h.getString("tenant")) && h.getLong("debt")==0,"Погасите задолженность");
				revoke(h);
				h.remove("tenant"); h.remove("rent");
				h.putLong("due",now+HomeConfig.PERIOD.get()*MINUTE);
				log(h,"Аренда завершена");
			}
			case "pay" -> {
				long debt=h.getLong("debt");
				require(id.equals(user(h)) && debt>0 && debt==Long.parseLong(a[2]),"Проверьте счёт");
				charge(p,debt);
				credit(p,owner,h.getLong("rentDue"));
				h.remove("debt"); h.remove("rentDue"); h.remove("cycles"); h.remove("since");
				log(h,"Счёт оплачен · "+debt+" Lr");
			}
			case "light" -> {
				require(resident(h,id) && !blocked(h,now),"Управление недоступно");
				HomeDoors.lights(p,h,a[2].equals("on"));
			}
			default -> {
				require(manager,"Только основной жилец");
				HomeDoors.access(p,db,h,a);
			}
		}
		h.putLong("version",h.getLong("version")+1);
		db.setDirty();
	}

	private static CompoundTag summary(ServerPlayer p,CompoundTag h) {
		var d=new CompoundTag();
		for(String key:List.of("id","name","price","mode","version","dim","a","b","kind"))
			if(h.contains(key)) d.put(key,h.get(key).copy());
		String id=p.getStringUUID();
		d.putBoolean("owner",id.equals(h.getString("owner")) || admin(p) && !h.contains("owner"));
		d.putBoolean("tenant",id.equals(h.getString("tenant")));
		d.putBoolean("occupied",h.contains("tenant"));
		d.putBoolean("manager",id.equals(user(h)) || admin(p) && user(h).isEmpty());
		d.putBoolean("resident",resident(h,id));
		d.putString("location",BlockPos.of(h.getLong("a")).toShortString()+" · "+HomePlot.read(h).dimensions());
		return d;
	}

	private static void show(ServerPlayer p,CitizenRegistry db,CompoundTag h,String info) {
		var d=summary(p,h);
		d.putString("view","detail");
		d.putString("message",info);
		d.putInt("period",HomeConfig.PERIOD.get());
		d.putInt("utility",HomeConfig.UTILITY.get());
		if(d.getBoolean("owner") || d.getBoolean("resident") || admin(p)) {
			for(String key:List.of("debt","rentDue","rent","history")) if(h.contains(key)) d.put(key,h.get(key).copy());
			d.putBoolean("blocked",blocked(h,db.now()));
			d.putLong("minutes",Math.max(0,(h.getLong("due")-db.now()+59999)/MINUTE));
			if(d.getBoolean("manager")) {
				var grants=new ListTag();
				for(String key:List.of("members","keys")) {
					var allowed=h.getCompound(key);
					for(String uid:allowed.getAllKeys()) {
						var g=message((key.equals("keys")?"Карта · ":"Жилец · ")+db.citizens.getCompound(uid).getString("nick"));
						g.putString("uid",uid); g.putString("type",key);
						grants.add(g);
					}
				}
				d.put("grants",grants);
				if(h.getLong("pinUntil")>db.now()) d.putString("pin",h.getString("pin"));
				d.putLong("pinMinutes",Math.max(0,(h.getLong("pinUntil")-db.now()+59999)/MINUTE));
			}
		}
		CivicPacket.show(p,"home",d);
	}

	public static void handle(ServerPlayer p,String text) {
		if(!p.isAlive() || p.isSpectator() || text.chars().anyMatch(Character::isISOControl)) return;
		var db=CitizenRegistry.get(p.server);
		String[] a=text.split("\\|",-1);
		try {
			if(a[0].equals("pin")) { HomeDoors.enter(p,a[1]); return; }
			if(a[0].equals("create")) {
				require(admin(p) && tool(p),"Возьмите инструмент регистратора");
				var h=create(p,a[1],Integer.parseInt(a[2]),a[3].strip(),a[4],Integer.parseInt(a[5]));
				show(p,db,h,"Зарегистрировано");
				return;
			}
			if((p.containerMenu instanceof TelefonMenu || p.containerMenu instanceof NotebukScreenMenu) && !AppAccess.require(p)) return;
			if(!((p.containerMenu instanceof TelefonMenu || p.containerMenu instanceof NotebukScreenMenu) && p.containerMenu.stillValid(p))
					&& !(admin(p) && tool(p))) return;
			String id=p.getStringUUID();
			if(a[0].equals("energy")) {PowerGrid.account(p,db,a);return;}
			if(a[0].equals("list")) {
				var data=new CompoundTag();
				var rows=new ListTag();
				for(var item:all(db)) {
					var h=(CompoundTag)item;
					boolean personal=resident(h,id) || id.equals(h.getString("owner")) || admin(p) && !h.contains("owner");
					if(a[1].equals("mine")?personal:!building(h) && !h.getString("mode").equals("off"))
						rows.add(summary(p,h));
				}
				int offset=Math.clamp(4L*Integer.parseInt(a[2]),0,Math.max(0,(rows.size()-1)/4*4));
				var visible=new ListTag();
				for(int i=offset;i<Math.min(rows.size(),offset+4);i++) visible.add(rows.get(i));
				data.put("rows",visible);
				data.putInt("index",offset/4);
				data.putBoolean("more",offset+4<rows.size());
				data.putString("view",a[1]);
				CivicPacket.show(p,"home",data);
				return;
			}
			var h=find(db,Integer.parseInt(a[1]));
			require(h!=null && (resident(h,id) || id.equals(h.getString("owner")) || admin(p)
					|| !building(h) && !h.getString("mode").equals("off")),"Объект недоступен");
			if(!a[0].equals("view")) {
				require(!building(h),"Выберите квартиру");
				act(p,db,h,a);
			}
			show(p,db,h,a[0].equals("view")?"":a[0].equals("code")?"Гостевой PIN: "+h.getString("pin"):"Готово");
		} catch(NumberFormatException | IndexOutOfBoundsException error) {
			tell(p,"Проверьте числа в форме");
		} catch(IllegalArgumentException error) {
			var d=message(error.getMessage());
			d.putString("view","error");
			CivicPacket.show(p,"home",d);
		}
	}

	private static int command(ServerPlayer p,String op,String arg,int n) {
		try {
			var db=CitizenRegistry.get(p.server);
			switch(op) {
				case "tool" -> p.getInventory().placeItemBackInInventory(new ItemStack(MinerpModItems.SURVEYOR.get()));
				case "pos1","pos2" -> mark(p,p.blockPosition(),op.equals("pos2"),false);
				case "create","building","flat" -> {
					var h=create(p,op.equals("create")?"house":op,n,arg,"off",0);
					tell(p,"№"+h.getInt("id")+" · "+h.getString("name"));
				}
				default -> {
					var h=at(db,dimension(p),p.blockPosition());
					require(h!=null,"Встаньте внутри объекта");
					if(op.equals("remove")) {
						require(!h.contains("owner") && !h.contains("tenant"),"Есть собственник или арендатор");
						for(var entry:all(db)) require(((CompoundTag)entry).getInt("parent")!=h.getInt("id"),"В доме есть квартиры");
						all(db).remove(h);
						PowerGrid.invalidate(db);
					} else if(!op.equals("info")) {
						require(!h.contains("owner"),"У объекта есть собственник");
						offer(h,op,n);
						h.putLong("version",h.getLong("version")+1);
					}
					tell(p,"№"+h.getInt("id")+" · "+h.getString("name")+" · "+HomePlot.read(h).dimensions()+" · "+h.getString("mode")+" "+h.getInt("price"));
					db.setDirty();
				}
			}
			return 1;
		} catch(IllegalArgumentException error) {tell(p,error.getMessage());return 0;}
	}

	@SubscribeEvent public static void commands(RegisterCommandsEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		var root=literal("minehome").requires(src->src.hasPermission(2));
		for(String op:List.of("pos1","pos2","tool","info","remove","off"))
			root.then(literal(op).executes(c->command(c.getSource().getPlayerOrException(),op,"",0)));
		for(String op:List.of("sale","rent"))
			root.then(literal(op).then(argument("price",IntegerArgumentType.integer(1,100000000))
					.executes(c->command(c.getSource().getPlayerOrException(),op,"",IntegerArgumentType.getInteger(c,"price")))));
		for(String op:List.of("create","building"))
			root.then(literal(op).then(argument("address",StringArgumentType.greedyString())
					.executes(c->command(c.getSource().getPlayerOrException(),op,StringArgumentType.getString(c,"address"),0))));
		root.then(literal("flat").then(argument("building",IntegerArgumentType.integer(1)).then(argument("number",StringArgumentType.greedyString())
				.executes(c->command(c.getSource().getPlayerOrException(),"flat",StringArgumentType.getString(c,"number"),IntegerArgumentType.getInteger(c,"building"))))));
		event.getDispatcher().register(root);
	}

	static void tick(CitizenRegistry db) {
		for(var entry:all(db)) bill((CompoundTag)entry,db.now(),HomeConfig.PERIOD.get()*MINUTE,HomeConfig.UTILITY.get());
	}
}
