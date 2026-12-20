package minerp.procedures;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;

import minerp.init.MinerpModMenus;
import minerp.init.MinerpModItems;

public class WaterputProcedure {
	public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
		if (!(entity instanceof Player player) || !(player.containerMenu instanceof MinerpModMenus.MenuAccessor menu))
			return;

		ItemStack paymentStack = menu.getSlots().get(3).getItem();
		if (paymentStack.isEmpty())
			return;

		if (paymentStack.is(MinerpModItems.LR_10.get())) {
			tryDispense(world, x, y, z, player, menu, MinerpModItems.BOTTLE_WATER.get());
		} else if (paymentStack.is(MinerpModItems.LR_50.get())) {
			tryDispense(world, x, y, z, player, menu, MinerpModItems.CHIPS.get());
		} else if (paymentStack.is(MinerpModItems.LR_100.get())) {
			tryDispense(world, x, y, z, player, menu, MinerpModItems.MOTOCOLA.get());
		}
	}

	private static void tryDispense(LevelAccessor world, double x, double y, double z, Player player, MinerpModMenus.MenuAccessor menu, Item product) {
		ItemStack out = menu.getSlots().get(0).getItem();
		if (out.isEmpty()) {
			menu.getSlots().get(0).set(new ItemStack(product, 1));
		} else if (out.is(product) && out.getCount() < out.getMaxStackSize()) {
			out.grow(1);
			menu.getSlots().get(0).set(out);
		} else {
			return;
		}
		menu.getSlots().get(3).remove(1);
		player.containerMenu.broadcastChanges();

		if (world instanceof Level level) {
			String soundId = Math.random() > 0.5 ? "minerp:cash_machine_sound_1" : "minerp:cash_machine_sound_2";
			var sound = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(soundId));
			if (!level.isClientSide()) {
				level.playSound(null, BlockPos.containing(x, y, z), sound, SoundSource.BLOCKS, 1, 1);
			} else {
				level.playLocalSound(x, y, z, sound, SoundSource.BLOCKS, 1, 1, false);
			}
		}
	}
}
