package minerp.data;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.WeakHashMap;
import minerp.init.MinerpModBlocks;
import minerp.init.MinerpModItems;
import minerp.network.PulsePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber
public final class PulseGame {
	private static final WeakHashMap<ServerPlayer,Session> sessions=new WeakHashMap<>();
	public static final int TIMEOUT=200;
	static final long REST=30*60_000L;

	private record Session(long id,BlockPos pos,String point,Block block,int round,int zone,long start) {
		void show(ServerPlayer player,String message) {
			sessions.put(player,this);
			PacketDistributor.sendToPlayer(player,new PulsePacket(id,round,zone,start,message));
		}
	}

	public static int marker(long elapsed,int round) {
		int phase=(int)(Math.max(0,elapsed)*(3+round)%400);
		return 200-Math.abs(200-phase);
	}

	public static int radius(int round) { return 36-4*round; }

	static boolean hit(long elapsed,int round,int zone) {
		return elapsed>=0 && elapsed<TIMEOUT && Math.abs(marker(elapsed,round)-zone)<=radius(round);
	}

	static long waitMs(CitizenRegistry db,String player,String point) {
		var locks=db.root.getCompound("pulseLocks");
		return Math.max(0,Math.max(locks.getLong(player),locks.getLong(point))-db.now());
	}

	static boolean reserve(CitizenRegistry db,String player,String point) {
		if(waitMs(db,player,point)>0) return false;
		var locks=db.root.getCompound("pulseLocks");
		for(String key:java.util.List.copyOf(locks.getAllKeys()))
			if(locks.getLong(key)<=db.now()) locks.remove(key);
		locks.putLong(player,db.now()+REST);
		locks.putLong(point,db.now()+REST);
		db.root.put("pulseLocks",locks);
		db.setDirty();
		return true;
	}

	static void incident(CitizenRegistry db,CompoundTag person,String reason,boolean automatic) {
		var line=new CompoundTag();
		String title="Тревога";
		if(automatic) {
			if(person.getLong("until")<=db.now() || person.getInt("level")<1) {
				person.putInt("level",1);
				person.putString("reason",reason);
			}
			person.putLong("until",Math.max(person.getLong("until"),db.now()+600_000L));
			line.putInt("amount",150);
			line.putString("id",UUID.randomUUID().toString());
			title="Розыск · штраф 150 Lr";
		}
		line.putString("title",title+" · Сигнализация");
		line.putString("reason",reason);
		line.putString("time",LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yy HH:mm")));
		CitizenRegistry.list(person,"history").add(0,line);
		var log=line.copy();
		log.putString("reason",person.getString("name")+" · "+reason);
		log.putUUID("citizen",person.getUUID("owner"));
		log.putUUID("staff",new UUID(0,0));
		CitizenRegistry.list(db.root,"audit").add(0,log);
		person.putLong("revision",person.getLong("revision")+1);
		db.setDirty();
	}

	private static String point(ServerPlayer p,BlockPos pos) {
		return p.level().dimension().location()+"@"+pos.asLong();
	}

	private static boolean officer(CitizenRegistry db,ServerPlayer p) {
		String role=db.roles.getString(p.getStringUUID());
		return role.equals("police") || role.equals("fsb");
	}

	private static boolean valid(ServerPlayer p,Session s) {
		return p.isAlive() && !p.isSpectator() && p.getMainHandItem().is(MinerpModItems.PULSE_KEY.get())
				&& point(p,s.pos).equals(s.point) && p.canInteractWithBlock(s.pos,0)
				&& p.level().getBlockState(s.pos).is(s.block)
				&& (s.block!=MinerpModBlocks.BANKOMAT.get() || PowerGrid.powered(p.serverLevel(),s.pos));
	}

	@SubscribeEvent
	public static void click(PlayerInteractEvent.RightClickBlock event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getHand()!=InteractionHand.MAIN_HAND || !event.getItemStack().is(MinerpModItems.PULSE_KEY.get())) return;
		var pos=event.getPos().immutable();
		BlockState state=event.getLevel().getBlockState(pos);
		if(!state.is(MinerpModBlocks.BANKOMAT.get()) && !state.is(MinerpModBlocks.POSTAMAT.get())) return;
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.SUCCESS);
		if(!(event.getEntity() instanceof ServerPlayer p)) return;
		if(state.is(MinerpModBlocks.BANKOMAT.get()) && !PowerGrid.powered(p.serverLevel(),pos)) {
			p.displayClientMessage(Component.literal("Банкомат без питания"),true);
			return;
		}
		var db=CitizenRegistry.get(p.server);
		if(!db.citizens.contains(p.getStringUUID())) {
			p.displayClientMessage(Component.literal("Сначала получите паспорт"),true);
			return;
		}
		long left=waitMs(db,p.getStringUUID(),point(p,pos));
		if(left>0) {
			p.displayClientMessage(Component.literal("Перерыв · "+((left+59_999)/60_000)+" мин"),true);
			return;
		}
		var s=new Session(p.getRandom().nextLong(),pos,point(p,pos),state.getBlock(),0,0,p.level().getGameTime());
		if(valid(p,s)) s.show(p,state.is(MinerpModBlocks.BANKOMAT.get())?"Банкомат":"Постамат");
	}

	private static void alarm(ServerPlayer p,Session s,CitizenRegistry db) {
		String target=s.block==MinerpModBlocks.BANKOMAT.get()?"банкомат":"постамат";
		String reason="Попытка ограбления · "+target+" · "+s.pos.toShortString()+" · "+p.level().dimension().location();
		boolean automatic=true;
		for(var staff:p.server.getPlayerList().getPlayers()) {
			if(staff==p || !officer(db,staff)) continue;
			automatic=false;
			staff.sendSystemMessage(Component.literal("Тревога! "+reason+" · "+p.getScoreboardName()));
		}
		if(!automatic) Professions.call(db,p,s.pos);
		incident(db,db.citizens.getCompound(p.getStringUUID()),reason,automatic);
		p.sendSystemMessage(Component.literal(automatic?"Сигнализация · розыск и штраф 150 Lr":"Сигнализация · полиция уведомлена"));
		p.level().playSound(null,s.pos,net.minecraft.sounds.SoundEvents.BELL_BLOCK,
				net.minecraft.sounds.SoundSource.BLOCKS,1.5f,1.7f);
	}

	public static void press(ServerPlayer p,PulsePacket.Press action) {
		if(minerp.MinerpMod.MILITARY) return;
		var s=sessions.get(p);
		if(s==null || s.id!=action.id() || s.round!=action.round()) return;
		sessions.remove(p);
		long now=p.level().getGameTime();
		long elapsed=now-s.start;
		String result;
		if(!valid(p,s) || elapsed>=TIMEOUT) result="Попытка прервана";
		else if(s.round!=0 && !hit(elapsed,s.round,s.zone)) result="Промах";
		else if(s.round==3) {
			// A fixed synthetic prize. No account or postamat contents are read.
			int bills=3+p.getRandom().nextInt(8);
			p.getInventory().placeItemBackInInventory(new ItemStack(MinerpModItems.LR_10.get(),bills));
			result="Получено "+(10*bills)+" Lr";
		} else {
			if(s.round==0) {
				var db=CitizenRegistry.get(p.server);
				if(!db.citizens.contains(p.getStringUUID()) || !reserve(db,p.getStringUUID(),s.point)) {
					PacketDistributor.sendToPlayer(p,new PulsePacket(s.id,-1,0,now,"Точка недоступна"));
					return;
				}
				alarm(p,s,db);
			}
			new Session(s.id,s.pos,s.point,s.block,s.round+1,45+p.getRandom().nextInt(111),now+8).show(p,"");
			return;
		}
		PacketDistributor.sendToPlayer(p,new PulsePacket(s.id,-1,0,now,result));
	}
}
