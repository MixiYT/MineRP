package minerp.data;

import minerp.network.MinerpModVariables;
import minerp.world.inventory.NotebukScreenMenu;
import minerp.world.inventory.TelefonMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class AppLibrary {
	// Stable bit positions, shared by both stores. The browser is a system app.
	public static final int PHONE=19, JOBS=28, HEALTH=29, END=30;
	public static boolean mobile(int id) { return id>=PHONE && id<JOBS; }
	public static boolean has(MinerpModVariables.PlayerVariables v,int id) {
		if(minerp.MinerpMod.MILITARY) return id==2 || id==4 || id==15 || id==21;
		return switch(id) {
			case 0 -> true;
			case 19 -> v.BuyBank;
			case 20 -> v.BuyZon;
			case 21 -> v.BuyVpn;
			case 22 -> v.BuyTgram;
			default -> (v.installedApps & (1<<id))!=0;
		};
	}
	public static int cost(int id) { return id==20?250:0; }
	static boolean grant(MinerpModVariables.PlayerVariables v,int id,boolean phone) {
		if(minerp.MinerpMod.MILITARY) return false;
		if(id<1 || id>=END || phone!=mobile(id) || has(v,id)) return false;
		if(cost(id)>0 && !v.ownsLayZon) {
			if(!Double.isFinite(v.LRub) || v.LRub<cost(id) || v.LRub-cost(id)==v.LRub) return false;
			v.LRub-=cost(id);
		}
		switch(id) {
			case 19 -> v.BuyBank=true;
			case 20 -> v.ownsLayZon=v.BuyZon=true;
			case 21 -> v.BuyVpn=true;
			case 22 -> v.BuyTgram=true;
			default -> v.installedApps|=1<<id;
		}
		return true;
	}
	static boolean uninstall(MinerpModVariables.PlayerVariables v,int id,boolean phone) {
		if(minerp.MinerpMod.MILITARY) return false;
		if(id<1 || id>=END || phone!=mobile(id) || !has(v,id)) return false;
		switch(id) {
			case 19 -> v.BuyBank=false;
			case 20 -> {v.ownsLayZon=true; v.BuyZon=false;}
			case 21 -> v.BuyVpn=false;
			case 22 -> v.BuyTgram=false;
			default -> v.installedApps&=~(1<<id);
		}
		return true;
	}

	private record Download(int id,int ping,int start,int duration) {}
	private static final java.util.Map<ServerPlayer,Download> jobs=new java.util.WeakHashMap<>();
	static int duration(int id,int ping) {
		return 30+(int)Math.ceil((8+id%6)*ping/10.0);
	}
	private static void progress(ServerPlayer p,Download job,int elapsed,String message) {
		var d=new net.minecraft.nbt.CompoundTag();
		d.putInt("id",job==null?-1:job.id());
		if(job!=null) {
			d.putInt("ping",job.ping());
			d.putInt("percent",100*elapsed/job.duration());
		}
		d.putString("message",message);
		minerp.network.CivicPacket.show(p,"download",d);
	}
	public static void tick(net.minecraft.server.MinecraftServer server) {
		for(var p:server.getPlayerList().getPlayers()) {
			var job=jobs.get(p);
			if(job==null) continue;
			if(!CitySignal.online(p)) {
				jobs.remove(p);
				progress(p,null,0,"Нет связи. Загрузка прервана");
				continue;
			}
			int elapsed=server.getTickCount()-job.start();
			if(elapsed<job.duration()) {progress(p,job,elapsed,"");continue;}
			jobs.remove(p);
			var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
			boolean ok=grant(v,job.id(),mobile(job.id()));
			if(ok) v.markSyncDirty();
			progress(p,null,0,ok?"Установлено":"Проверьте баланс");
		}
	}
	public static void install(ServerPlayer p,String text) {
		boolean phone=p.containerMenu instanceof TelefonMenu;
		if(!phone && !(p.containerMenu instanceof NotebukScreenMenu)) return;
		var job=jobs.get(p);
		if(text.equals("status")) {
			progress(p,job,job==null?0:p.server.getTickCount()-job.start(),"");
			return;
		}
		boolean remove=text.startsWith("remove/");
		int id;
		try { id=Integer.parseInt(remove?text.substring(7):text); } catch(NumberFormatException e) { return; }
		if(id<1 || id>=END || phone!=mobile(id)) return;
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		if(remove) {
			if(uninstall(v,id,phone)) {v.markSyncDirty();progress(p,job,job==null?0:p.server.getTickCount()-job.start(),"Удалено");}
			return;
		}
		if(job!=null || has(v,id)) return;
		if(!CitySignal.online(p)) {progress(p,null,0,"Для загрузки нужна сеть");return;}
		if(id==20 && !v.ownsLayZon && v.LRub<cost(id)) {progress(p,null,0,"Недостаточно Lr");return;}
		int ping=minerp.network.LaptopSyncMessage.cachedPing(p);
		job=new Download(id,ping,p.server.getTickCount(),duration(id,ping));
		jobs.put(p,job);
		progress(p,job,0,"");
	}
}
