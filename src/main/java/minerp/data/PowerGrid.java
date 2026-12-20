package minerp.data;

import java.util.*;
import minerp.MinerpMod;
import minerp.network.CivicPacket;
import minerp.network.MinerpModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber
public final class PowerGrid {
	static final long MONTH=30L*24000;
	private static final int UNIT=600;
	private static final String PANEL="power_panel",SOLAR="solar_panel";
	private static final Set<String> DEVICES=Set.of("copperlamp","aluminiumlamp","bankomat","signal_tower",
		"server_rack","notebook","desktop_pc","fridge","shop_register","shop_self");
	private record Panel(BlockPos pos,CompoundTag data,HomePlot plot) {}
	private record Selection(ServerLevel world,BlockPos pos,long expires) {}
	private static final Map<ServerPlayer,Selection> selected=new WeakHashMap<>();
	private static final Map<CitizenRegistry,Map<String,List<Panel>>> cache=new WeakHashMap<>();
	private static final Map<ServerLevel,Set<BlockPos>> devices=new WeakHashMap<>();

	private static String dim(ServerLevel level) { return level.dimension().location().toString(); }
	private static String key(BlockPos pos) { return Long.toString(pos.asLong()); }
	private static CompoundTag storage(CitizenRegistry db,String dimension) {
		String k="power/"+dimension;
		if(!db.root.contains(k)) db.root.put(k,new CompoundTag());
		return db.root.getCompound(k);
	}

	private static List<Panel> panels(CitizenRegistry db,String dimension) {
		return cache.computeIfAbsent(db,k->new HashMap<>()).computeIfAbsent(dimension,d->{
			var result=new ArrayList<Panel>();
			var entries=storage(db,d);
			for(String id:entries.getAllKeys()) {
				var data=entries.getCompound(id);
				if(!PANEL.equals(data.getString("kind"))) continue;
				try {
					var pos=BlockPos.of(Long.parseLong(id));
					var home=Homes.at(db,d,pos);
					if(home!=null && home.getInt("parent")>0) home=Homes.find(db,home.getInt("parent"));
					if(home!=null) {
						data.putInt("home",home.getInt("id"));
						data.putString("address",home.getString("name"));
						data.putLong("a",home.getLong("a"));
						data.putLong("b",home.getLong("b"));
					}
					if(home==null && data.contains("home")) continue;
					if(data.contains("a") && data.contains("b")) result.add(new Panel(pos,data,HomePlot.read(data)));
				} catch(NumberFormatException ignored) {}
			}
			result.sort(Comparator.comparing(Panel::pos));
			return result;
		});
	}

	static void invalidate(CitizenRegistry db) { cache.remove(db); }
	private static Panel panel(CitizenRegistry db,String dimension,BlockPos pos) {
		for(var panel:panels(db,dimension)) if(panel.plot.contains(pos)) return panel;
		return null;
	}
	private static boolean on(CompoundTag data) {
		return data.getLong("debt")==0 && !"Авария".equals(data.getString("fault"));
	}

	public static boolean managed(CitizenRegistry db,String dimension,BlockPos pos) {
		return !MinerpMod.MILITARY && panel(db,dimension,pos)!=null;
	}
	public static boolean powered(CitizenRegistry db,String dimension,BlockPos pos) {
		if(MinerpMod.MILITARY) return true;
		var p=panel(db,dimension,pos);
		return p==null || on(p.data);
	}
	public static boolean powered(ServerLevel level,BlockPos pos) {
		return MinerpMod.MILITARY || powered(CitizenRegistry.get(level.getServer()),dim(level),pos);
	}
	public static boolean poweredStable(ServerLevel level,BlockPos pos) { return powered(level,pos); }
	public static boolean charging(ServerLevel level,BlockPos pos) { return powered(level,pos); }
	public static boolean charging(CitizenRegistry db,String dimension,BlockPos pos) { return powered(db,dimension,pos); }
	public static BlockPos panelFor(ServerLevel world,BlockPos pos) {
		var p=panel(CitizenRegistry.get(world.getServer()),dim(world),pos);
		return p==null?null:p.pos;
	}

	static boolean device(BlockState state) {
		var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
		return id.getNamespace().equals("minerp") && DEVICES.contains(id.getPath());
	}
	static void remember(ServerLevel world,BlockPos pos) {
		if(!MinerpMod.MILITARY) devices.computeIfAbsent(world,k->new HashSet<>()).add(pos.immutable());
	}
	@SubscribeEvent public static void placed(BlockEvent.EntityPlaceEvent event) {
		if(event.getLevel() instanceof ServerLevel world && device(event.getPlacedBlock())) remember(world,event.getPos());
	}
	@SubscribeEvent public static void breaking(BlockEvent.BreakEvent event) {
		if(MinerpMod.MILITARY || !(event.getLevel() instanceof ServerLevel world) ||
				!event.getState().is(minerp.init.MinerpModBlocks.POWER_PANEL.get())) return;
		var db=CitizenRegistry.get(world.getServer());
		var data=storage(db,dim(world)).getCompound(key(event.getPos()));
		if(data.getLong("debt")>0) {
			event.setCanceled(true);
			event.getPlayer().displayClientMessage(net.minecraft.network.chat.Component.literal("Сначала оплатите счёт в MineHome"),true);
		}
	}

	static void refresh(ServerLevel world) {
		for(var pos:devices.getOrDefault(world,Set.of())) if(world.hasChunkAt(pos)) PowerLamps.refresh(world,pos);
	}

	public static void change(ServerLevel world,BlockPos pos,String kind,boolean placed) {
		if(MinerpMod.MILITARY || !kind.equals(PANEL) && !kind.equals(SOLAR)) return;
		var db=CitizenRegistry.get(world.getServer());
		var entries=storage(db,dim(world));
		if(placed) {
			var data=new CompoundTag();
			data.putString("kind",kind);
			entries.put(key(pos),data);
		} else {
			var old=entries.getCompound(key(pos));
			if(old.contains("link")) entries.getCompound(Long.toString(old.getLong("link"))).remove("link");
			entries.remove(key(pos));
		}
		invalidate(db);
		db.setDirty();
		if(kind.equals(PANEL)) refresh(world);
	}
	public static void owner(ServerPlayer player,BlockPos pos) {
		var db=CitizenRegistry.get(player.server);
		var tag=storage(db,Homes.dimension(player)).getCompound(key(pos));
		tag.putString("owner",player.getStringUUID());
		db.setDirty();
	}

	static String bind(ServerPlayer player,BlockPos pos,CompoundTag selection) {
		var db=CitizenRegistry.get(player.server);
		String d=Homes.dimension(player);
		var data=storage(db,d).getCompound(key(pos));
		if(!Homes.admin(player) || !PANEL.equals(data.getString("kind"))) return "Нужны права регистратора";
		if(selection==null || !selection.contains("b") || !d.equals(selection.getString("dim"))) return "Сначала отметьте два угла";
		var plot=HomePlot.read(selection);
		if(!plot.contains(pos) || plot.volume()>131072) return "Включите щиток в зону до 131072 блоков";
		for(var entry:Homes.all(db)) {
			var home=(CompoundTag)entry;
			if(d.equals(home.getString("dim")) && plot.intersects(HomePlot.read(home))) return "Зона пересекает жильё MineHome";
		}
		for(var other:panels(db,d)) if(!other.pos.equals(pos) && plot.intersects(other.plot)) return "Здесь уже есть щиток";
		data.remove("home");
		data.putLong("a",selection.getLong("a"));
		data.putLong("b",selection.getLong("b"));
		data.putString("address","Участок "+pos.toShortString());
		if(!data.contains("owner")) data.putString("owner",player.getStringUUID());
		invalidate(db);
		db.setDirty();
		refresh(player.serverLevel());
		return "Щиток подключён · "+plot.dimensions();
	}

	private static boolean access(ServerPlayer p,CitizenRegistry db,CompoundTag data) {
		String uid=p.getStringUUID();
		if(Homes.admin(p) || uid.equals(data.getString("owner"))) return true;
		int id=data.getInt("home");
		if(id<=0) return false;
		for(var entry:Homes.all(db)) {
			var home=(CompoundTag)entry;
			if((home.getInt("id")==id || home.getInt("parent")==id) &&
					(Homes.resident(home,uid) || uid.equals(home.getString("owner")))) return true;
		}
		return false;
	}

	public static String interact(ServerPlayer player,BlockPos pos) {
		var world=player.serverLevel();
		var db=CitizenRegistry.get(player.server);
		var entries=storage(db,dim(world));
		var data=entries.getCompound(key(pos));
		if(PANEL.equals(data.getString("kind"))) {
			var p=panel(db,dim(world),pos);
			if(p==null) return "Отметьте углы и нажмите на щиток инструментом разметки";
			if(!p.pos.equals(pos)) return "Здание уже подключено к другому щитку";
			if(data.contains("fault") && repair(player,pos)) return "Щиток отремонтирован";
			if(!access(player,db,data)) return "Обратитесь к владельцу здания";
			selected.put(player,new Selection(world,pos,world.getGameTime()+1200));
			return data.getString("address")+" · MineHome → Энергия · нажмите на солнечную панель";
		}
		if(!SOLAR.equals(data.getString("kind"))) return "Используйте щиток и солнечную панель";
		var choice=selected.remove(player);
		if(choice==null || choice.world!=world || choice.expires<world.getGameTime()) return "Сначала нажмите на щиток";
		var target=entries.getCompound(key(choice.pos));
		if(!PANEL.equals(target.getString("kind")) || !access(player,db,target) ||
				(data.contains("owner") && !access(player,db,data))) return "Нет доступа";
		if(data.contains("link") && data.getLong("link")!=choice.pos.asLong()) return "Панель уже подключена";
		if(target.contains("link")) entries.getCompound(Long.toString(target.getLong("link"))).remove("link");
		target.putLong("link",pos.asLong());
		data.putLong("link",choice.pos.asLong());
		db.setDirty();
		return "Подключено · днём электричество бесплатно";
	}

	static void accrue(CompoundTag data,long now,int load,boolean solar) {
		if(!data.contains("due")) data.putLong("due",now+MONTH);
		data.putBoolean("solar",solar);
		data.putInt("load",load);
		if(!on(data)) return;
		if(solar) data.putLong("saved",data.getLong("saved")+load);
		else data.putLong("meter",data.getLong("meter")+load);
		if(now<data.getLong("due")) return;
		long units=data.getLong("meter"),credit=Math.max(0,data.getInt("credit"));
		data.putInt("credit",(int)Math.max(0,credit-units));
		data.putLong("debt",(Math.max(0,units-credit)+UNIT-1)/UNIT);
		data.putLong("lastUsage",units);
		data.putLong("lastSaved",data.getLong("saved"));
		data.putLong("saved",0);
		data.putLong("meter",0);
		data.putLong("due",now+MONTH);
	}

	static boolean pay(CitizenRegistry db,CompoundTag data,ServerPlayer p,long expected,long period) {
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		if(!access(p,db,data) || data.getLong("due")!=period || data.getLong("debt")!=expected ||
				expected<=0 || !Double.isFinite(v.LRub) || v.LRub<expected || v.LRub-expected==v.LRub) return false;
		v.LRub-=expected;
		v.markSyncDirty();
		data.putLong("debt",0);
		data.putLong("due",p.server.overworld().getGameTime()+MONTH);
		db.root.putLong("treasury",db.root.getLong("treasury")+expected);
		db.setDirty();
		refresh(p.serverLevel());
		return true;
	}

	static void account(ServerPlayer p,CitizenRegistry db,String[] args) {
		var available=panels(db,Homes.dimension(p)).stream().filter(n->panel(db,Homes.dimension(p),n.pos)==n && access(p,db,n.data)).toList();
		var view=new CompoundTag();
		view.putInt("count",available.size());
		if(!available.isEmpty()) {
			int i=Math.clamp(Integer.parseInt(args[1]),0,available.size()-1);
			var n=available.get(i);
			var data=n.data;
			if(args.length==5) {
				boolean ok=n.pos.asLong()==Long.parseLong(args[2]) && pay(db,data,p,Long.parseLong(args[3]),Long.parseLong(args[4]));
				view.putString("message",ok?"Оплачено":"Проверьте баланс и сумму счёта");
			}
			view.putInt("index",i);
			view.putLong("pos",n.pos.asLong());
			view.putString("address",data.getString("address"));
			view.putLong("debt",data.getLong("debt"));
			view.putLong("due",data.getLong("due"));
			view.putLong("days",Math.clamp((data.getLong("due")-p.server.overworld().getGameTime()+23999)/24000,0,30));
			view.putLong("usage",data.getLong(data.getLong("debt")>0?"lastUsage":"meter"));
			view.putLong("saved",data.getLong(data.getLong("debt")>0?"lastSaved":"saved"));
			view.putInt("load",data.getInt("load"));
			view.putString("source",!on(data)?data.contains("fault")?"Авария":"Отключено":data.getBoolean("solar")?"Солнце":data.contains("link")?"Сеть · ночь":"Городская сеть");
		}
		view.putLong("balance",(long)p.getData(MinerpModVariables.PLAYER_VARIABLES).LRub);
		CivicPacket.show(p,"energy",view);
	}

	static List<BlockPos> outages(ServerLevel world) {
		return panels(CitizenRegistry.get(world.getServer()),dim(world)).stream()
			.filter(p->p.data.contains("fault")).map(Panel::pos).toList();
	}
	public static boolean repair(ServerPlayer p,BlockPos pos) {
		if(p.distanceToSqr(pos.getCenter())>36 || !p.getMainHandItem().is(Items.IRON_INGOT)) return false;
		var db=CitizenRegistry.get(p.server);
		var data=storage(db,Homes.dimension(p)).getCompound(key(pos));
		if(!data.contains("fault")) return false;
		if(!p.isCreative()) p.getMainHandItem().shrink(1);
		data.remove("fault");
		if(Professions.electric(db,p.getStringUUID())) {
			Professions.completed(db,p.getStringUUID(),120);
			Professions.pay(p);
		}
		db.setDirty();
		refresh(p.serverLevel());
		return true;
	}

	@SubscribeEvent public static void tick(LevelTickEvent.Post event) {
		if(!MinerpMod.MILITARY && event.getLevel() instanceof ServerLevel world && world.getGameTime()%20==0
				&& world.getServer().getPlayerCount()>0) step(world);
	}
	static void step(ServerLevel world) {
		var db=CitizenRegistry.get(world.getServer());
		String d=dim(world);
		var all=panels(db,d);
		if(all.isEmpty()) return;
		var load=new HashMap<BlockPos,Integer>();
		for(var player:world.players()) {
			var n=panel(db,d,player.blockPosition());
			if(n!=null && !player.isSpectator()) load.merge(n.pos,1,Integer::sum);
		}
		var known=devices.get(world);
		if(known!=null) for(var it=known.iterator();it.hasNext();) {
			var pos=it.next();
			if(!world.hasChunkAt(pos)) {it.remove();continue;}
			var state=world.getBlockState(pos);
			if(!device(state)) {it.remove();continue;}
			var n=panel(db,d,pos);
			if(n==null || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) &&
					state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.UPPER) continue;
			if(state.hasProperty(PowerLamps.OUTAGE) && !state.getValue(BlockStateProperties.LIT)) continue;
			int units=switch(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()) {
				case "server_rack" -> 5;
				case "desktop_pc","signal_tower" -> 3;
				case "shop_register" -> db.root.getCompound("shopBlocks").getCompound(d+"/"+key(pos)).getBoolean("npc")?2:1;
				default -> 1;
			};
			load.merge(n.pos,units,Integer::sum);
		}
		boolean changed=false;
		for(var n:all) {
			if(panel(db,d,n.pos)!=n) continue;
			var data=n.data;
			boolean before=on(data);
			if(!"Авария".equals(data.getString("fault"))) data.remove("fault");
			boolean daylight=Math.floorMod(world.getDayTime(),24000)<12000;
			boolean solar=daylight && data.contains("link") && SOLAR.equals(storage(db,d).getCompound(Long.toString(data.getLong("link"))).getString("kind"));
			int demand=load.getOrDefault(n.pos,0);
			accrue(data,world.getServer().overworld().getGameTime(),demand,solar);
			if(on(data) && demand>0 && world.random.nextInt(43200)==0) data.putString("fault","Авария");
			changed|=before!=on(data);
		}
		if(changed) refresh(world);
		db.setDirty();
	}
}
