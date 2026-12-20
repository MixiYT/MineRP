package minerp.event;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.Iterator;

@EventBusSubscriber(modid = "minerp")
public class CollectorEnchantmentHandler {

    // Путь к чаре
    private static final ResourceLocation COLLECTOR_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "collector");

    // Приоритет по умолчанию (NORMAL) — оставляем НИЖЕ, чем у SmelterEnchantmentHandler
    // (там сейчас HIGH), чтобы Smelter успевал переплавить предмет раньше,
    // чем Collector заберёт его в инвентарь и удалит из списка дропа.
    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        Entity breaker = event.getBreaker();

        //проверка на игрока
        if (!(breaker instanceof Player player)) {
            return;
        }
        // в креативе ничего не собираем и не трогаем ванильное поведение
        if (player.isCreative()) {
            return;
        }

        int level = getCollectorLevel(player, player.getMainHandItem());
        if (level <= 0) {
            return; // на инструменте нет Collector -- работаем как обычно
        }

        // проходим по уже посчитанному списку дропа (Fortune/Silk Touch уже применены)
        collectIntoInventory(player, event.getDrops().iterator());
    }

    // Collector на убийство мобов -- аналогичная логика, только источник дропа другой:
    // список уже готовых ItemEntity от смерти существа (Looting уже учтён), а не от блока.
    // 1 уровень -- только блоки (см. onBlockDrops). 2 уровень -- ещё и мобы. 3 уровень -- ещё и игроки (PvP).
    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        Entity killerEntity = event.getSource().getEntity();
        if (!(killerEntity instanceof Player player)) {
            return; // умер не от игрока напрямую (упал, сгорел и т.п.) -- ничего не делаем
        }
        if (player.isCreative()) {
            return;
        }

        int level = getCollectorLevel(player, player.getMainHandItem());
        if (level <= 0) {
            return;
        }

        boolean victimIsPlayer = event.getEntity() instanceof Player;

        if (victimIsPlayer) {
            if (level < 3) return; // PvP-добыча -- только с 3 уровня
        } else {
            if (level < 2) return; // добыча с мобов -- только со 2 уровня
        }

        collectIntoInventory(player, event.getDrops().iterator());
    }

    private static void collectIntoInventory(Player player, Iterator<ItemEntity> iterator) {
        while (iterator.hasNext()) {
            ItemEntity itemEntity = iterator.next();
            ItemStack stack = itemEntity.getItem();

            boolean added = player.getInventory().add(stack);
            if (added) {
                // предмет ушёл в инвентарь -- убираем его из списка,
                // чтобы игра не заспавнила его ещё и в мире
                iterator.remove();
            }
            // если инвентарь полон -- оставляем предмет в списке,
            // тогда он выпадет на землю/тело моба как обычно (ничего не потеряется)
        }
    }

    private static int getCollectorLevel(Player player, ItemStack tool) {
        var enchantmentRegistry = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> collector = enchantmentRegistry
                .get(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, COLLECTOR_ID))
                .orElse(null);
        if (collector == null) {
            return 0; // зачарование не зарегистрировано / датапак не загружен
        }
        return tool.getEnchantmentLevel(collector);
    }
}
