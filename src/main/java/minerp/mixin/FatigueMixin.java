package minerp.mixin;

import minerp.event.PlayerNeeds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class FatigueMixin {
	@Inject(method="setSprinting",at=@At("HEAD"),cancellable=true)
	private void minerp$preventSprint(boolean sprint,CallbackInfo ci) {
		if(sprint && (Object)this instanceof Player p && PlayerNeeds.exhausted(p)) ci.cancel();
	}

	// The tick handler only enforces the restriction every 20 ticks. Door swings and vanilla
	// input set sprint on other ticks; stop it while sprinting and strip the flag during the
	// short window in which the client may still have it set.
	@Inject(method="aiStep",at=@At("HEAD"))
	private void minerp$clearExhaustedSprint(CallbackInfo ci) {
		if((Object)this instanceof Player p && p.isSprinting() && PlayerNeeds.exhausted(p)) p.setSprinting(false);
	}
}
