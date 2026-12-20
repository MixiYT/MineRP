package minerp.event;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static minerp.network.MinerpModVariables.PLAYER_VARIABLES;

@EventBusSubscriber
public final class PlayerNeeds {
	private static final ResourceLocation SLOW=ResourceLocation.fromNamespaceAndPath("minerp","dehydration");
	private static final AttributeModifier PENALTY=new AttributeModifier(SLOW,-0.2,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	public static boolean exhausted(Player p) {
		if(minerp.MinerpMod.MILITARY) return false;
		return !p.isCreative() && !p.isSpectator() && p.getData(PLAYER_VARIABLES).fatigue>=100;
	}

	public static void drink(Entity entity,double amount) {
		if(minerp.MinerpMod.MILITARY) return;
		if(entity instanceof ServerPlayer p) {
			var v=p.getData(PLAYER_VARIABLES);
			v.thirsty=Math.min(4,v.thirsty+amount);
			v.markSyncDirty();
			speed(p);
		}
	}

	@SubscribeEvent
	public static void water(LivingEntityUseItemEvent.Finish event) {
		if(minerp.MinerpMod.MILITARY) return;
		var stack=event.getItem();
		var contents=stack.get(DataComponents.POTION_CONTENTS);
		if(stack.is(Items.POTION) && contents!=null && contents.is(Potions.WATER)) drink(event.getEntity(),2);
	}

	static void speed(ServerPlayer p) {
		var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
		if(speed==null) return;
		boolean thirsty=!p.isCreative() && !p.isSpectator() && p.getData(PLAYER_VARIABLES).thirsty<=0.4;
		if(thirsty && !speed.hasModifier(SLOW)) speed.addTransientModifier(PENALTY);
		else if(!thirsty && speed.hasModifier(SLOW)) speed.removeModifier(SLOW);
	}

	@SubscribeEvent
	public static void tick(PlayerTickEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
		var v=p.getData(PLAYER_VARIABLES);
		if(p.isCreative() || p.isSpectator()) { speed(p); return; }
		// The flag is cheap to clear and closes the one-tick gap between server and client.
		if(exhausted(p) && p.isSprinting()) p.setSprinting(false);
		if(p.tickCount%20!=0) return;
		speed(p);
		var state=p.getPersistentData();
		boolean moved=p.distanceToSqr(state.getDouble("needsX"),state.getDouble("needsY"),state.getDouble("needsZ"))>0.01;
		state.putDouble("needsX",p.getX());
		state.putDouble("needsY",p.getY());
		state.putDouble("needsZ",p.getZ());
		int rest=moved?0:Math.min(60,state.getInt("needsRest")+1);
		state.putInt("needsRest",rest);
		double before=v.fatigue,water=v.thirsty;
		if(p.isSleeping()) v.fatigue=Math.max(0,v.fatigue-25);
		else if(rest>=10) v.fatigue=Math.max(0,v.fatigue-1);
		else if(moved && !p.isPassenger()) {
			double effort=p.isSprinting()?2:1;
			v.thirsty=Math.max(0,v.thirsty-effort/900);
			v.fatigue=Math.min(100,v.fatigue+effort/72);
		}
		if(before!=v.fatigue || water!=v.thirsty) {
			speed(p);
			if(exhausted(p)) p.setSprinting(false);
			if(Math.floor(before/10)!=Math.floor(v.fatigue/10) || Math.ceil(water/0.4)!=Math.ceil(v.thirsty/0.4)
					|| p.isSleeping() || exhausted(p) || before>=100 || v.fatigue==0 && before>0)
				v.markSyncDirty();
		}
	}
}
