package minerp.data;

import java.util.*;
import minerp.network.MinerpModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber
public final class Professions {
	static boolean officer(CitizenRegistry db,String id) {
		return Set.of("police","fsb").contains(db.roles.getString(id));
	}

	static boolean seller(CitizenRegistry db,String id) {
		var blocks=db.root.getCompound("shopBlocks");
		for(String key:blocks.getAllKeys()) if(id.equals(blocks.getCompound(key).getString("staff"))) return true;
		return false;
	}

	static boolean electric(CitizenRegistry db,String id) {
		return db.citizens.getCompound(id).getBoolean("electrician");
	}

	static boolean allowed(CitizenRegistry db,String id,String job) {
		boolean service=officer(db,id),shop=seller(db,id),power=electric(db,id);
		return (service?1:0)+(shop?1:0)+(power?1:0)<2 || switch(job) {
			case "police","fsb" -> service;
			case "seller" -> shop;
			case "electrician" -> power;
			default -> false;
		};
	}

	static String describe(CitizenRegistry db,String id) {
		var names=new ArrayList<String>();
		if(officer(db,id)) names.add(db.roles.getString(id).equals("fsb")?"ФСБ":"Полиция");
		if(seller(db,id)) names.add("Продавец");
		if(electric(db,id)) names.add("Электрик");
		return names.isEmpty()?"Нет основной работы":String.join(" · ",names);
	}

	static void completed(CitizenRegistry db,String id,long wage) {
		if(!db.citizens.contains(id)) return;
		var person=db.citizens.getCompound(id);
		person.putInt("completed",person.getInt("completed")+1);
		person.putLong("earnedPending",person.getLong("earnedPending")+wage);
		db.setDirty();
	}

	static void pay(ServerPlayer p) {
		var db=CitizenRegistry.get(p.server);
		var person=db.citizens.getCompound(p.getStringUUID());
		long wage=person.getLong("earnedPending");
		if(wage<=0) return;
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		if(!Double.isFinite(v.LRub) || Math.abs(v.LRub+wage)>=9e15) return;
		v.LRub+=wage;
		v.markSyncDirty();
		person.remove("earnedPending");
		db.setDirty();
		p.sendSystemMessage(Component.literal("Оплата работы · +"+wage+" Lr"));
	}

	@SubscribeEvent
	public static void login(PlayerEvent.PlayerLoggedInEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p) pay(p);
	}

	static void call(CitizenRegistry db,ServerPlayer suspect,BlockPos pos) {
		var call=new CompoundTag();
		call.putString("world",suspect.level().dimension().location().toString());
		call.putLong("position",pos.asLong());
		call.putString("suspect",suspect.getStringUUID());
		call.putLong("until",db.now()+600000);
		CitizenRegistry.list(db.root,"dispatches").add(call);
		db.setDirty();
	}

	static String respond(CitizenRegistry db,ServerPlayer p) {
		if(!officer(db,p.getStringUUID())) return "Нужен служебный доступ";
		var it=CitizenRegistry.list(db.root,"dispatches").iterator();
		while(it.hasNext()) {
			var call=(CompoundTag)it.next();
			if(call.getLong("until")<=db.now() || call.getString("suspect").equals(p.getStringUUID())) continue;
			if(!p.level().dimension().location().toString().equals(call.getString("world"))
					|| !p.blockPosition().closerThan(BlockPos.of(call.getLong("position")),12)) continue;
			it.remove();
			completed(db,p.getStringUUID(),80);
			pay(p);
			return "Прибытие на вызов зафиксировано";
		}
		return "Нет активной тревоги в радиусе 12 блоков";
	}
}
