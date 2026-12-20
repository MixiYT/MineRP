package minerp.item;

import minerp.data.CivicService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class PassportItem extends Item {
	public PassportItem() { super(new Properties().stacksTo(1)); }

	@Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		var book = player.getItemInHand(hand);
		if (player instanceof ServerPlayer owner) CivicService.present(owner, owner, book);
		return InteractionResultHolder.sidedSuccess(book, level.isClientSide());
	}

	@Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof Player)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer owner && target instanceof ServerPlayer viewer)
			CivicService.present(owner, viewer, stack);
		return InteractionResult.sidedSuccess(player.level().isClientSide());
	}
}
