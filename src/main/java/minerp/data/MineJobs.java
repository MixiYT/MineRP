package minerp.data;

import java.util.*;
import minerp.network.CivicPacket;
import minerp.network.MinerpModVariables;
import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import static minerp.data.CitizenRegistry.list;
import static minerp.data.ShopData.require;

public final class MineJobs {
	private static final Map<String,String> ADS=Map.of("hire","Вакансия","build","Стройка","sell","Продажа","buy","Покупка","rent","Аренда");
	private static final long MINUTE=60000L;

	private static CompoundTag create(CitizenRegistry db) {
		var job=new CompoundTag();
		long id=db.root.getLong("workSerial")+1;
		job.putLong("id",id);
		db.root.putLong("workSerial",id);
		list(db.root,"work").add(0,job);
		db.setDirty();
		return job;
	}

	private static void order(CompoundTag job,ItemStack sample,int count,int price,net.minecraft.core.HolderLookup.Provider lookup) {
		job.put("item",sample.copyWithCount(1).save(lookup));
		job.putString("title",sample.getHoverName().getString()+" ×"+count);
		job.putInt("count",count);
		job.putInt("price",price);
	}

	static void tick(CitizenRegistry db,MinecraftServer server) {
		if(server.getPlayerCount()==0) return;
		var calls=list(db.root,"dispatches");
		if(calls.removeIf(e->((CompoundTag)e).getLong("until")<=db.now())) db.setDirty();
		if(db.now()<db.root.getLong("nextWorkCheck")) return;
		db.root.putLong("nextWorkCheck",db.now()+10000);
		int free=0;
		var it=list(db.root,"work").iterator();
		while(it.hasNext()) {
			var j=(CompoundTag)it.next();
			if(j.contains("worker") && j.getLong("until")<=db.now()) j.remove("worker");
			if(!j.contains("worker") && j.contains("expires") && j.getLong("expires")<=db.now()) it.remove();
			else if(!j.contains("owner") && !j.contains("worker")) free++;
		}
		if(free<4 && db.now()>=db.root.getLong("nextWork")) {
			var items=List.of(Items.OAK_LOG,Items.IRON_INGOT,Items.GLASS,Items.STONE_BRICKS,Items.BREAD,Items.CHEST,Items.TORCH,Items.COPPER_INGOT);
			for(int i=free;i<4;i++) {
				int index=db.root.getInt("workCycle")%items.size();
				db.root.putInt("workCycle",index+1);
				var job=create(db);
				int n=4+server.overworld().random.nextInt(9);
				order(job,new ItemStack(items.get(index)),n,n*(index==1?12:5),server.registryAccess());
				job.putString("name",index%2==0?"Город":"NPC");
				job.putLong("expires",db.now()+45*MINUTE);
			}
			db.root.putLong("nextWork",db.now()+3*MINUTE);
		}
		db.setDirty();
	}

	private static void transfer(ServerPlayer p,int delta) {
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		require(Double.isFinite(v.LRub) && v.LRub+delta>=0 && v.LRub+delta<9e15,"Проверьте баланс LayBank");
		v.LRub+=delta;
		v.markSyncDirty();
	}

	static String execute(ServerPlayer p,CitizenRegistry db,String[] a) {
		String id=p.getStringUUID(),op=a[0];
		if(op.equals("list")) return "";
		require(db.citizens.contains(id),"Получите паспорт");
		if(op.equals("repair")) {
			require(a.length==4,"Нет щитка");
			BlockPos found=null;
			for(var pos:PowerGrid.outages(p.serverLevel())) if(pos.asLong()==Long.parseLong(a[3])) { found=pos; break; }
			if(found==null) return "Щиток уже отремонтирован";
			if(!PowerGrid.repair(p,found)) return "Подойдите к щитку с железным слитком";
			return "Щиток отремонтирован";
		}
		var person=db.citizens.getCompound(id);
		var jobs=list(db.root,"work");
		if(op.equals("join") || op.equals("quit")) {
			boolean join=op.equals("join");
			require(!join || Professions.allowed(db,id,"electrician"),"У вас уже две профессии");
			person.putBoolean("electrician",join);
			db.setDirty();
			return join?"Вы приняты электриком":"Вы уволились";
		}
		if(op.equals("respond")) return Professions.respond(db,p);
		if(op.equals("post") || op.equals("ad")) {
			require(jobs.stream().filter(e->id.equals(((CompoundTag)e).getString("owner"))).count()<12,"Лимит публикаций — 12");
			CompoundTag j;
			if(op.equals("post")) {
				require(a.length==6,"Укажите слот, количество и оплату");
				int slot=Integer.parseInt(a[3]),count=Integer.parseInt(a[4]),price=Integer.parseInt(a[5]);
				require(slot>=0 && slot<9 && count>=1 && count<=64 && price>=1 && price<=1000000,"Проверьте количество и оплату");
				var item=p.getInventory().getItem(slot);
				require(!item.isEmpty() && !item.is(minerp.init.MinerpModItems.PARCEL.get()) && !item.is(minerp.init.MinerpModItems.PASSPORT.get())
						&& item.save(p.registryAccess()).sizeInBytes()<8192,"Выберите образец товара");
				transfer(p,-price);
				j=create(db);
				order(j,item,count,price,p.registryAccess());
			} else {
				require(a.length==5 && ADS.containsKey(a[3]) && !a[4].isBlank() && a[4].length()<=90,"Укажите текст до 90 символов");
				j=create(db);
				j.putString("ad",a[3]);
				j.putString("title",a[4].strip());
				j.putLong("expires",db.now()+1440*MINUTE);
			}
			j.putString("owner",id);
			j.putString("name",p.getScoreboardName());
			return op.equals("post")?"Оплата зарезервирована":"Опубликовано";
		}
		require(a.length==4,"Выберите заказ");
		long key=Long.parseLong(a[3]);
		for(int i=0;i<jobs.size();i++) {
			var j=jobs.getCompound(i);
			if(j.getLong("id")!=key) continue;
			boolean owner=id.equals(j.getString("owner")),mine=id.equals(j.getString("worker"));
			int amount=j.getInt("price");
			if(j.contains("worker") && j.getLong("until")<=db.now()) { j.remove("worker"); mine=false; }
			db.setDirty();
			if(j.getBoolean("ready")) {
				require(owner && op.equals("collect"),"Заказ уже выполнен");
				var stack=ItemStack.parseOptional(p.registryAccess(),j.getCompound("item"));
				require(!stack.isEmpty(),"Товар недоступен");
				var inv=new ShopInventory(p);
				inv.add(stack,j.getInt("count"));
				inv.commit();
				jobs.remove(i);
				return "Товар получен";
			}
			if(op.equals("cancel")) {
				require(owner && !j.contains("worker"),"Заказ уже принят");
				if(amount>0) transfer(p,amount);
				jobs.remove(i);
				return amount>0?"Оплата возвращена":"Снято с публикации";
			}
			require(!j.contains("ad") && !owner,"Заказ недоступен");
			if(op.equals("take")) {
				require(!j.contains("worker") && (!j.contains("expires") || j.getLong("expires")>db.now()),"Задание недоступно");
				require(jobs.stream().filter(e->id.equals(((CompoundTag)e).getString("worker"))).count()<3,"Можно взять до трёх заданий");
				j.putString("worker",id);
				j.putLong("until",db.now()+30*MINUTE);
				return "Принято на 30 минут";
			}
			require(mine,"Обновите список");
			if(op.equals("leave")) { j.remove("worker"); return "Заказ снова свободен"; }
			require(op.equals("finish"),"Неизвестное действие");
			var item=ItemStack.parseOptional(p.registryAccess(),j.getCompound("item"));
			require(!item.isEmpty(),"Товар недоступен");
			var inv=new ShopInventory(p);
			try { inv.remove(item,j.getInt("count")); }
			catch(IllegalArgumentException ex) { return "Нужны все предметы по образцу"; }
			inv.payment(amount,true);
			inv.commit();
			if(j.contains("owner")) {
				j.remove("worker");
				j.putBoolean("ready",true);
			} else jobs.remove(i);
			Professions.completed(db,id,0);
			return "Начислено "+amount+" Lr";
		}
		return "Обновите список";
	}

	private static CompoundTag row(long id,String title,String detail,String action) {
		var r=new CompoundTag();
		r.putLong("id",id);
		r.putString("title",title);
		r.putString("detail",detail);
		r.putString("action",action);
		return r;
	}

	private static CompoundTag row(long id,String title,String detail,String action,String request) {
		var r=row(id,title,detail,action);
		r.putString("request",request);
		return r;
	}

	public static void handle(ServerPlayer p,String text) {
		if(p.isSpectator() || !p.isAlive() || text.chars().anyMatch(Character::isISOControl)) return;
		if(!AppLibrary.has(p.getData(MinerpModVariables.PLAYER_VARIABLES),AppLibrary.JOBS)) return;
		if(!CitySignal.online(p)) { p.displayClientMessage(net.minecraft.network.chat.Component.literal("Нет связи"),true); return; }
		var a=text.split("\\|",-1);
		if(a.length<3 || !Set.of("free","mine","ads","work").contains(a[1])) return;
		var db=CitizenRegistry.get(p.server);
		String tab=a[1],id=p.getStringUUID();
		int page;
		try { page=Integer.parseInt(a[2]); } catch(NumberFormatException ex) { return; }
		String message;
		try { message=execute(p,db,a); }
		catch(NumberFormatException ex) { message="Введите целое число"; }
		catch(IllegalArgumentException ex) { message=ex.getMessage(); }
		var data=new CompoundTag();
		boolean officer=Professions.officer(db,id),electric=Professions.electric(db,id);
		data.putString("tab",tab);
		data.putString("message",message);
		data.putString("jobs",Professions.describe(db,id));
		data.putBoolean("officer",officer);
		data.putBoolean("electric",electric);
		data.putInt("completed",db.citizens.getCompound(id).getInt("completed"));
		var rows=new ArrayList<CompoundTag>();
		if(tab.equals("free") || tab.equals("work")) {
			if(electric) for(var pos:PowerGrid.outages(p.serverLevel()))
				rows.add(row(0,"Ремонт щитка",pos.toShortString()+" · железный слиток","","repair|"+pos.asLong()));
			if(officer) for(var entry:list(db.root,"dispatches")) {
				var call=(CompoundTag)entry;
				if(!id.equals(call.getString("suspect"))) rows.add(row(0,"Тревога · 80 Lr",call.getString("world")+" "+BlockPos.of(call.getLong("position")).toShortString(),""));
			}
		}
		for(var entry:list(db.root,"work")) {
			var j=(CompoundTag)entry;
			boolean ad=j.contains("ad"),owner=id.equals(j.getString("owner")),mine=id.equals(j.getString("worker"));
			boolean free=!j.contains("worker") && !j.getBoolean("ready");
			if(!switch(tab) {
				case "ads" -> ad;
				case "mine" -> owner || mine;
				case "free" -> !ad && free && !owner;
				default -> false;
			}) continue;
			String detail=j.getString("name")+" · "+(ad?ADS.get(j.getString("ad")):j.getInt("price")+" Lr");
			if(!free && !j.getBoolean("ready")) detail+=" · "+Math.max(0,(j.getLong("until")-db.now()+59999)/60000)+" мин";
			var r=row(j.getLong("id"),j.getString("title"),detail,owner?(free?"cancel":j.getBoolean("ready")?"collect":""):mine?"finish":ad?"":"take");
			r.putBoolean("canLeave",mine);
			rows.add(r);
		}
		int index=Math.clamp(page,0,Math.max(0,(rows.size()-1)/4));
		var visible=new ListTag();
		for(int i=index*4;i<Math.min(index*4+4,rows.size());i++) visible.add(rows.get(i));
		data.put("rows",visible);
		data.putInt("index",index);
		data.putBoolean("more",rows.size()>index*4+4);
		CivicPacket.show(p,"jobs",data);
	}
}
