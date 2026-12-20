package minerp.data;

import java.util.*;
import minerp.network.CivicPacket;
import minerp.network.MinerpModVariables;
import minerp.world.inventory.NotebukScreenMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class ServerRacks {
	private static final String[] PARTS = {"mother_plate","processor","ram","brain_hdd","rack_gpu","rack_gpu"};
	private static final double CAPACITY = .25;
	private static CompoundTag child(CompoundTag parent,String key) {
		if (!parent.contains(key)) parent.put(key,new CompoundTag());
		return parent.getCompound(key);
	}
	private static CompoundTag grid(CitizenRegistry db) { return child(db.root,"rackGrid"); }
	private static String id(ServerLevel l,BlockPos pos) { return l.dimension().location()+"/"+pos.asLong(); }

	public static void place(ServerPlayer p,BlockPos pos) {
		var db=CitizenRegistry.get(p.server);
		var owner=child(grid(db),p.getStringUUID());
		var rack=child(child(owner,"racks"),id(p.serverLevel(),pos));
		rack.putLong("pos",pos.asLong());
		rack.putString("label",p.level().dimension().location().getPath()+" · "+pos.toShortString());
		rack.putLong("since",db.now());
		rack.putUUID("key",UUID.randomUUID());
		db.setDirty();
	}

	public static void remove(ServerLevel l,BlockPos pos) {
		var db=CitizenRegistry.get(l.getServer());
		for (String uid:grid(db).getAllKeys()) {
			var racks=grid(db).getCompound(uid).getCompound("racks");
			String id=id(l,pos);
			if (!racks.contains(id)) continue;
			var items=racks.getCompound(id).getCompound("items");
			racks.remove(id);
			db.setDirty();
			for (String key:items.getAllKeys())
				Block.popResource(l,pos,ItemStack.parseOptional(l.registryAccess(),items.getCompound(key)));
		}
	}

	public static void open(ServerPlayer p,BlockPos pos) {
		var db=CitizenRegistry.get(p.server);
		var owner=grid(db).getCompound(p.getStringUUID());
		String id=id(p.serverLevel(),pos);
		if (!owner.getCompound("racks").contains(id)) {
			p.displayClientMessage(Component.literal("Только для владельца стойки"),true);
			return;
		}
		show(p,owner,id,false,"open");
	}

	static double bill(double kw,double hours,double rate,double step) {
		return (rate+kw*step/2)*kw*hours;
	}
	static double yield(double work,boolean realistic,double roll) {
		return realistic ? Math.floor(work/5+roll)*5 : work;
	}
	private static void add(CompoundTag t,String key,double amount) { t.putDouble(key,t.getDouble(key)+amount); }

	static void measure(CompoundTag rack) {
		var tiers=rack.getCompound("tiers");
		double watts=0, mining=0, hosting=0;
		for (int i=0;i<3;i++) {
			int n=i*6;
			int cpu=tiers.getInt(""+(n+1)), ram=tiers.getInt(""+(n+2)), board=tiers.getInt(""+n);
			int gpu=tiers.getInt(""+(n+4))+tiers.getInt(""+(n+5));
			boolean ready=board*cpu*ram*tiers.getInt(""+(n+3))>0;
			rack.putBoolean("ready"+i,ready);
			if (!ready) continue;
			switch (rack.getInt("mode"+i)) {
				case 1 -> { watts+=100+50*cpu+200*gpu; mining+=cpu+gpu*(2+board); }
				case 2 -> { watts+=80+40*cpu+20*ram; hosting+=board+cpu+ram*2; }
			}
		}
		double throttle=watts==0 ? 1 : Math.min(1,(400+1200*tiers.getInt("18"))/watts);
		rack.putDouble("kw",watts/1000);
		rack.putDouble("speed",throttle);
		rack.putDouble("mining",mining*throttle);
		rack.putDouble("hosting",hosting*throttle);
	}

	static boolean supply(CompoundTag owner,CompoundTag rack,double hours,double tariff,boolean managed,boolean powered) {
		double need=rack.getDouble("kw")*hours;
		double charge=rack.getCompound("tiers").contains("19") ? Math.min(hours*.25,CAPACITY-rack.getDouble("power")) : 0;
		double cost=managed?0:tariff*(need+charge);
		if (!managed && owner.getDouble("balance")<cost) { charge=0; cost=tariff*need; }
		if (powered && (managed || owner.getDouble("balance")>=cost)) {
			add(owner,"balance",-cost);
			add(rack,"cost",cost);
			add(rack,"power",charge);
			rack.putString("status",managed?"Щиток":"Сеть");
		} else if (rack.getDouble("power")>=need) {
			add(rack,"power",-need);
			rack.putString("status","Резерв");
		} else {
			rack.putString("status","Нет питания");
			return false;
		}
		return true;
	}

	private static final String[] SERVICES={"LayZon","LayBank"};
	static final long RENT_TICKS=30L*24000;
	public static final int RENT_PRICE=1000;

	static boolean hosting(CompoundTag rack,int i) {
		return rack.getBoolean("ready"+i) && rack.getInt("mode"+i)==2;
	}

	static int capacity(CompoundTag rack,int i) {
		if(!hosting(rack,i)) return 0;
		var t=rack.getCompound("tiers");
		int n=i*6;
		return t.getInt(""+n)+t.getInt(""+(n+1))+2*t.getInt(""+(n+2));
	}

	static int players(CompoundTag rack,int i,long now) {
		var clients=rack.getCompound("clients"+i);
		int count=0;
		for(String id:clients.getAllKeys()) if(clients.getLong(id)>now) count++;
		return count;
	}

	static String tenant(CompoundTag rack,int i,long now) {
		if(!hosting(rack,i)) return "";
		if(!rack.getBoolean("running")) return "Ожидание питания";
		int count=players(rack,i,now);
		int free=capacity(rack,i)-count;
		return (free>0?SERVICES[rack.getInt("offset"+i)%2]+" · "+free+" NPC":"")+
			(count>0?(free>0?"  /  ":"")+"VPN · "+count+" игр.":"");
	}

	static int npcCapacity(CompoundTag rack,long now) {
		int count=0;
		for(int i=0;i<3;i++) count+=Math.max(0,capacity(rack,i)-players(rack,i,now));
		return count;
	}

	static int assign(CompoundTag rack,int i,int[] hosted,long now) {
		int service=hosted[0]<=hosted[1]?0:1;
		rack.putInt("offset"+i,service);
		hosted[service]+=Math.max(0,capacity(rack,i)-players(rack,i,now));
		return service;
	}

	static String placement(int users) {
		return users==0?"деревня":users+" NPC";
	}

	static long npcTicks(CompoundTag rack,long from,long now) {
		long total=0;
		for(int i=0;i<3;i++) {
			if(!hosting(rack,i)) continue;
			total+=capacity(rack,i)*Math.max(0,now-from);
			var clients=rack.getCompound("clients"+i);
			for(String user:clients.getAllKeys()) {
				long end=clients.getLong(user);
				total-=Math.max(0,Math.min(end,now)-Math.max(from,end-RENT_TICKS));
			}
		}
		return Math.max(0,total);
	}

	static double npcIncome(long ticks,double monthly) {
		return ticks*monthly/RENT_TICKS;
	}

	static boolean live(CompoundTag rack,int i) {
		return hosting(rack,i) && rack.getBoolean("running");
	}

	static CompoundTag lease(CitizenRegistry db,String user) {
		return db.root.getCompound("vpnLeases").getCompound(user);
	}

	static boolean connected(CitizenRegistry db,String user,long now) {
		var l=lease(db,user);
		if(l.getLong("end")<=now) return false;
		var r=grid(db).getCompound(l.getString("owner")).getCompound("racks").getCompound(l.getString("rack"));
		int i=l.getInt("blade");
		return live(r,i) && r.getCompound("clients"+i).getLong(user)==l.getLong("end");
	}

	static String reserve(CitizenRegistry db,String user,MinerpModVariables.PlayerVariables vars,long now) {
		if(lease(db,user).getLong("end")>now)
			return connected(db,user,now)?"":"Арендованный сервер отключён";
		if(!Double.isFinite(vars.LRub) || vars.LRub<RENT_PRICE || vars.LRub-RENT_PRICE==vars.LRub) return "Недостаточно Lr";
		for(String uid:grid(db).getAllKeys()) {
			if(uid.equals(user)) continue;
			var owner=grid(db).getCompound(uid);
			var racks=owner.getCompound("racks");
			for(String id:racks.getAllKeys()) {
				var r=racks.getCompound(id);
				for(int i=0;i<3;i++) {
					if(!live(r,i) || players(r,i,now)>=capacity(r,i)) continue;
					long end=now+RENT_TICKS;
					var l=child(child(db.root,"vpnLeases"),user);
					l.putString("owner",uid);
					l.putString("rack",id);
					l.putInt("blade",i);
					l.putLong("end",end);
					child(r,"clients"+i).putLong(user,end);
					vars.LRub-=RENT_PRICE;
					add(r,"income",RENT_PRICE);
					add(owner,"income",RENT_PRICE);
					db.setDirty();
					return "";
				}
			}
		}
		return "Нет доступных серверов игроков";
	}

	public static void rent(ServerPlayer p) {
		boolean pc=p.containerMenu instanceof NotebukScreenMenu;
		if(!pc && !(p.containerMenu instanceof minerp.world.inventory.PhoneVpnMenu)) return;
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		if(!p.containerMenu.stillValid(p) || !AppLibrary.has(vars,pc?2:21) || !AppAccess.require(p)) return;
		var db=CitizenRegistry.get(p.server);
		long now=p.server.overworld().getGameTime();
		String msg=reserve(db,p.getStringUUID(),vars,now);
		if(msg.isEmpty()) {
			minerp.AtmHelper.connectRental(p);
			msg="VPN подключён · осталось "+((lease(db,p.getStringUUID()).getLong("end")-now+23999)/24000)+" игр. дн.";
		}
		var result=new CompoundTag();
		result.putString("message",msg);
		CivicPacket.show(p,"vpnRental",result);
		if(pc) minerp.network.LaptopSyncMessage.sendToPlayer(p);
	}

	static void tick(CitizenRegistry db,long now) {
		if (!db.root.contains("rackGrid") || db.now()-db.root.getLong("rackTick")<5000) return;
		db.root.putLong("rackTick",db.now());
		int[] hosted=new int[SERVICES.length];
		var leases=db.root.getCompound("vpnLeases");
		for(String user:new HashSet<>(leases.getAllKeys()))
			if(leases.getCompound(user).getLong("end")<=now) leases.remove(user);
		db.setDirty();
		for (String uid:grid(db).getAllKeys()) {
			var owner=grid(db).getCompound(uid);
			var racks=owner.getCompound("racks");
			double kw=0;
			var managed=new HashSet<String>();
			for (String id:racks.getAllKeys()) {
				var r=racks.getCompound(id);
				String dim=id.substring(0,id.lastIndexOf('/'));
				if(PowerGrid.managed(db,dim,BlockPos.of(r.getLong("pos")))) managed.add(id);
				else kw+=r.getDouble("kw");
			}
			double tariff=RackConfig.RATE.get()+kw*RackConfig.STEP.get()/2;
			owner.putDouble("hour",bill(kw,1,RackConfig.RATE.get(),RackConfig.STEP.get()));
			for (String id:racks.getAllKeys()) {
				var r=racks.getCompound(id);
				long from=r.contains("billedTick")?r.getLong("billedTick"):now;
				r.putLong("billedTick",now);
				long usage=npcTicks(r,from,now);
				double hours=Math.max(0,db.now()-r.getLong("since"))/3600000.;
				r.putLong("since",db.now());
				for(int i=0;i<3;i++) {
					var clients=r.getCompound("clients"+i);
					for(String user:new HashSet<>(clients.getAllKeys()))
						if(clients.getLong(user)<=now) clients.remove(user);
				}
				if (r.getDouble("kw")==0) { r.putBoolean("running",false); continue; }
				if(hours==0) continue;
				boolean linked=managed.contains(id);
				boolean powered=!linked || PowerGrid.powered(db,id.substring(0,id.lastIndexOf('/')),BlockPos.of(r.getLong("pos")));
				boolean running=supply(owner,r,hours,tariff,linked,powered);
				r.putBoolean("running",running);
				if(!running) continue;
				double ore=ServerRacks.yield(hours*r.getDouble("mining")*RackConfig.ORE.get(),RackConfig.RANDOM.get(),Math.random());

				for(int i=0;i<3;i++) if(hosting(r,i)) {
					assign(r,i,hosted,now);
				}
				double hosting=npcIncome(usage,RackConfig.HOST.get());
				add(r,"uptime",hours);
				add(r,"ore",ore);
				add(r,"income",hosting);
				add(owner,"ore",ore);
				add(owner,"income",hosting);
			}
		}
		for(int j=0;j<SERVICES.length;j++) db.root.putInt("hosted"+j,hosted[j]);
	}

	private static boolean local(ServerPlayer p,String id,CompoundTag rack) {
		var pos=BlockPos.of(rack.getLong("pos"));
		return id.equals(id(p.serverLevel(),pos)) && p.distanceToSqr(pos.getCenter())<=36
				&& p.level().getBlockState(pos).is(minerp.init.MinerpModBlocks.SERVER_RACK.get());
	}
	private static void show(ServerPlayer p,CompoundTag owner,String id,boolean remote,String msg) {
		show(p,owner,id,remote,msg,-1);
	}
	private static void show(ServerPlayer p,CompoundTag owner,String id,boolean remote,String msg,int msgTab) {
		var data=new CompoundTag();
		var rack=owner.getCompound("racks").getCompound(id);
		data.putBoolean("managed",PowerGrid.managed(CitizenRegistry.get(p.server),id.substring(0,id.lastIndexOf('/')),BlockPos.of(rack.getLong("pos"))));
		data.putString("key",rack.getUUID("key").toString());
		data.putString("label",rack.getString("label"));
		data.putBoolean("opening",msg.equals("open"));
		if(msgTab>=0) data.putInt("msgTab",msgTab);
		data.putString("msg",msg.equals("open")?"":msg);
		data.putBoolean("remote",remote);
		data.putBoolean("random",RackConfig.RANDOM.get());
		for (String name:List.of("balance","ore","income","hour")) data.putDouble(name,owner.getDouble(name));
		for (String name:List.of("kw","speed","power","cost","uptime","ore","income")) data.putDouble("r"+name,rack.getDouble(name));
		for (int i=0;i<3;i++) {
			data.putString("tenant"+i,tenant(rack,i,p.server.overworld().getGameTime()));
			data.putInt("mode"+i,rack.getInt("mode"+i));
			data.putBoolean("ready"+i,rack.getBoolean("ready"+i));
		}
		var db=CitizenRegistry.get(p.server);
		data.putString("placement","LayZon: "+placement(db.root.getInt("hosted0"))+" · LayBank: "+placement(db.root.getInt("hosted1")));
		data.putInt("users",rack.getBoolean("running")?npcCapacity(rack,p.server.overworld().getGameTime()):0);
		data.put("tiers",rack.getCompound("tiers").copy());
		data.putString("status",rack.getDouble("kw")==0 ? "Ожидание" : rack.getString("status"));
		CivicPacket.show(p,"rack",data);
	}

	private static int tier(int slot,ItemStack item) {
		var key=BuiltInRegistries.ITEM.getKey(item.getItem());
		if (!key.getNamespace().equals("minerp")) return 0;
		String part=slot==18?"rack_fan":slot==19?"battery":PARTS[slot%6];
		if (slot>=18 || slot%6>=3) return key.getPath().equals(part)?1:0;
		return List.of("brain_"+part,"genius_"+part,"super_genius_"+part,"ultra_genius_"+part).indexOf(key.getPath())+1;
	}

	public static void handle(ServerPlayer p,String command) {
		var db=CitizenRegistry.get(p.server);
		var owner=grid(db).getCompound(p.getStringUUID());
		var racks=owner.getCompound("racks");
		boolean laptop=p.containerMenu instanceof NotebukScreenMenu;
		if(laptop && !AppAccess.require(p)) return;
		if (racks.isEmpty()) {
			p.displayClientMessage(Component.literal("Сначала установите серверную стойку"),true);
			return;
		}
		var ids=racks.getAllKeys().stream().sorted().toList();
		if (command.equals("open") && laptop) { show(p,owner,ids.getFirst(),true,"open"); return; }
		String[] fields=command.split("/");
		if (fields.length!=4) return;
		String id=ids.stream().filter(k->racks.getCompound(k).getUUID("key").toString().equals(fields[0])).findFirst().orElse(null);
		if (id==null) return;
		var r=racks.getCompound(id);
		boolean remote=fields[1].equals("r");
		if (remote ? !laptop : !local(p,id,r)) return;
		int n;
		try { n=Integer.parseInt(fields[3]); } catch (NumberFormatException e) { return; }
		String msg="";
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		switch (fields[2]) {
			case "next" -> {
				if (!remote) return;
				id=ids.get((ids.indexOf(id)+1)%ids.size());
			}
			case "pay" -> {
				if(PowerGrid.managed(db,id.substring(0,id.lastIndexOf('/')),BlockPos.of(r.getLong("pos")))) return;
				if (!Double.isFinite(vars.LRub) || vars.LRub<100 || vars.LRub-100==vars.LRub) msg="Недостаточно денег в LayBank";
				else { vars.LRub-=100; vars.markSyncDirty(); add(owner,"balance",100); msg="Энергосчёт пополнен"; }
			}
			case "take" -> {
				int units=(int)Math.min(1000000-vars.portfolio[1],owner.getDouble("ore"));
				double income=Math.floor(owner.getDouble("income"));
				if (units<0 || !Double.isFinite(vars.LRub+income)) return;
				vars.portfolio[1]+=units;
				vars.LRub+=income;
				add(owner,"ore",-units);
				add(owner,"income",-income);
				vars.markSyncDirty();
				msg="Получено "+units+" OreBit и "+(long)income+" Lr";
			}
			case "mode" -> {
				if (n<0 || n>=9 || n%3!=0 && !r.getBoolean("ready"+n/3)) msg="Нужны плата, процессор, ОЗУ и диск";
				else if(r.getInt("mode"+n/3)!=n%3) {
					int i=n/3;
					if(players(r,i,p.server.overworld().getGameTime())>0) msg="Сервер арендован";
					else {
						r.putInt("mode"+i,n%3);
						measure(r);
						r.putLong("billedTick",p.server.overworld().getGameTime());
						r.putLong("since",db.now());
					}
				}
			}
			case "part" -> {
				if (remote || n<0 || n>19) return;
				if(n<18 && players(r,n/6,p.server.overworld().getGameTime())>0) {msg="Сервер арендован";break;}
				String k=""+n;
				var items=child(r,"items");
				var tiers=child(r,"tiers");
				if (items.contains(k)) {
					var stack=ItemStack.parseOptional(p.registryAccess(),items.getCompound(k));
					if (stack.isEmpty() || !p.getInventory().add(stack)) msg="Освободите место в инвентаре";
					else { items.remove(k); tiers.remove(k); if(n==19) r.putDouble("power",0); }
				} else {
					var hand=p.getMainHandItem();
					int tier=tier(n,hand);
					if (tier==0) msg="Возьмите нужную деталь в основную руку";
					else {
						items.put(k,hand.copyWithCount(1).save(p.registryAccess()));
						tiers.putInt(k,tier);
						hand.shrink(1);
					}
				}
				measure(r);
				r.putLong("billedTick",p.server.overworld().getGameTime());
				r.putLong("since",db.now());
			}
			case "refresh" -> {}
			default -> { return; }
		}
		if (!fields[2].equals("refresh") && !fields[2].equals("next")) db.setDirty();
		show(p,owner,id,remote,msg,fields[2].equals("pay")?1:fields[2].equals("take")?2:0);
	}
}

