package minerp.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PatientInventoryMixin {
	// Keep the original inventory intact until PlayerEvent.Clone, without changing global gamerules.
	@Inject(method="dropEquipment",at=@At("HEAD"),cancellable=true)
	private void minerp$keepInventory(CallbackInfo ci) {
		if(minerp.MinerpMod.MILITARY) return;
		if((Object)this instanceof ServerPlayer p && p.getPersistentData().getBoolean("minerpKeep")) ci.cancel();
	}
}
