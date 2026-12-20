package minerp.item;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;

import minerp.init.MinerpModItems;
import minerp.world.inventory.BackpackMenu;

import minerp.procedures.SmallBackpackTapProcedure;

import io.netty.buffer.Unpooled;

public class SmallBackpackItem extends Item {
	public SmallBackpackItem() {
		super(new Item.Properties().stacksTo(1));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level world, Player entity, InteractionHand hand) {
		ItemStack bag = entity.getItemInHand(hand);
		if (entity instanceof ServerPlayer serverPlayer) {
			serverPlayer.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return bag.getHoverName();
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
					FriendlyByteBuf packetBuffer = new FriendlyByteBuf(Unpooled.buffer());
					try {
						packetBuffer.writeBlockPos(entity.blockPosition());
						packetBuffer.writeByte(hand == InteractionHand.MAIN_HAND ? 0 : 1);
						return new BackpackMenu(id, inventory, packetBuffer, bag.is(MinerpModItems.COURIER_BAG.get()));
					} finally {
						packetBuffer.release();
					}
				}
			}, buf -> {
				buf.writeBlockPos(entity.blockPosition());
				buf.writeByte(hand == InteractionHand.MAIN_HAND ? 0 : 1);
			});
		}
		SmallBackpackTapProcedure.execute(world, entity.getX(), entity.getY(), entity.getZ());
		return InteractionResultHolder.sidedSuccess(bag, world.isClientSide());
	}
}