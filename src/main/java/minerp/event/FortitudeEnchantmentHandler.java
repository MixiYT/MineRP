package minerp.event;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Fortitude — чара ТОЛЬКО для брони.
 * Чем сильнее "убита" прочность надетой брони, тем сильнее снижается получаемый урон.
 * Атакующая часть (бонус урона от повреждённого оружия) осталась в отдельной чаре Berserk
 * — см. BerserkEnchantmentHandler.
 */
@EventBusSubscriber(modid = "minerp")
public class FortitudeEnchantmentHandler {

    private static final ResourceLocation FORTITUDE_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "fortitude");

    // Снижение получаемого урона за уровень на КАЖДЫЙ предмет брони при "убитой" прочности
    private static final double ARMOR_REDUCTION_PER_LEVEL = 0.12; // -12% за уровень с предмета
    // Суммарный кап снижения урона от всей брони сразу (чтобы не уйти в неуязвимость)
    private static final double ARMOR_REDUCTION_CAP = 0.75;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();

        double totalReduction = 0.0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack armorPiece = victim.getItemBySlot(slot);
            if (armorPiece.isEmpty() || !armorPiece.isDamageableItem()) continue;

            int level = getFortitudeLevel(armorPiece, victim);
            if (level <= 0) continue;

            double missingDurabilityRatio = (double) armorPiece.getDamageValue() / armorPiece.getMaxDamage();
            if (missingDurabilityRatio <= 0) continue;

            totalReduction += missingDurabilityRatio * level * ARMOR_REDUCTION_PER_LEVEL;
        }

        if (totalReduction <= 0) return;

        totalReduction = Math.min(totalReduction, ARMOR_REDUCTION_CAP);
        float newAmount = (float) (event.getAmount() * (1.0 - totalReduction));
        event.setAmount(Math.max(newAmount, 0f));
    }

    private static int getFortitudeLevel(ItemStack stack, Entity entityForRegistryAccess) {
        var enchantmentRegistry = entityForRegistryAccess.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> fortitude = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, FORTITUDE_ID))
                .orElse(null);
        if (fortitude == null) return 0;
        return stack.getEnchantmentLevel(fortitude);
    }
}
