package minerp.data;

import minerp.init.MinerpModItems;
import minerp.network.CitySignalPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber
public final class CitySignal {
	static final long BATTERY_MS=600_000;
	static final int RANGE=256, JAM_RANGE=32;

	private static String key(ServerLevel level) {
		return "signal/"+level.dimension().location();
	}

	private static CompoundTag sites(ServerLevel level,boolean create) {
		var db=CitizenRegistry.get(level.getServer());
		String key=key(level);
		if(create && !db.root.contains(key)) db.root.put(key,new CompoundTag());
		return db.root.getCompound(key);
	}

	public static void change(ServerLevel level,BlockPos pos,boolean jammer,boolean placed) {
		if(minerp.MinerpMod.MILITARY) return;
		var db=CitizenRegistry.get(level.getServer());
		var sites=sites(level,true);
		String id=Long.toString(pos.asLong());
		if(placed) {
			var site=new CompoundTag();
			site.putBoolean("jammer",jammer);
			sites.put(id,site);
			if(!jammer) sites.putBoolean("managed",true);
		} else sites.remove(id);
		db.setDirty();
	}

	public static String interact(ServerPlayer player,BlockPos pos,boolean jammer) {
		var level=player.serverLevel();
		var db=CitizenRegistry.get(player.server);
		var sites=sites(level,true);
		String id=Long.toString(pos.asLong());
		if(!sites.contains(id)) change(level,pos,jammer,true);
		var site=sites.getCompound(id);
		if(!jammer) {
			if(player.isShiftKeyDown() && player.hasPermissions(2)) {
				site.putBoolean("off",!site.getBoolean("off"));
				db.setDirty();
			}
			if(!PowerGrid.powered(level,pos)) return "Вышка без питания";
			return site.getBoolean("off")?"Вышка отключена":"Вышка работает · радиус "+RANGE+" м";
		}
		long left=site.getLong("until")-db.now();
		if(left>0) return "Помехи · "+((left+999)/1000)+" с";
		var stack=player.getMainHandItem();
		if(!stack.is(MinerpModItems.BATTERY.get())) return "Нужна батарейка · 10 минут";
		if(!player.isCreative()) stack.shrink(1);
		site.putLong("until",db.now()+BATTERY_MS);
		db.setDirty();
		for(var officer:player.server.getPlayerList().getPlayers()) {
			String role=db.roles.getString(officer.getStringUUID());
			if(role.equals("police") || role.equals("fsb"))
				officer.sendSystemMessage(Component.literal("Помехи · "+level.dimension().location()+" · район X "+
						(Math.floorDiv(pos.getX(),64)*64+32)+" Z "+(Math.floorDiv(pos.getZ(),64)*64+32)));
		}
		return "Глушилка включена · радиус 32 м";
	}

	// Negative means interference. A second tower provides automatic backup.
	static int strength(CompoundTag sites,BlockPos player,int depth,long now) {
		return strength(sites,player,depth,now,null);
	}

	private static int strength(CompoundTag sites,BlockPos player,int depth,long now,ServerLevel world) {
		int best=sites.getBoolean("managed")?0:4;
		for(String id:sites.getAllKeys()) {
			if(id.equals("managed")) continue;
			var site=sites.getCompound(id);
			if(site.getBoolean("off")) continue;
			var pos=BlockPos.of(Long.parseLong(id));
			double distance=player.distSqr(pos);
			if(site.getBoolean("jammer")) {
				if(site.getLong("until")>now && distance<=JAM_RANGE*JAM_RANGE) return -1;
			} else {
				if(distance>RANGE*RANGE || world!=null && !PowerGrid.powered(world,pos)) continue;
				double effective=Math.sqrt(distance)+Math.max(0,depth-3)*6;
				best=Math.max(best,(int)Math.ceil(4*(1-effective/RANGE)));
			}
		}
		return best;
	}

	private static int read(ServerPlayer p) {
		if(minerp.MinerpMod.MILITARY) return 4;
		var level=p.serverLevel();
		var sites=sites(level,false);
		if(sites.isEmpty()) return 4;
		var pos=p.blockPosition();
		int depth=level.hasChunkAt(pos)?level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ())-pos.getY():0;
		return strength(sites,pos,depth,CitizenRegistry.get(p.server).now(),level);
	}

	public static int bars(ServerPlayer p) { return Math.max(0,read(p)); }
	public static boolean online(ServerPlayer p) { return read(p)>0; }

	@SubscribeEvent
	public static void tick(ServerTickEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		var server=event.getServer();
		if(server.getTickCount()%20!=0) return;
		for(var player:server.getPlayerList().getPlayers()) {
			int strength=read(player);
			PacketDistributor.sendToPlayer(player,new CitySignalPacket(strength));
			if(strength<0 && server.getTickCount()%60==0)
				player.playNotifySound(SoundEvents.FIRE_EXTINGUISH,net.minecraft.sounds.SoundSource.BLOCKS,0.12f,1.8f);
		}
	}
}
