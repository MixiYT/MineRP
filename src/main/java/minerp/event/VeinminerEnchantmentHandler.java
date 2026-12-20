package minerp.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = "minerp")
public class VeinminerEnchantmentHandler {

    private static final ResourceLocation VEINMINER_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "veinminer");

    private static final ResourceLocation COLLECTOR_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "collector");

    private static final ResourceLocation SMELTER_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "smelter");

    // Ограничение количества блоков за одно применение (защита от лагов на огромных жилах)
    private static final int BASE_LIMIT = 32;
    private static final int LIMIT_PER_LEVEL = 16;
    private static final int HARD_CAP = 256;

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        Player player = event.getPlayer();
        if (player == null || player.isCreative()) return;

        // Veinminer работает ТОЛЬКО с зажатым Shift.
        // Excavator (см. ExcavatorEnchantmentHandler) работает наоборот — без Shift,
        // поэтому обе чары можно спокойно держать на одном инструменте одновременно.
        if (!player.isShiftKeyDown()) return;

        ItemStack tool = player.getMainHandItem();
        var enchantmentRegistry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        Holder<Enchantment> veinminer = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, VEINMINER_ID))
                .orElse(null);
        if (veinminer == null) return;

        int enchLevel = tool.getEnchantmentLevel(veinminer);
        if (enchLevel <= 0) return;

        BlockPos center = event.getPos();
        BlockState centerState = event.getState();
        Block targetBlock = centerState.getBlock();

        // Проверяем Collector
        boolean hasCollector = false;
        Holder<Enchantment> collector = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, COLLECTOR_ID))
                .orElse(null);
        if (collector != null) {
            hasCollector = tool.getEnchantmentLevel(collector) > 0;
        }

        // Проверяем Smelter
        int smelterLevel = 0;
        Holder<Enchantment> smelter = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, SMELTER_ID))
                .orElse(null);
        if (smelter != null) {
            smelterLevel = tool.getEnchantmentLevel(smelter);
        }
        boolean hasSmelter = smelterLevel > 0;

        int limit = Math.min(BASE_LIMIT + (enchLevel - 1) * LIMIT_PER_LEVEL, HARD_CAP);

        // BFS по соседним блокам того же типа, что и центральный (жила руды)
        Set<BlockPos> visited = new HashSet<>();
        visited.add(center);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(center);

        List<BlockPos> veinPositions = new ArrayList<>();

        while (!queue.isEmpty() && veinPositions.size() < limit) {
            BlockPos current = queue.poll();

            for (Direction direction : Direction.values()) {
                BlockPos neighbor = current.relative(direction);
                if (visited.contains(neighbor)) continue;
                visited.add(neighbor);

                BlockState neighborState = level.getBlockState(neighbor);
                if (!neighborState.is(targetBlock)) continue;

                veinPositions.add(neighbor);
                if (veinPositions.size() >= limit) break;
                queue.add(neighbor);
            }
        }

        // Центральный блок уже обрабатывается ванильной цепочкой события —
        // здесь трогаем только остальные блоки жилы.
        for (BlockPos pos : veinPositions) {
            if (minerp.data.HomeDoors.protectedAt(player,pos) || minerp.data.HomeDoors.locked(level,pos)) continue;
            if (tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 1) break;

            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.getDestroySpeed(level, pos) < 0) continue; // бедрок и подобные

            if (hasCollector) {
                // Считаем дроп (Fortune / Silk Touch учитываются автоматически) и забираем в инвентарь
                BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
                List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, tool);

                level.destroyBlock(pos, false, player);

                for (ItemStack drop : drops) {
                    ItemStack finalStack = drop;

                    if (hasSmelter) {
                        ItemStack smelted = SmelterEnchantmentHandler.trySmelt(player, drop, smelterLevel);
                        if (!smelted.isEmpty()) {
                            finalStack = smelted;
                        }
                    }

                    if (!player.getInventory().add(finalStack)) {
                        player.drop(finalStack, false);
                    }
                }
            } else if (hasSmelter) {
                // Collector нет, но есть Smelter — переплавляем и высыпаем на землю
                BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
                List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, tool);

                level.destroyBlock(pos, false, player);

                for (ItemStack drop : drops) {
                    ItemStack smelted = SmelterEnchantmentHandler.trySmelt(player, drop, smelterLevel);
                    ItemStack toDrop = !smelted.isEmpty() ? smelted : drop;
                    Block.popResource(level, pos, toDrop);
                }
            } else {
                // Обычное разрушение с дропом, без Collector/Smelter
                level.destroyBlock(pos, true, player);
            }

            if (tool.isDamageableItem()) {
                ServerPlayer serverPlayer = (player instanceof ServerPlayer sp) ? sp : null;
                tool.hurtAndBreak(1, level, serverPlayer, item -> {});
            }
        }
    }
}
