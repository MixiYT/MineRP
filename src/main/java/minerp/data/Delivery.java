package minerp.data;

import java.util.*;
import minerp.init.*;
import minerp.network.*;
import minerp.world.inventory.*;
import minerp.data.MinerpNetworkData.PostamatCluster;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.neoforged.neoforge.capabilities.Capabilities;

public final class Delivery {
	private static final long MINUTE = 60000;
	private static final Map<ServerPlayer, CompoundTag> quotes = new WeakHashMap<>();

	static int price(int blocks, int size) {
		return DeliveryConfig.BASE.get() + Math.min(20, blocks / 100) * DeliveryConfig.RATE.get()
				+ (size==3 ? DeliveryConfig.LARGE.get() : size==2 ? DeliveryConfig.MEDIUM.get() : 0);
	}

	static int size(int units) { return units <= 16 ? 1 : units <= 128 ? 2 : 3; }

	static int fit(boolean[] occupied, int side) {
		outer: for (int i=0;i<54;i++) {
			if (i%9+side>9 || i/9+side>6) continue;
			for (int y=0;y<side;y++) for (int x=0;x<side;x++)
				if (occupied[i+9*y+x]) continue outer;
			return i;
		}
		return -1;
	}

	public static CompoundTag marker(ItemStack stack) {
		if (!stack.is(MinerpModItems.PARCEL.get())) return new CompoundTag();
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
	}

	private static List<ItemStack> bags(ServerPlayer p) {
		var bags = new ArrayList<ItemStack>();
		var equipped = OpenAccessory.resolve(p,(byte)2,false);
		if (equipped.is(MinerpModItems.COURIER_BAG.get())) bags.add(equipped);
		for (var item : p.getInventory().items) if (item.is(MinerpModItems.COURIER_BAG.get())) bags.add(item);
		if (p.getOffhandItem().is(MinerpModItems.COURIER_BAG.get())) bags.add(p.getOffhandItem());
		return bags;
	}

	private static List<ItemStack> contents(ItemStack bag) {
		var items = new ArrayList<ItemStack>();
		var stored = bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
		for(int i=0;i<54;i++) items.add(i<stored.getSlots()?stored.getStackInSlot(i).copy():ItemStack.EMPTY);
		return items;
	}

	private static boolean canReserve(ServerPlayer p,MinerpNetworkData data,CompoundTag next) {
		var grids=new ArrayList<boolean[]>();
		for(var bag:bags(p)) {
			var items=contents(bag);
			boolean[] full=new boolean[54];
			for(int i=0;i<54;i++) full[i]=!items.get(i).isEmpty();
			grids.add(full);
		}
		long free=p.getInventory().items.stream().filter(ItemStack::isEmpty).count();
		var pending=new ArrayList<Integer>();
		for(Tag entry:jobs(data)) {
			var job=(CompoundTag)entry;
			if(!job.contains("picked") && !job.contains("done") && p.getUUID().equals(owner(job,"courier"))) pending.add(job.getInt("size"));
		}
		pending.add(next.getInt("size"));
		pending.sort(Comparator.reverseOrder());
		outer: for(int n:pending) {
			for(var grid:grids) {
				int i=fit(grid,n);
				if(i<0) continue;
				for(int y=0;y<n;y++) for(int x=0;x<n;x++) grid[i+9*y+x]=true;
				continue outer;
			}
			if(n!=1 || --free<0) return false;
		}
		return true;
	}

	private static boolean pack(ServerPlayer p, CompoundTag job) {
		int side = job.getInt("size");
		var box = new ItemStack(MinerpModItems.PARCEL.get());
		box.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(side));
		box.set(DataComponents.CUSTOM_NAME,Component.literal("Посылка №"+job.getLong("id")+" · "+side+"×"+side));
		var tag = new CompoundTag();
		tag.putLong("id",job.getLong("id"));
		tag.putInt("side",side);
		for (var bag : bags(p)) {
			var items = contents(bag);
			boolean[] full = new boolean[54];
			for (int i=0;i<54;i++) full[i]=!items.get(i).isEmpty();
			int start=fit(full,side);
			if(start<0) continue;

			for(int y=0;y<side;y++) for(int x=0;x<side;x++) {
				tag.putBoolean("anchor",x+y==0);
				box.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
				items.set(start+x+y*9,box.copy());
			}
			bag.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(items));
			return true;
		}
		if (side!=1 || p.getInventory().getFreeSlot()<0) return false;
		tag.putBoolean("anchor",true);
		box.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
		return p.getInventory().add(box);
	}

	private static boolean remove(ServerPlayer p,long id) {
		boolean found=false;
		for (var bag : bags(p)) {
			var items=contents(bag);
			boolean changed=false;
			for(int i=0;i<54;i++) if(marker(items.get(i)).getLong("id")==id) {
				found |= marker(items.get(i)).getBoolean("anchor");
				items.set(i,ItemStack.EMPTY);
				changed=true;
			}
			if(changed) bag.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(items));
		}
		for (int i=0;i<p.getInventory().getContainerSize();i++) {
			var item=p.getInventory().getItem(i);
			if(marker(item).getLong("id")==id) {
				found |= marker(item).getBoolean("anchor");
				p.getInventory().setItem(i,ItemStack.EMPTY);
			}
		}
		return found;
	}

	static String dim(String key) {
		int i=key.lastIndexOf(':');
		return i<0 ? key : key.substring(0,i);
	}

	static boolean expired(CompoundTag job,long now,long tick) {
		return job.contains("layDue") ? tick>=job.getLong("layDue") : now>=job.getLong("expires");
	}

	static boolean hasSource(MinerpNetworkData data,CompoundTag job) {
		return !job.contains("layDue") || data.warehouses.containsKey(job.getString("from"));
	}

	static boolean available(CompoundTag job,UUID player,String dimension,long now,long tick) {
		return !job.contains("done") && !job.contains("courier") && !expired(job,now,tick)
				&& !player.equals(owner(job,"sender")) && !player.equals(owner(job,"recipient"))
				&& dim(job.getString("from")).equals(dimension);
	}

	static PostamatCluster pickup(Collection<PostamatCluster> points,PostamatCluster dest) {
		return points.stream().filter(a->!a.key.equals(dest.key) && dim(a.key).equals(dim(dest.key)))
				.min(Comparator.comparingDouble(a->Math.hypot((double)a.blockX-dest.blockX,(double)a.blockZ-dest.blockZ)))
				.orElse(null);
	}

	static void offer(MinerpNetworkData data,PostamatCluster from,PostamatCluster to,UUID buyer,
			MinerpNetworkData.PendingOrder order,MinecraftServer server) {
		var job=route(from,to,1,"Fast".equals(order.speedLabel()));
		job.putUUID("recipient",buyer);
		job.putLong("layDue",order.deliverAtTick());
		var cargo=new ListTag();
		cargo.add(order.stack().save(server.registryAccess()));
		job.put("cargo",cargo);
		add(data,job,CitizenRegistry.get(server).now());
	}

	static void rememberCourier(MinerpNetworkData data,CompoundTag job,long now) {
		job.putLong("seen",now);
		data.setDirty();
	}

	static void abandon(MinerpNetworkData data,CompoundTag job) {
		for(String field:List.of("courier","seen","picked","deadline")) job.remove(field);
		// Invalidate the old physical parcel before another courier takes the job.
		long id=data.delivery.getLong("serial")+1;
		data.delivery.putLong("serial",id);
		job.putLong("id",id);
		data.setDirty();
	}

	private static CompoundTag route(PostamatCluster a, PostamatCluster b,int side,boolean urgent) {
		var job = new CompoundTag();
		int distance=(int)Math.ceil(Math.hypot((double)a.blockX-b.blockX,(double)a.blockZ-b.blockZ));
		job.putString("from",a.key);
		job.putString("to",b.key);
		job.putInt("size",side);
		job.putInt("distance",distance);
		job.putBoolean("urgent",urgent);
		job.putInt("base",price(distance,side));
		job.putInt("fee",price(distance,side)*(100+(urgent?DeliveryConfig.BONUS.get():0))/100);
		return job;
	}

	static ListTag jobs(MinerpNetworkData data) { return CitizenRegistry.list(data.delivery,"jobs"); }

	private static void add(MinerpNetworkData data,CompoundTag job,long now) {
		long id=data.delivery.getLong("serial")+1;
		data.delivery.putLong("serial",id);
		job.putLong("id",id);
		job.putLong("expires",now+DeliveryConfig.TIMEOUT.get()*MINUTE);
		jobs(data).add(0,job);
		data.setDirty();
	}

	private static boolean deposit(MinecraftServer server,MinerpNetworkData data,CompoundTag job) {
		if(!job.contains("cargo")) return true;
		var dest=data.getCluster(job.getString("to"));
		if(dest==null) return false;
		var locker=dest.getLocker(job.getUUID("recipient"));
		var cargo=job.getList("cargo",Tag.TAG_COMPOUND);
		if(job.contains("layDue") && cargo.size()==1) {
			var item=ItemStack.parseOptional(server.registryAccess(),cargo.getCompound(0));
			if(item.isEmpty()) return false;
			var rest=MinerpNetworkData.insertIntoLocker(locker,item);
			if(!rest.isEmpty()) {
				cargo.set(0,rest.save(server.registryAccess()));
				data.setDirty();
				return false;
			}
			job.remove("cargo");
			data.setDirty();
			return true;
		}
		if(locker.stream().filter(ItemStack::isEmpty).count()<cargo.size()) return false;
		var stacks=new ArrayList<ItemStack>();
		for(var entry:cargo) {
			var stack=ItemStack.parseOptional(server.registryAccess(),(CompoundTag)entry);
			if(stack.isEmpty()) return false;
			stacks.add(stack);
		}
		int slot=0;
		for(var stack:stacks) {
			while(!locker.get(slot).isEmpty()) slot++;
			locker.set(slot++,stack);
		}
		job.remove("cargo");
		data.setDirty();
		return true;
	}

	static void tick(MinecraftServer server,MinerpNetworkData data) {
		long tick=server.overworld().getGameTime();
		long now=CitizenRegistry.get(server).now();
		int available=0,history=0;
		var it=jobs(data).iterator();
		while(it.hasNext()) {
			var job=(CompoundTag)it.next();
			if(job.contains("done")) {
				if(job.contains("cargo")) deposit(server,data,job);
				else if(++history>200){it.remove();data.setDirty();}
				continue;
			}
			var courier=job.hasUUID("courier")?server.getPlayerList().getPlayer(job.getUUID("courier")):null;
			if(job.contains("layDue") && !job.contains("picked") && !data.warehouses.containsKey(job.getString("from"))) {
				var dest=data.getCluster(job.getString("to"));
				var store=dest==null?null:pickup(data.warehouses.values(),dest);
				if(store!=null) {
					job.merge(route(store,dest,1,job.getBoolean("urgent")));
					data.setDirty();
				}
			}
			if(courier!=null) rememberCourier(data,job,now);
			boolean due=expired(job,now,tick);
			if(due || job.contains("courier") && now-job.getLong("seen")>=DeliveryConfig.ABSENCE.get()*MINUTE) {
				if(courier!=null) remove(courier,job.getLong("id"));
				if(!due && job.contains("layDue")) abandon(data,job);
				else if(!job.contains("recipient") && !job.contains("courier")) it.remove();
				else {job.putString("done","Автодоставка"); deposit(server,data,job);}
				data.setDirty();
			} else if(!job.contains("recipient") && !job.contains("courier")) available++;
		}
		if(server.getPlayerCount()==0 || available>=4 || now<data.delivery.getLong("next")) return;
		var points=data.getAllClusters();
		if(points.size()<2) return;
		Collections.shuffle(points);
		for(var a:points) for(var b:points) {
			if(a==b || !dim(a.key).equals(dim(b.key))) continue;
			var rng=server.overworld().random;
			int n=data.delivery.getInt("npcCycle")%3+1;
			data.delivery.putInt("npcCycle", n);
			add(data,route(a,b,n,rng.nextInt(3)==0),now);
			data.delivery.putLong("next",now+1000L*DeliveryConfig.INTERVAL.get());
			return;
		}
	}

	public static String collect(ServerPlayer player,String warehouse) {
		var data=MinerpNetworkData.get(player.server);
		for(var entry:jobs(data)) {
			var job=(CompoundTag)entry;
			if(!job.contains("done") && !job.contains("picked") && job.contains("layDue")
					&& warehouse.equals(job.getString("from")) && player.getUUID().equals(owner(job,"courier")))
				return act(player,data,job,"pickup",warehouse,CitizenRegistry.get(player.server).now());
		}
		return "Нет принятых заказов на этом складе";
	}

	private static String location(ServerPlayer p) {
		if(p.containerMenu instanceof PostamatMenu box && p.canInteractWithBlock(box.pos,1)
				&& p.level().getBlockState(box.pos).is(MinerpModBlocks.POSTAMAT.get()))
			return MinerpNetworkData.clusterKey(p.level(),box.pos);
		return "";
	}

	private static String label(MinerpNetworkData data,String key) {
		var point=data.getCluster(key);
		if(point==null) point=data.warehouses.get(key);
		return point==null?key:point.displayLabel();
	}

	private static CompoundTag summary(MinerpNetworkData data,CompoundTag job,long now,long tick) {
		var row=new CompoundTag();
		row.putLong("id",job.getLong("id"));
		row.putString("a",label(data,job.getString("from")));
		row.putString("b",label(data,job.getString("to")));
		row.putString("dim",dim(job.getString("from")));
		int n=job.getInt("size");
		boolean urgent=job.getBoolean("urgent");
		long left=job.getLong("deadline")-now;
		int fee=job.contains("done")?job.getInt("earned"):job.contains("deadline") && left<=0?job.getInt("base"):job.getInt("fee");
		row.putString("info",(job.contains("layDue")?"LayZon":job.contains("sender")?"Игрок":"NPC")+" · "+n+"×"+n+" · "+job.getInt("distance")+" м · "+fee+" Lr"
				+(urgent && !job.contains("done")?(job.contains("deadline")?(left>0?" · "+((left+999)/1000)+" с":" · без бонуса"):" · срочно"):""));
		String remaining="";
		if(job.contains("layDue") && !job.contains("done")) {
			long seconds=Math.max(0,job.getLong("layDue")-tick+19)/20;
			remaining=" · "+seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
		}
		row.putString("status",job.contains("done")?(job.contains("cargo")?"Ячейка полна":job.getString("done")):
				(job.contains("picked")?"В пути":job.contains("courier")?"Принят":"Свободен")+remaining);
		row.putBoolean("picked",job.contains("picked"));
		return row;
	}

	private static String quote(ServerPlayer p,MinerpNetworkData data,String[] a,String here,CompoundTag out) {
		quotes.remove(p);
		if(here.isEmpty()) return "Для отправки откройте постамат";
		var from=data.getCluster(here);
		var dest=data.getCluster(a[3]);
		if(from==null || dest==null || from==dest || !dim(here).equals(dim(dest.key))) return "Выберите другой постамат";
		UUID recipient=null;
		var db=CitizenRegistry.get(p.server);
		for(String key:db.citizens.getAllKeys()) {
			var person=db.citizens.getCompound(key);
			if(person.getString("nick").equalsIgnoreCase(a[4].strip()) || person.getString("number").equalsIgnoreCase(a[4].strip()))
				recipient=person.getUUID("owner");
		}
		if(recipient==null || recipient.equals(p.getUUID())) return "Нужен ник или номер паспорта другого гражданина";
		var cargo=new ListTag();
		var slots=new LinkedHashSet<Integer>();
		int units=0;
		for(String str:a[5].split(",")) {
			int slot=Integer.parseInt(str);
			if(slot<0 || slot>=36 || !slots.add(slot) || slots.size()>9) return "Выберите от 1 до 9 стопок";
			var item=p.getInventory().getItem(slot);
			if(item.isEmpty() || item.is(MinerpModItems.PARCEL.get()) || item.has(DataComponents.CONTAINER)
					|| item.has(DataComponents.BUNDLE_CONTENTS) || item.getCapability(Capabilities.ItemHandler.ITEM)!=null)
				return "Контейнеры и посылки отправлять нельзя";
			cargo.add(item.save(p.registryAccess()));
			units+=item.getCount()*(item.getItem() instanceof BlockItem?2:1);
		}
		if(cargo.isEmpty()) return "Выберите вещи";
		var job=route(from,dest,size(units),a[6].equals("1"));
		job.putUUID("recipient",recipient);
		job.putUUID("sender",p.getUUID());
		job.put("cargo",cargo);
		job.putIntArray("slots",slots.stream().mapToInt(Integer::intValue).toArray());
		quotes.put(p,job);
		out.put("quote",summary(data,job,0,0));
		out.putString("recipient",db.citizens.getCompound(recipient.toString()).getString("name"));
		return "Проверьте получателя и стоимость";
	}

	private static String send(ServerPlayer p,MinerpNetworkData data,String here,long now) {
		var job=quotes.remove(p);
		if(job==null || here.isEmpty() || !job.getString("from").equals(here)) return "Повторите расчёт";
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		int fee=job.getInt("fee");
		if(!Double.isFinite(vars.LRub) || vars.LRub<fee || vars.LRub-fee==vars.LRub) return "Недостаточно средств";
		int[] slots=job.getIntArray("slots");
		for(int i=0;i<slots.length;i++){
			var stack=p.getInventory().getItem(slots[i]);
			if(stack.isEmpty() || !stack.save(p.registryAccess()).equals(job.getList("cargo",10).get(i))) return "Инвентарь изменился";
		}
		for(int slot:slots) p.getInventory().setItem(slot,ItemStack.EMPTY);
		vars.LRub-=fee;
		vars.markSyncDirty();
		job.remove("slots");
		add(data,job,now);
		return "Отправлено · №"+job.getLong("id");
	}

	private static String act(ServerPlayer p,MinerpNetworkData data,CompoundTag job,String op,String here,long now) {
		UUID id=p.getUUID();
		long tick=p.server.overworld().getGameTime();
		if(job.contains("done") || expired(job,now,tick)) return "Заказ уже закрыт";
		if(op.equals("take")) {
			if(!hasSource(data,job) || !available(job,id,MinerpNetworkData.dimension(p.level()),now,tick)) return "Заказ недоступен";
			if(!CitizenRegistry.get(p.server).citizens.contains(p.getStringUUID())) return "Получите паспорт в терминале";
			if(!canReserve(p,data,job)) return "Нет места для коробки";
			job.putUUID("courier",id);
			job.putLong("seen",now);
			if(!job.contains("layDue")) job.putLong("expires",now+DeliveryConfig.TIMEOUT.get()*MINUTE);
			data.setDirty();
			return job.contains("layDue")?"Принято · заберите заказ на складе":"Принято · заберите заказ в постамате";
		}
		if(!id.equals(owner(job,"courier"))) return "Заказ недоступен";
		if(op.equals("lost")) {
			remove(p,job.getLong("id"));
			if(job.contains("layDue")) {
				abandon(data,job);
				return "Заказ снова доступен курьерам";
			}
			job.putString("done","Автодоставка");
			deposit(p.server,data,job);
			data.setDirty();
			return "Передано автодоставке без выплаты";
		}
		boolean picked=job.contains("picked");
		if(!picked && job.contains("layDue")) {
			var store=data.warehouses.get(job.getString("from"));
			if(store==null || !dim(store.key).equals(MinerpNetworkData.dimension(p.level()))) return "Склад недоступен";
			var pos=new net.minecraft.core.BlockPos(store.blockX,store.blockY,store.blockZ);
			if(!p.canInteractWithBlock(pos,1) || !p.level().getBlockState(pos).is(MinerpModBlocks.LAYZON_WAREHOUSE.get()))
				return "Подойдите к складу LayZon";
		} else if(!here.equals(job.getString(picked?"to":"from"))) return "Откройте нужный постамат";
		if(!picked && op.equals("pickup")) {
			if(!pack(p,job)) return "Освободите место для коробки";
			job.putBoolean("picked",true);
			job.putLong("deadline",now+MINUTE*Math.min(25,3+job.getInt("distance")/150));
			data.setDirty();
			return "Коробка получена";
		}
		if(!picked || !op.equals("finish")) return "Обновите список";
		if(!remove(p,job.getLong("id"))) return "Коробка не найдена";
		int fee=job.getInt(now<job.getLong("deadline")?"fee":"base");
		job.putInt("earned",fee);
		job.putString("done","Доставлено");
		data.setDirty();
		deposit(p.server,data,job);
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		vars.LRub+=fee;
		Professions.completed(CitizenRegistry.get(p.server),p.getStringUUID(),0);
		vars.markSyncDirty();
		return "Начислено "+fee+" Lr";
	}

	private static UUID owner(CompoundTag job,String field) {
		return job.hasUUID(field)?job.getUUID(field):null;
	}

	public static void handle(ServerPlayer p,String text) {
		if(!p.isAlive() || p.isSpectator() || !p.containerMenu.getCarried().isEmpty() || !p.containerMenu.stillValid(p)) return;
		if(!AppAccess.require(p)) return;
		String here=location(p);
		if(here.isEmpty() && !(p.containerMenu instanceof TelefonMenu || p.containerMenu instanceof NotebukScreenMenu)) return;
		String[] a=text.split("\\|",-1);
		if(a.length<3) return;
		var data=MinerpNetworkData.get(p.server);
		long now=CitizenRegistry.get(p.server).now();
		var out=new CompoundTag();
		String message="";
		String tab=a[1];
		try {
			if(a[0].equals("quote") && a.length==7) message=quote(p,data,a,here,out);
			else if(a[0].equals("send")) message=send(p,data,here,now);
			else if(a.length==4) {
				long id=Long.parseLong(a[3]);
				for(Tag entry:jobs(data)) {
					var job=(CompoundTag)entry;
					if(job.getLong("id")==id) { message=act(p,data,job,a[0],here,now); break; }
				}
			}
			var rows=new ListTag();
			var id=p.getUUID();
			for(Tag entry:jobs(data)) {
				var job=(CompoundTag)entry;
				boolean mine=id.equals(owner(job,"courier"));
				boolean party=id.equals(owner(job,"sender")) || id.equals(owner(job,"recipient"));
				boolean closed=job.contains("done");
				boolean show=switch(tab) {
					case "free" -> hasSource(data,job) && available(job,id,MinerpNetworkData.dimension(p.level()),now,p.server.overworld().getGameTime());
					case "mine" -> mine && !closed;
					case "track" -> party;
					case "history" -> mine && closed;
					default -> false;
				};
				if(show) rows.add(summary(data,job,now,p.server.overworld().getGameTime()));
			}
			if(tab.equals("new")) {
				var points=new CompoundTag();
				for(var point:data.getAllClusters()) if(!point.key.equals(here) && dim(point.key).equals(MinerpNetworkData.dimension(p.level())))
					points.putString(point.key,point.displayLabel());
				out.put("points",points);
			}
			int offset=Math.clamp(3L*Integer.parseInt(a[2]),0,Math.max(0,(rows.size()-1)/3*3));
			var visible=new ListTag();
			for(int i=offset;i<Math.min(rows.size(),offset+3);i++) visible.add(rows.get(i));
			out.put("rows",visible);
			out.putBoolean("more",offset+3<rows.size());
			out.putInt("index",offset/3);
			out.putString("message",message);
			out.putString("tab",tab);
			out.putString("here",label(data,here));
			CivicPacket.show(p,"delivery",out);
		} catch(NumberFormatException ignored) {}
	}

	public static void clean(ServerPlayer p) {
		var active=new HashSet<Long>();
		for(var entry:jobs(MinerpNetworkData.get(p.server))) {
			var job=(CompoundTag)entry;
			if(!job.contains("done")) active.add(job.getLong("id"));
		}
		for(var bag:bags(p)) {
			var items=contents(bag);
			boolean changed=false;
			for(int i=0;i<54;i++) if(items.get(i).is(MinerpModItems.PARCEL.get()) && !active.contains(marker(items.get(i)).getLong("id"))) {
				items.set(i,ItemStack.EMPTY);
				changed=true;
			}
			if(changed) bag.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(items));
		}
		for(int i=0;i<p.getInventory().getContainerSize();i++) {
			var stack=p.getInventory().getItem(i);
			if(stack.is(MinerpModItems.PARCEL.get()) && !active.contains(marker(stack).getLong("id"))) p.getInventory().setItem(i,ItemStack.EMPTY);
		}
	}
}
