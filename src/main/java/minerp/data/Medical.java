package minerp.data;

import java.util.*;
import minerp.init.MinerpModItems;
import minerp.network.MinerpModVariables;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static net.minecraft.commands.Commands.literal;

@EventBusSubscriber
public final class Medical {
	private static final ResourceLocation FRACTURE=ResourceLocation.fromNamespaceAndPath("minerp","fracture");
	private static final AttributeModifier SLOW=new AttributeModifier(FRACTURE,-0.35,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	private static final long DAY=86_400_000;
	private record Clinic(ServerLevel level,BlockPos pos) {}

	static CompoundTag card(ServerPlayer p) {
		var db=CitizenRegistry.get(p.server);
		String key="health/"+p.getStringUUID();
		if(!db.root.contains(key)) { db.root.put(key,new CompoundTag()); db.setDirty(); }
		return db.root.getCompound(key);
	}

	private static Clinic clinic(ServerPlayer p) {
		var db=CitizenRegistry.get(p.server);
		String dim=db.root.getString("hospitalWorld");
		for(var level:p.server.getAllLevels()) if(level.dimension().location().toString().equals(dim))
			return new Clinic(level,BlockPos.of(db.root.getLong("hospitalPos")));
		return null;
	}

	private static boolean near(ServerPlayer p,Clinic c) {
		return c!=null && p.level()==c.level && p.blockPosition().closerThan(c.pos,8);
	}

	private static boolean dead(ServerPlayer p) { return p.isDeadOrDying() || !p.isAlive(); }

	private static void tell(ServerPlayer p,String text) { p.sendSystemMessage(Component.literal(text)); }

	static void injury(ServerPlayer p,boolean fracture) {
		var state=card(p);
		String key=fracture?"fracture":"bleed";
		if(state.getBoolean(key)) return;
		state.putBoolean(key,true);
		CitizenRegistry.get(p.server).setDirty();
		tell(p,fracture?"Перелом · нужна большая аптечка":"Кровотечение · нужен бинт");
	}

	@SubscribeEvent
	public static void damage(LivingDamageEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isCreative() || p.isSpectator()) return;
		if(event.getSource().is(DamageTypeTags.IS_FALL) && event.getNewDamage()>=6) injury(p,true);
		else if(event.getNewDamage()>=4 && event.getSource().getEntity()!=null) injury(p,false);
	}

	@SubscribeEvent
	public static void healing(LivingHealEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator()
				&& (card(p).getBoolean("bleed") || card(p).contains("wake"))) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void blockEntityInteract(PlayerInteractEvent.EntityInteract event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void blockEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void blockRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void blockRightClickItem(PlayerInteractEvent.RightClickItem event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void blockLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void preventAttack(AttackEntityEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}



	// A downed patient cannot drop items or open the inventory from the client,
	// so the same restriction is enforced on the server side.
	@SubscribeEvent
	public static void preventDrop(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getPlayer() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void protect(LivingIncomingDamageEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getEntity() instanceof ServerPlayer p && card(p).contains("wake")) event.setCanceled(true);
	}

	@SubscribeEvent(priority=EventPriority.LOWEST)
	public static void death(LivingDeathEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer p)) return;
		var state=card(p);
		var db=CitizenRegistry.get(p.server);
		if(clinic(p)==null || p.isCreative() || p.isSpectator()) {
			p.getPersistentData().putBoolean("minerpKeep",true);
			state.remove("bleed");
			state.remove("fracture");
			state.remove("wake");
			state.remove("downPos");
			db.setDirty();
			return;
		}
		event.setCanceled(true);
		p.setHealth(1);
		p.stopRiding();
		p.closeContainer();
		p.stopUsingItem();
		state.putLong("wake",p.server.overworld().getGameTime()+1200);
		state.putLong("downPos",p.blockPosition().asLong());
		// Keep the dead player alive long enough for recovery() to revive them.
		p.setHealth(1);
		db.setDirty();
		tell(p,"Потеря сознания · до госпитализации 60 секунд");
		for(var helper:p.serverLevel().players()) if(helper!=p)
			tell(helper,"Вызов помощи · "+p.getScoreboardName()+" · "+p.blockPosition().toShortString()+" · нужна большая аптечка");
	}

	@SubscribeEvent
	public static void clone(PlayerEvent.Clone event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.isWasDeath() && event.getOriginal().getPersistentData().getBoolean("minerpKeep"))
			event.getEntity().getInventory().replaceWith(event.getOriginal().getInventory());
	}

	public static void aid(ServerPlayer patient,boolean kit) {
		if(minerp.MinerpMod.MILITARY) return;
		if(dead(patient)) return;
		var state=card(patient);
		state.remove("bleed");
		if(kit) {
			state.remove("fracture");
			state.remove("wake");
			state.remove("downPos");
			patient.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(FRACTURE);
			patient.setHealth(Math.max(patient.getHealth(),Math.min(8,patient.getMaxHealth())));
		}
		CitizenRegistry.get(patient.server).setDirty();
	}

	private static boolean needed(ServerPlayer patient,boolean kit) {
		var state=card(patient);
		return state.getBoolean("bleed") || kit && (state.contains("wake") || state.getBoolean("fracture"));
	}

	// Crouching with an empty main hand lets a downed neighbour revive by tapping ПКМ.
	@SubscribeEvent
	public static void revive(PlayerInteractEvent.EntityInteract event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer helper) || !(event.getTarget() instanceof ServerPlayer target)
				|| helper==target || !helper.isShiftKeyDown() || card(helper).contains("wake")) return;
		var state=card(target);
		if(!state.contains("wake") || !helper.getMainHandItem().isEmpty()) return;
		state.remove("wake");
		state.remove("downPos");
		state.remove("fracture");
		state.remove("bleed");
		target.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(FRACTURE);
		target.setHealth(Math.max(target.getHealth(),Math.min(8,target.getMaxHealth())));
		CitizenRegistry.get(target.server).setDirty();
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
		tell(helper,"Сознание восстановлено");
		tell(target,"Помощь оказал "+helper.getScoreboardName());
	}

	@SubscribeEvent
	public static void assist(PlayerInteractEvent.EntityInteract event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer helper) || !(event.getTarget() instanceof ServerPlayer target)
				|| helper==target || helper.isSpectator() || helper.distanceToSqr(target)>25 || card(helper).contains("wake")) return;
		var stack=event.getItemStack();
		boolean kit=stack.is(MinerpModItems.BIG_MEDKIT.get());
		if(!kit && !stack.is(MinerpModItems.BANDAGE.get())) return;
		if(!needed(target,kit)) return;
		aid(target,kit);
		if(!helper.isCreative()) stack.shrink(1);
		event.setCancellationResult(InteractionResult.SUCCESS);
		event.setCanceled(true);
		tell(helper,"Помощь оказана");
		tell(target,"Помощь оказал "+helper.getScoreboardName());
	}

	private static boolean charge(ServerPlayer p,long fee) {
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		if(!Double.isFinite(v.LRub) || v.LRub<fee || v.LRub-fee==v.LRub) return false;
		v.LRub-=fee;
		v.markSyncDirty();
		var db=CitizenRegistry.get(p.server);
		db.root.putLong("treasury",db.root.getLong("treasury")+fee);
		db.setDirty();
		return true;
	}

	static void treat(ServerPlayer p) {
		var db=CitizenRegistry.get(p.server);
		var state=card(p);
		aid(p,true);
		if(!dead(p)) {
			p.setHealth(p.getMaxHealth());
			p.clearFire();
			p.resetFallDistance();
		}
		state.putInt("visits",state.getInt("visits")+1);
		if(state.getLong("policy")>db.now()) tell(p,"Лечение покрыто страховкой");
		else if(charge(p,150)) tell(p,"Лечение · списано 150 Lr");
		else {
			state.putLong("debt",state.getLong("debt")+150);
			tell(p,"Долг за лечение · 150 Lr. Для оплаты /med pay");
		}
	}

	private static void recover(ServerPlayer p) {
		var c=clinic(p);
		if(c==null) { aid(p,true); return; }
		BlockPos dest=c.pos;
		for(var candidate:BlockPos.spiralAround(c.pos,4,net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.SOUTH)) {
			if(c.level.isEmptyBlock(candidate) && c.level.isEmptyBlock(candidate.above()) && c.level.getBlockState(candidate.below()).isSolid()) {
				dest=candidate.immutable();
				break;
			}
		}
		p.teleportTo(c.level,dest.getX()+0.5,dest.getY(),dest.getZ()+0.5,p.getYRot(),0);
		// A downed player may be dead when the timer expires; revive before treating.
		if(dead(p)) p.setHealth(1);
		treat(p);
	}

	@SubscribeEvent
	public static void tick(PlayerTickEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
		var state=card(p);
		if(state.contains("wake")) {
			long left=state.getLong("wake")-p.server.overworld().getGameTime();
			if(left<=0) {
				recover(p);
				return;
			}
			if(p.containerMenu!=p.inventoryMenu) p.closeContainer();
			p.stopUsingItem();
			p.setDeltaMovement(Vec3.ZERO);
			p.setSprinting(false);
			p.setHealth(1);
			var point=BlockPos.of(state.getLong("downPos"));
			if(!p.blockPosition().equals(point)) p.teleportTo(point.getX()+0.5,point.getY(),point.getZ()+0.5);
			if(p.tickCount%10==0) p.displayClientMessage(Component.literal("Без сознания · "+((left+19)/20)+" с"),true);
			return;
		}
		if(p.tickCount%20!=0) return;
		var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
		boolean active=!p.isCreative() && !p.isSpectator();
		if(active && state.getBoolean("fracture") && !speed.hasModifier(FRACTURE)) speed.addTransientModifier(SLOW);
		if(!active) { speed.removeModifier(FRACTURE); return; }
		if(state.getBoolean("bleed") && p.tickCount%100==0 && p.getHealth()>4) p.setHealth(Math.max(4,p.getHealth()-1));
	}

	@SubscribeEvent
	public static void commands(RegisterCommandsEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		var root=literal("med");
		for(String op:List.of("set","remove","card","insure","pay","treat","help"))
			root.then(literal(op).requires(s->!Set.of("set","remove").contains(op) || s.hasPermission(2))
					.executes(ctx->{var p=ctx.getSource().getPlayerOrException(); tell(p,action(p,op)); return 1;}));
		event.getDispatcher().register(root);
	}

	static String action(ServerPlayer p,String op) {
		var db=CitizenRegistry.get(p.server);
		var state=card(p);
		var c=clinic(p);
		if(op.equals("card")) return "Лечений "+state.getInt("visits")+" · долг "+state.getLong("debt")+" Lr · страховка "+
				Math.max(0,(state.getLong("policy")-db.now()+59999)/60000)+" мин"+
				(state.getBoolean("bleed")?" · кровотечение":"")+(state.getBoolean("fracture")?" · перелом":"")+
				(c==null?" · больница не назначена":" · больница "+c.level.dimension().location()+" "+c.pos.toShortString());
		if(state.contains("wake")) return "Без сознания";
		switch(op) {
			case "set" -> {
				db.root.putString("hospitalWorld",p.level().dimension().location().toString());
				db.root.putLong("hospitalPos",p.blockPosition().asLong());
				db.setDirty();
				return "Больница · "+p.blockPosition().toShortString();
			}
			case "remove" -> { db.root.remove("hospitalWorld"); db.setDirty(); return "Больница отключена"; }
			case "insure" -> {
				if(c==null) return "Больница не назначена";
				if(state.getLong("policy")>db.now()) return "Страховка уже действует";
				if(!charge(p,300)) return "Нужно 300 Lr";
				state.putLong("policy",db.now()+DAY);
				return "Страховка · 24 часа";
			}
			case "pay" -> {
				long debt=state.getLong("debt");
				if(debt<=0) return "Долгов нет";
				if(!charge(p,debt)) return "Недостаточно средств";
				state.remove("debt");
				return "Долг оплачен";
			}
			case "help" -> {
				if(!state.getBoolean("bleed") && !state.getBoolean("fracture")) return "Нет травм";
				if(state.getLong("called")>db.now()) return "Вызов уже отправлен";
				for(var helper:p.serverLevel().players()) if(helper!=p) tell(helper,"Нужна помощь · "+p.getScoreboardName()+" · "+p.blockPosition().toShortString());
				state.putLong("called",db.now()+60000);
				db.setDirty();
				return "Вызов отправлен";
			}
			default -> {
				if(!near(p,c)) return "Подойдите к больнице";
				if(!state.getBoolean("bleed") && !state.getBoolean("fracture") && p.getHealth()>=p.getMaxHealth()) return "Лечение не требуется";
				if(dead(p)) return "Сначала вернитесь в сознание";
				treat(p);
				return "Лечение завершено";
			}
		}
	}

	// MineHealth: the phone and laptop app only reads the medical card and calls the same
	// server-side actions as the chat commands, so pricing and permissions stay in one place.
	public static void handle(ServerPlayer p,String text) {
		if(p.isSpectator() || !p.isAlive() || text.chars().anyMatch(Character::isISOControl)) return;
		boolean phone=p.containerMenu instanceof minerp.world.inventory.TelefonMenu menu && menu.stillValid(p);
		boolean laptop=p.containerMenu instanceof minerp.world.inventory.NotebukScreenMenu menu && menu.stillValid(p);
		if(!phone && !laptop) return;
		if(!AppLibrary.has(p.getData(MinerpModVariables.PLAYER_VARIABLES),AppLibrary.HEALTH)) return;
		if(!CitySignal.online(p)) { p.displayClientMessage(Component.literal("Нет связи"),true); return; }
		String message="";
		switch(text) {
			case "info" -> {}
			case "insure","pay","help" -> message=action(p,text);
			default -> { return; }
		}
		var data=new CompoundTag();
		var state=card(p);
		var c=clinic(p);
		data.putInt("visits",state.getInt("visits"));
		data.putInt("debt",(int)Math.min(Integer.MAX_VALUE,state.getLong("debt")));
		data.putInt("policy",(int)Math.max(0,Math.min(Integer.MAX_VALUE,(state.getLong("policy")-db(p).now()+59999)/60000)));
		data.putBoolean("bleed",state.getBoolean("bleed"));
		data.putBoolean("fracture",state.getBoolean("fracture"));
		data.putBoolean("hospital",c!=null);
		data.putString("message",message);
		minerp.network.CivicPacket.show(p,"medical",data);
	}

	private static CitizenRegistry db(ServerPlayer p) { return CitizenRegistry.get(p.server); }
}
