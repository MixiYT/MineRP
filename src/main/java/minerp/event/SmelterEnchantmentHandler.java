package minerp.event;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.Optional;

@EventBusSubscriber(modid = "minerp")
public class SmelterEnchantmentHandler {

    private static final ResourceLocation SMELTER_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "smelter");

    // Белый список: чара срабатывает на предметы из СТАНДАРТНЫХ общих тегов руд/сырья,
    // которые заполняются автоматически модами (в т.ч. другими модами, если они следуют
    // общепринятой конвенции) -- поэтому по умолчанию работает и на руды из чужих модов,
    // без ручного перечисления каждой руды:
    //   c:ores            -- сами блоки руды (актуально при Шёлковом касании -- ancient_debris,
    //                         iron_ore, diamond_ore и т.п. из любого мода)
    //   c:raw_materials   -- "сырые" материалы вроде raw_iron/raw_gold/raw_copper (и аналоги
    //                         из других модов)
    // Плюс свой дополнительный тег для ручных исключений/добавлений без правки кода:
    //   data/minerp/tags/item/smelter_whitelist.json
    private static final TagKey<Item> TAG_C_ORES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Item> TAG_C_RAW_MATERIALS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "raw_materials"));
    private static final TagKey<Item> SMELTER_WHITELIST_EXTRA =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("minerp", "smelter_whitelist"));

    // ВАЖНО: приоритет HIGH — Smelter должен переплавлять предметы РАНЬШЕ,
    // чем Collector (см. CollectorEnchantmentHandler, приоритет NORMAL) заберёт их в инвентарь.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBlockDrops(BlockDropsEvent event) {
        Entity breaker = event.getBreaker();

        if (!(breaker instanceof Player player) || player.isCreative()) {
            return;
        }

        var enchantmentRegistry = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> smelter = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, SMELTER_ID))
                .orElse(null);

        if (smelter == null) {
            return;
        }

        ItemStack tool = event.getTool();
        int level = tool.getEnchantmentLevel(smelter);
        if (level <= 0) {
            return;
        }

        // Перебираем уже рассчитанный ванильный дроп (с учётом Удачи/Шёлкового касания)
        for (ItemEntity itemEntity : event.getDrops()) {
            ItemStack originalStack = itemEntity.getItem();
            ItemStack smeltedStack = trySmelt(player, originalStack, level);

            if (!smeltedStack.isEmpty()) {
                itemEntity.setItem(smeltedStack);
            }
        }
    }

    /**
     * Переплавка предмета с учетом уровня Smelter (+50% за каждый уровень выше 1st).
     * Срабатывает для предметов из стандартных тегов c:ores / c:raw_materials (значит,
     * из коробки работает и на руды других модов, если они следуют этой конвенции),
     * а также для всего, что вы добавите в свой тег minerp:smelter_whitelist.
     * Всё остальное (камень, незерак, песок и т.п.) чара не трогает.
     */
    public static ItemStack trySmelt(Player player, ItemStack input, int smelterLevel) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }

        boolean allowed = input.is(TAG_C_ORES)
                || input.is(TAG_C_RAW_MATERIALS)
                || input.is(SMELTER_WHITELIST_EXTRA);
        if (!allowed) {
            return ItemStack.EMPTY; // не в белом списке -- не трогаем
        }

        SingleRecipeInput recipeInput = new SingleRecipeInput(input);
        Optional<RecipeHolder<SmeltingRecipe>> recipe = player.level()
                .getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, recipeInput, player.level());

        if (recipe.isPresent()) {
            ItemStack result = recipe.get().value().getResultItem(player.level().registryAccess()).copy();

            // Базовое количество из рецепта * количество от Удачи
            int baseCount = result.getCount() * input.getCount();

            // Расчет множителя: lvl 1 = 1.0 (+0%), lvl 2 = 1.5 (+50%), lvl 3 = 2.0 (+100%) и т.д.
            double multiplier = 1.0 + (smelterLevel - 1) * 0.5;
            double totalItemsDouble = baseCount * multiplier;

            // Гарантированное количество
            int finalCount = (int) Math.floor(totalItemsDouble);
            double chanceForExtra = totalItemsDouble - finalCount;

            // Шанс выпадения дополнительной единицы при дробных значениях
            if (chanceForExtra > 0 && player.level().getRandom().nextDouble() < chanceForExtra) {
                finalCount += 1;
            }

            result.setCount(finalCount);
            return result;
        }

        return ItemStack.EMPTY;
    }
}
