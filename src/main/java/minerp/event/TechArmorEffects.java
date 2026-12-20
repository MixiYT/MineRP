package minerp.event;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "minerp")
public final class TechArmorEffects {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PARTS = {"helmet", "chestplate", "leggings", "boots"};

    private TechArmorEffects() {}

    private static boolean wearsSet(Player player, String set) {
        for (int i = 0; i < SLOTS.length; i++) {
            var stack = player.getItemBySlot(SLOTS[i]);
            if (stack.isEmpty()) return false;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!id.getNamespace().equals("minerp") || !id.getPath().equals(set + "_" + PARTS[i])) return false;
        }
        return true;
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 0 || player.isSpectator()) return;
        if (wearsSet(player, "tech_pulse")) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 45, 0, true, false, false));
        } else if (wearsSet(player, "tech_bastion")) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 45, 0, true, false, false));
        }
    }
}
