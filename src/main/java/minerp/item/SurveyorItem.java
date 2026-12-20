package minerp.item;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;

public final class SurveyorItem extends Item {
	public SurveyorItem() { super(new Properties().stacksTo(1)); }

	@Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
		if(player instanceof ServerPlayer p) minerp.data.HomeDoors.survey(p);
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide());
	}
}
