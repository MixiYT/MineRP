package minerp.event;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Berserk — чара ТОЛЬКО для оружия.
 * Чем сильнее "убита" прочность оружия в руке атакующего, тем больше бонус урона.
 * Защитная часть (снижение получаемого урона от повреждённой брони) вынесена
 * в отдельную чару Fortitude — см. FortitudeEnchantmentHandler.
 */
@EventBusSubscriber(modid = "minerp")
public class BerserkEnchantmentHandler {

    private static final ResourceLocation BERSERK_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "berserk");

    // Бонус урона оружия за уровень при полностью "убитой" прочности (доля от 0.0 до 1.0)
    private static final double WEAPON_BONUS_PER_LEVEL = 0.25; // +25% урона за уровень при 0% прочности

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        Entity direct = source.getEntity();

        if (!(direct instanceof Player attacker)) return;

        ItemStack weapon = attacker.getMainHandItem();
        if (!weapon.isDamageableItem()) return;

        int level = getBerserkLevel(weapon, attacker);
        if (level <= 0) return;

        double missingDurabilityRatio = (double) weapon.getDamageValue() / weapon.getMaxDamage();
        if (missingDurabilityRatio <= 0) return; // прочность полная -- бонуса нет

        double bonusMultiplier = missingDurabilityRatio * level * WEAPON_BONUS_PER_LEVEL;
        event.setAmount((float) (event.getAmount() * (1.0 + bonusMultiplier)));
    }

    private static int getBerserkLevel(ItemStack stack, Entity entityForRegistryAccess) {
        var enchantmentRegistry = entityForRegistryAccess.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> berserk = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, BERSERK_ID))
                .orElse(null);
        if (berserk == null) return 0;
        return stack.getEnchantmentLevel(berserk);
    }
}
