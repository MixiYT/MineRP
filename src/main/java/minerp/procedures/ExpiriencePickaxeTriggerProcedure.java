package minerp.procedures;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;

public class ExpiriencePickaxeTriggerProcedure {
	public static void execute(Entity entity) {
		if (entity == null)
			return;
		if (Mth.nextInt(RandomSource.create(), 1, 20) == 1) {
			if (entity instanceof Player _player)
				_player.giveExperienceLevels(2);
			if (entity instanceof Player _player && !_player.level().isClientSide())
				_player.displayClientMessage(Component.literal("+ 2 XP"), true);
		}
		if (Mth.nextInt(RandomSource.create(), 1, 200) == 1) {
			if (entity instanceof Player _player)
				_player.giveExperienceLevels(20);
			if (entity instanceof Player _player && !_player.level().isClientSide())
				_player.displayClientMessage(Component.literal("+ 20 XP"), true);
		}
		if (Mth.nextInt(RandomSource.create(), 1, 240) == 1) {
			if (entity instanceof Player _player)
				_player.giveExperienceLevels(40);
			if (entity instanceof Player _player && !_player.level().isClientSide())
				_player.displayClientMessage(Component.literal("+ 40 XP"), true);
		}
	}
}