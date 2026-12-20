package minerp.event;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "minerp")
public class RunawayEnchantmentHandler {

    private static final ResourceLocation RUNAWAY_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "runaway");

    // Фиксированный ID модификатора скорости — по нему добавляем/обновляем/снимаем бонус
    private static final ResourceLocation SPEED_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "runaway_speed_boost");

    // Порог здоровья, ниже которого включается бонус (доля от максимального ХП)
    private static final double HEALTH_THRESHOLD_RATIO = 0.3; // 30% здоровья

    // Бонус скорости за уровень чары НА ОДНОМ предмете брони (суммируется по всем надетым предметам)
    private static final double SPEED_BONUS_PER_LEVEL = 0.10; // +10% за уровень

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();

        // Событие тикает и на клиенте, и на сервере — атрибуты должен считать только сервер,
        // клиенту значение придёт через синхронизацию.
        if (player.level().isClientSide()) return;
        if (player.isCreative() || player.isSpectator()) return;

        AttributeInstance speedAttribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttribute == null) return;

        int totalLevel = getTotalRunawayLevel(player);
        boolean lowHealth = player.getHealth() <= player.getMaxHealth() * HEALTH_THRESHOLD_RATIO;

        if (totalLevel > 0 && lowHealth) {
            double bonus = totalLevel * SPEED_BONUS_PER_LEVEL;

            // addOrUpdateTransientModifier сам решает: добавить новый модификатор
            // или обновить значение уже существующего с тем же ID — без ручного remove+add
            speedAttribute.addOrUpdateTransientModifier(new AttributeModifier(
                    SPEED_MODIFIER_ID,
                    bonus,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        } else {
            // Здоровье восстановилось выше порога или брони с чарой больше нет — снимаем бонус
            speedAttribute.removeModifier(SPEED_MODIFIER_ID);
        }
    }

    private static int getTotalRunawayLevel(Player player) {
        var enchantmentRegistry = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> runaway = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, RUNAWAY_ID))
                .orElse(null);
        if (runaway == null) return 0;

        int total = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armorPiece = player.getItemBySlot(slot);
            if (armorPiece.isEmpty()) continue;
            total += armorPiece.getEnchantmentLevel(runaway);
        }
        return total;
    }
}
