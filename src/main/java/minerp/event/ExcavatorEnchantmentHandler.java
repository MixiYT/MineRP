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

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = "minerp")
public class ExcavatorEnchantmentHandler {

    // Пути к JSON зачарований
    private static final ResourceLocation EXCAVATOR_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "excavator");

    private static final ResourceLocation COLLECTOR_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "collector");

    private static final ResourceLocation SMELTER_ID =
            ResourceLocation.fromNamespaceAndPath("minerp", "smelter");

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        Player player = event.getPlayer();
        if (player == null || player.isCreative()) return;

        // Присест (Shift) — копаем стандартно 1х1
        if (player.isShiftKeyDown()) return;

        ItemStack tool = player.getMainHandItem();

        var enchantmentRegistry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        Holder<Enchantment> excavator = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, EXCAVATOR_ID))
                .orElse(null);
        if (excavator == null) return;

        int enchLevel = tool.getEnchantmentLevel(excavator);
        if (enchLevel <= 0) return;

        boolean onlySameBlockType = enchLevel < 2;

        // Проверяем наличие Collector
        boolean hasCollector = false;
        Holder<Enchantment> collector = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, COLLECTOR_ID))
                .orElse(null);
        if (collector != null) {
            hasCollector = tool.getEnchantmentLevel(collector) > 0;
        }

        // Получаем уровень Smelter
        int smelterLevel = 0;
        Holder<Enchantment> smelter = enchantmentRegistry
                .get(ResourceKey.create(Registries.ENCHANTMENT, SMELTER_ID))
                .orElse(null);
        if (smelter != null) {
            smelterLevel = tool.getEnchantmentLevel(smelter);
        }
        boolean hasSmelter = smelterLevel > 0;

        BlockPos center = event.getPos();
        BlockState centerState = event.getState();

        boolean lookingVertically = Math.abs(player.getXRot()) > 60f;
        Direction facing = player.getDirection();

        for (BlockPos pos : getPlanePositions(center, facing, lookingVertically)) {
            if (minerp.data.HomeDoors.protectedAt(player,pos) || minerp.data.HomeDoors.locked(level,pos)) continue;
            if (pos.equals(center)) continue; // Центральный блок обрабатывается ванильной цепочкой события

            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.getDestroySpeed(level, pos) < 0) continue; // Бедрок и неразрушимые блоки

            if (onlySameBlockType && !state.is(centerState.getBlock())) continue;

            if (tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 1) break;

            if (hasCollector) {
                // Считаем дроп (Fortune / Silk Touch учитываются автоматически)
                BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
                List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, tool);

                level.destroyBlock(pos, false, player);

                for (ItemStack drop : drops) {
                    ItemStack finalStack = drop;

                    // Если есть Smelter — переплавляем дроп с учётом уровня чары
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
                // Collector нет, но ЕСТЬ Smelter — переплавляем предметы и высыпаем на землю
                BlockEntity blockEntity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
                List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, tool);

                level.destroyBlock(pos, false, player);

                for (ItemStack drop : drops) {
                    ItemStack smelted = SmelterEnchantmentHandler.trySmelt(player, drop, smelterLevel);
                    ItemStack toDrop = !smelted.isEmpty() ? smelted : drop;

                    Block.popResource(level, pos, toDrop);
                }
            } else {
                // Стандартный разрушаемый дроп без Smelter и Collector
                level.destroyBlock(pos, true, player);
            }

            if (tool.isDamageableItem()) {
                ServerPlayer serverPlayer = (player instanceof ServerPlayer sp) ? sp : null;
                tool.hurtAndBreak(1, level, serverPlayer, item -> {});
            }
        }
    }

    private static List<BlockPos> getPlanePositions(BlockPos center, Direction facing, boolean vertical) {
        List<BlockPos> list = new ArrayList<>(8);

        if (vertical) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    list.add(center.offset(dx, 0, dz));
                }
            }
        } else if (facing.getAxis() == Direction.Axis.X) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    list.add(center.offset(0, dy, dz));
                }
            }
        } else {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    list.add(center.offset(dx, dy, 0));
                }
            }
        }

        return list;
    }
}