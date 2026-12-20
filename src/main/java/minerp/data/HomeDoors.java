package minerp.data;

import static minerp.data.Homes.*;
import java.util.*;
import minerp.init.*;
import minerp.network.CivicPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;

import net.minecraft.world.phys.BlockHitResult;

import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber
public final class HomeDoors {
	private static final java.security.SecureRandom PIN_RANDOM = new java.security.SecureRandom();
	private static final TagKey<Block> EXTRA=BlockTags.create(ResourceLocation.parse("minerp:lockable_doors"));
	private static final Map<ServerPlayer,BlockHitResult> prompts=new WeakHashMap<>();
	private static final Map<ServerPlayer,Long> retry=new WeakHashMap<>();
	public static void survey(ServerPlayer p) {
		if(minerp.MinerpMod.MILITARY) return;
		Homes.survey(p);
	}

	public static boolean protectedAt(Player player,BlockPos pos) {
		if(minerp.MinerpMod.MILITARY) return false;
		if(!(player instanceof ServerPlayer p) || admin(p)) return false;
		var h=at(CitizenRegistry.get(p.server),dimension(p),pos);
		return h!=null && !resident(h,p.getStringUUID());
	}
	@SubscribeEvent(priority=EventPriority.HIGHEST)
	public static void broken(BlockEvent.BreakEvent e) {
		if(minerp.MinerpMod.MILITARY) return;
		if(protectedAt(e.getPlayer(),e.getPos()) || e.getLevel() instanceof ServerLevel world &&
				(locked(world,e.getPos()) || locked(world,e.getPos().above()))) e.setCanceled(true);
	}
	@SubscribeEvent(priority=EventPriority.HIGHEST)
	public static void placed(BlockEvent.EntityPlaceEvent e) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(e.getEntity() instanceof ServerPlayer p)) return;
		if(protectedAt(p,e.getPos())) e.setCanceled(true);
		if(e instanceof BlockEvent.EntityMultiPlaceEvent multi)
			for(var snap:multi.getReplacedBlockSnapshots()) if(protectedAt(p,snap.getPos())) e.setCanceled(true);
	}

	static void access(ServerPlayer p,CitizenRegistry db,CompoundTag h,String[] a) {
		switch(a[0]) {
			case "code" -> {
				int minutes=Integer.parseInt(a[2]);
				require(minutes>=1 && minutes<=10080,"Срок от 1 до 10080 минут");
				String pin=Integer.toString(100000+PIN_RANDOM.nextInt(900000));
				h.putString("pin",pin);
				h.putLong("pinUntil",db.now()+minutes*MINUTE);
				
			}
			case "cancel" -> {h.remove("pin");h.remove("pinUntil");}
			case "revoke" -> {
				require(a[2].equals("members") || a[2].equals("keys"),"Выберите доступ");
				h.getCompound(a[2]).remove(a[3]);
			}
			case "member","card" -> {
				String uid="";
				for(String key:db.citizens.getAllKeys()) {
					var c=db.citizens.getCompound(key);
					if(c.getString("nick").equalsIgnoreCase(a[2]) || c.getString("number").equalsIgnoreCase(a[2])) uid=key;
				}
				require(!uid.isEmpty() && !uid.equals(user(h)),"Нужен ник или номер паспорта другого гражданина");
				String group=a[0].equals("member")?"members":"keys";
				var allowed=h.getCompound(group);
				require(allowed.size()<40 || allowed.contains(uid),"Список заполнен");
				UUID token=UUID.randomUUID();
				if(group.equals("keys")) {
					require(p.getInventory().getFreeSlot()>=0,"Освободите место в инвентаре");
					var card=new ItemStack(MinerpModItems.HOME_KEY.get());
					var tag=new CompoundTag();
					tag.putUUID("key",token);
					card.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
					card.set(DataComponents.CUSTOM_NAME,Component.literal("Ключ · "+h.getString("name")+" · "+db.citizens.getCompound(uid).getString("nick")));
					p.getInventory().add(card);
				}
				allowed.putUUID(uid,token);
				h.put(group,allowed);
			}
			default -> throw new IllegalArgumentException("Неизвестное действие");
		}
	}

	static void lights(ServerPlayer p,CompoundTag h,boolean on) {
		ServerLevel world=p.serverLevel();
		require(dimension(p).equals(h.getString("dim")),"Другая локация");
		var bounds=HomePlot.read(h);
		BlockPos a=new BlockPos(bounds.x(),bounds.y(),bounds.z());
		BlockPos b=new BlockPos(bounds.endX(),bounds.endY(),bounds.endZ());
		require(world.hasChunksAt(a,b),"Подойдите ближе к дому");
		require(world.getGameTime()>=h.getLong("nextLight"),"Подождите секунду");
		h.putLong("nextLight",world.getGameTime()+20);
		for(var pos:BlockPos.betweenClosed(a,b)) {
			var state=world.getBlockState(pos);
			if(state.is(MinerpModBlocks.COPPERLAMP.get()) || state.is(MinerpModBlocks.ALUMINIUMLAMP.get()))
				PowerLamps.set(world,pos,state,on);
		}
	}

	private static boolean card(ServerPlayer p,CompoundTag h) {
		var keys=h.getCompound("keys");
		String id=p.getStringUUID();
		if(!keys.hasUUID(id)) return false;
		return p.getInventory().contains(stack->{
			if(!stack.is(MinerpModItems.HOME_KEY.get())) return false;
			var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
			return tag.hasUUID("key") && tag.getUUID("key").equals(keys.getUUID(id));
		});
	}

	static boolean official(CitizenRegistry db,CompoundTag h,String id) {
		String role=db.roles.getString(id);
		if(!role.equals("police") && !role.equals("fsb")) return false;
		var residents=new HashSet<>(h.getCompound("members").getAllKeys());
		residents.add(user(h));
		for(var uid:residents) {
			var person=db.citizens.getCompound(uid);
			if(person.getInt("level")==3 && person.getLong("until")>db.now()) return true;
		}
		return false;
	}

	private static boolean door(BlockState s) {
		return s.getBlock() instanceof DoorBlock || s.is(BlockTags.DOORS) || s.is(EXTRA);
	}
	private static BlockPos bottom(BlockState s,BlockPos pos) {
		return s.hasProperty(DoorBlock.HALF) && s.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER ? pos.below() : pos;
	}
	public static boolean locked(ServerLevel world,BlockPos clicked) {
		var s=world.getBlockState(clicked);
		if(!door(s)) return false;
		var pos=bottom(s,clicked);
		var h=at(CitizenRegistry.get(world.getServer()),world.dimension().location().toString(),pos);
		return h!=null && h.getCompound("locks").getCompound(Long.toString(pos.asLong())).getString("door")
				.equals(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
	}
	private static void operate(ServerPlayer p,BlockHitResult hit,CompoundTag h,boolean service) {
		var pos=bottom(p.level().getBlockState(hit.getBlockPos()),hit.getBlockPos());
		var world=p.serverLevel();
		var state=world.getBlockState(pos);
		if(!locked(world,pos)) return;
		boolean open=!state.hasProperty(DoorBlock.OPEN) || !state.getValue(DoorBlock.OPEN);
		var clicked=world.getBlockState(hit.getBlockPos());
		var interaction=clicked.useItemOn(p.getMainHandItem(),world,p,InteractionHand.MAIN_HAND,hit);
		var result=interaction==ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
				? clicked.useWithoutItem(world,p,hit) : interaction.result();
		if(result==InteractionResult.PASS && state.getBlock() instanceof DoorBlock vanilla && !vanilla.type().canOpenByHand() && world.getBlockState(pos)==state)
			vanilla.setOpen(p,world,state,pos,open);
		var db=CitizenRegistry.get(p.server);
		h.getCompound("locks").getCompound(Long.toString(pos.asLong())).putLong("close",open?world.getGameTime()+20L*HomeConfig.CLOSE.get():0);
		if(open) {
			String entry=(service?"Служебный вход · ":"Вход · ")+p.getGameProfile().getName();
			log(h,entry);
			if(service) {
				var audit=new CompoundTag();
				audit.putString("title",entry);
				audit.putString("reason",h.getString("name"));
				audit.putString("time",java.time.LocalDateTime.now().toString().substring(0,16));
				CitizenRegistry.list(db.root,"audit").add(0,audit);
				var recipients=new HashSet<>(h.getCompound("members").getAllKeys());
				recipients.add(user(h));
				for(String id:recipients) Homes.notify(p,id,entry+" · "+h.getString("name"));
			}
		}
		db.setDirty();
	}

	static void enter(ServerPlayer p,String pin) {
		var hit=prompts.get(p);
		require(hit!=null && p.canInteractWithBlock(hit.getBlockPos(),1),"Подойдите к двери");
		var pos=bottom(p.level().getBlockState(hit.getBlockPos()),hit.getBlockPos());
		var db=CitizenRegistry.get(p.server);
		var h=at(db,dimension(p),pos);
		if(p.level().getGameTime()<retry.getOrDefault(p,0L)) throw new IllegalArgumentException("Повторите через 2 секунды");
		retry.put(p,p.level().getGameTime()+40);
		require(h!=null && locked(p.serverLevel(),pos) && pin.matches("[0-9]{6}") && pin.equals(h.getString("pin")) && db.now()<h.getLong("pinUntil"),"Код неверен или истёк");
		prompts.remove(p);
		operate(p,hit,h,false);
		var d=new CompoundTag();d.putString("view","close");
		CivicPacket.show(p,"home",d);
	}

	@SubscribeEvent(priority=EventPriority.HIGHEST)
	public static void click(PlayerInteractEvent.RightClickBlock e) {
		if(minerp.MinerpMod.MILITARY) return;
		var state=e.getLevel().getBlockState(e.getPos());
		boolean measuring=e.getItemStack().is(MinerpModItems.SURVEYOR.get());
		boolean installing=e.getEntity().isShiftKeyDown() && e.getItemStack().is(MinerpModItems.DOOR_LOCK.get());
		if(!measuring && !door(state)) return;
		if(e.getLevel().isClientSide()) {
			if(measuring || installing) {
				e.setCanceled(true);
				e.setCancellationResult(InteractionResult.SUCCESS);
			}
			return;
		}
		if(!(e.getEntity() instanceof ServerPlayer p)) return;
		var world=p.serverLevel();
		var pos=bottom(state,e.getPos());
		boolean secured=locked(world,pos);
		if(!measuring && !installing && !secured) return;
		e.setCanceled(true);
		e.setCancellationResult(InteractionResult.SUCCESS);
		if(p.isSpectator() || e.getHand()!=InteractionHand.MAIN_HAND) return;
		if(measuring && state.is(minerp.init.MinerpModBlocks.POWER_PANEL.get())) {Homes.bindPanel(p,e.getPos());return;}
		if(measuring) {mark(p,e.getPos(),p.isShiftKeyDown(),true);return;}
		var db=CitizenRegistry.get(p.server);
		var h=at(db,dimension(p),pos);
		if(h==null || building(h) || state.hasProperty(DoorBlock.HALF) && !HomePlot.read(h).contains(pos.above())) {
			tell(p,"Дверь должна быть внутри жилья");return;
		}
		String key=Long.toString(pos.asLong());
		var locks=h.getCompound("locks");
		String id=p.getStringUUID();
		boolean manage=admin(p) || id.equals(user(h));
		if(!secured) {
			if(!manage) {tell(p,"Нужны права основного жильца");return;}
			if(state.hasProperty(DoorBlock.OPEN) && state.getValue(DoorBlock.OPEN)) {tell(p,"Сначала закройте дверь");return;}
			var record=new CompoundTag();
			record.putString("door",BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
			locks.put(key,record);h.put("locks",locks);
			if(!p.isCreative()) e.getItemStack().shrink(1);
			tell(p,"Замок установлен");
			db.setDirty();
		} else if(manage && p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) {
			locks.remove(key);
			if(!p.isCreative()) p.getInventory().placeItemBackInInventory(new ItemStack(MinerpModItems.DOOR_LOCK.get()));
			tell(p,"Замок снят");
			db.setDirty();
		} else if(resident(h,id) || card(p,h)) operate(p,e.getHitVec(),h,false);
		else if(official(db,h,id)) operate(p,e.getHitVec(),h,true);
		else {
			prompts.put(p,e.getHitVec());
			var d=message(h.getString("name"));d.putString("view","pin");
			CivicPacket.show(p,"home",d);
		}
		p.connection.send(new ClientboundBlockUpdatePacket(world,pos));
		if(state.hasProperty(DoorBlock.HALF)) p.connection.send(new ClientboundBlockUpdatePacket(world,pos.above()));
	}

	@SubscribeEvent public static void close(ServerTickEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		var server=event.getServer();
		if(server.getTickCount()%10!=0 || server.getPlayerCount()==0) return;
		var db=CitizenRegistry.get(server);
		for(var entry:all(db)) {
			var h=(CompoundTag)entry;
			if(!h.contains("locks")) continue;
			var locks=h.getCompound("locks");
			for(String key:locks.getAllKeys()) {
				var tag=locks.getCompound(key);
				if(tag.getLong("close")==0) continue;
				var pos=BlockPos.of(Long.parseLong(key));
				for(var world:server.getAllLevels()) {
					if(!world.dimension().location().toString().equals(h.getString("dim")) || !world.hasChunkAt(pos)
							|| world.getGameTime()<tag.getLong("close")) continue;
					var state=world.getBlockState(pos);
					if(locked(world,pos) && state.hasProperty(DoorBlock.OPEN) && state.getValue(DoorBlock.OPEN)) {
						if(state.getBlock() instanceof DoorBlock door) door.setOpen(null,world,state,pos,false);
						else world.setBlock(pos,state.setValue(DoorBlock.OPEN,false),3);
					}
					tag.remove("close");
					db.setDirty();
				}
			}
		}
	}
}
