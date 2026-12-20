package minerp.procedures;

import net.neoforged.neoforge.items.ItemHandlerHelper;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.SimpleParticleType;

import minerp.init.MinerpModParticleTypes;

public class CristalixPickaxePriRazrushieniiBlokaInstrumientomProcedure {
	public static void execute(LevelAccessor world, Entity entity) {
		if (entity == null)
			return;
		if (world instanceof Level _lvl0 && _lvl0.isDay()) {
			if (Mth.nextInt(RandomSource.create(), 1, 20) == 1) {
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(1);
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 1 XP"), true);
			}
			if (Mth.nextInt(RandomSource.create(), 1, 200) == 1) {
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(10);
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(Items.AMETHYST_SHARD).copy();
					_setstack.setCount(1);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 10 XP & Amethyst"), true);
			}
			if (Mth.nextInt(RandomSource.create(), 1, 240) == 1) {
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(5);
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(Items.DIAMOND).copy();
					_setstack.setCount(1);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 5 XP & Diamonds"), true);
			}
		} else {
			if (Mth.nextInt(RandomSource.create(), 1, 10) == 1) {
				if (world instanceof ServerLevel _slevel)
					_slevel.sendParticles((SimpleParticleType) (MinerpModParticleTypes.SHINE.get()), entity.getX(), entity.getY(), entity.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(3);
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 3 XP"), true);
			}
			if (Mth.nextInt(RandomSource.create(), 1, 160) == 1) {
				if (world instanceof ServerLevel _slevel)
					_slevel.sendParticles((SimpleParticleType) (MinerpModParticleTypes.SHINE.get()), entity.getX(), entity.getY(), entity.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(15);
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(Items.AMETHYST_SHARD).copy();
					_setstack.setCount(1);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 15 XP & Amethyst"), true);
			}
			if (Mth.nextInt(RandomSource.create(), 1, 200) == 1) {
				if (world instanceof ServerLevel _slevel)
					_slevel.sendParticles((SimpleParticleType) (MinerpModParticleTypes.SHINE.get()), entity.getX(), entity.getY(), entity.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(10);
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(Items.DIAMOND).copy();
					_setstack.setCount(1);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 10 XP & Diamonds"), true);
			}
			if (Mth.nextInt(RandomSource.create(), 1, 1000) == 1) {
				if (world instanceof ServerLevel _slevel)
					_slevel.sendParticles((SimpleParticleType) (MinerpModParticleTypes.SHINE.get()), entity.getX(), entity.getY(), entity.getZ(), 6, 0.3, 0.3, 0.3, 0.05);
				if (entity instanceof Player _player)
					_player.giveExperienceLevels(30);
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(Items.DIAMOND).copy();
					_setstack.setCount(3);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
				if (entity instanceof Player _player) {
					ItemStack _setstack = new ItemStack(Items.AMETHYST_SHARD).copy();
					_setstack.setCount(5);
					ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
				}
				if (entity instanceof Player _player && !_player.level().isClientSide())
					_player.displayClientMessage(Component.literal("+ 30 XP & Diamonds & Amethyst"), true);
			}
		}
	}
}