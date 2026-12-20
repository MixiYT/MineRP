package minerp.network;

import io.netty.buffer.Unpooled;
import minerp.MinerpMod;
import minerp.init.MinerpModItems;
import minerp.world.inventory.BackpackMenu;
import minerp.world.inventory.WalletIntMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import top.theillusivec4.curios.api.CuriosApi;

@EventBusSubscriber
public record OpenAccessory(boolean wallet) implements CustomPacketPayload {
	private static final Type<OpenAccessory> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "open_accessory"));
	private static final StreamCodec<RegistryFriendlyByteBuf, OpenAccessory> CODEC =
			StreamCodec.of((buf, msg) -> buf.writeBoolean(msg.wallet), buf -> new OpenAccessory(buf.readBoolean()));

	@Override
	public Type<OpenAccessory> type() {
		return TYPE;
	}

	public static ItemStack resolve(Player player, byte source, boolean wallet) {
		if (source == 0) return player.getMainHandItem();
		if (source == 1) return player.getOffhandItem();
		return ModList.get().isLoaded("curios") ? Equipped.find(player, wallet) : ItemStack.EMPTY;
	}

	private static class Equipped {
		static ItemStack find(Player player, boolean wallet) {
			return CuriosApi.getCuriosInventory(player)
					.flatMap(inv -> inv.findFirstCurio(stack -> wallet ? stack.is(MinerpModItems.WALLET.get()) : stack.getItem() instanceof minerp.item.SmallBackpackItem))
					.map(result -> result.stack()).orElse(ItemStack.EMPTY);
		}
	}

	private void open(ServerPlayer player) {
		if (player.containerMenu != player.inventoryMenu || !player.isAlive()) return;
		ItemStack stack = resolve(player, (byte) 2, wallet);
		if (stack.isEmpty()) {
			player.displayClientMessage(net.minecraft.network.chat.Component.translatable(wallet ? "key.minerp.no_wallet" : "key.minerp.no_pack"), true);
			return;
		}
		var pos = player.blockPosition();
		player.openMenu(new SimpleMenuProvider((id, inv, owner) -> {
			FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
			try {
				data.writeBlockPos(pos);
				data.writeByte(2);
				return wallet ? new WalletIntMenu(id, inv, data) : new BackpackMenu(id, inv, data, stack.is(MinerpModItems.COURIER_BAG.get()));
			} finally {
				data.release();
			}
		}, stack.getHoverName()), buf -> {
			buf.writeBlockPos(pos);
			buf.writeByte(2);
		});
	}

	@SubscribeEvent
	public static void register(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(TYPE, CODEC, (msg, ctx) -> {
			if (ctx.player() instanceof ServerPlayer player)
				ctx.enqueueWork(() -> msg.open(player));
		});
	}
}
