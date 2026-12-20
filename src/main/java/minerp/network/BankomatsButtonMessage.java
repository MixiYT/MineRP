package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.SectionPos;

import minerp.procedures.*;

import minerp.init.MinerpModMenus;

import minerp.MinerpMod;
import minerp.world.inventory.BankomatsMenu;
import minerp.AtmHelper;

@EventBusSubscriber
public record BankomatsButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<BankomatsButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "bankomats_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BankomatsButtonMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, BankomatsButtonMessage message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, (RegistryFriendlyByteBuf buffer) -> new BankomatsButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<BankomatsButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final BankomatsButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		if (entity.level().isClientSide() || !(entity.containerMenu instanceof BankomatsMenu atm)
				|| atm.x != x || atm.y != y || atm.z != z || !atm.stillValid(entity))
			return;
		Level world = entity.level();
		// security measure to prevent arbitrary chunk generation
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		if (buttonID == 0) {

			Lrpribav10Procedure.execute(entity);
		}
		if (buttonID == 1) {

			Lrpribav50Procedure.execute(entity);
		}
		if (buttonID == 2) {

			Lrpribav100Procedure.execute(entity);
		}
		if (buttonID == 3) {

			Lrpribav500Procedure.execute(entity);
		}
		if (buttonID == 4) {

			Lrpribav1000Procedure.execute(entity);
		}
		if (buttonID == 5) {

			Lrpribav2000Procedure.execute(entity);
		}
		if (buttonID == 6) {

			Lrpribav5000Procedure.execute(entity);
		}
		if (buttonID == 7) {

			Lrpribav10000Procedure.execute(entity);
		}
		if (buttonID == 8) {

			Lrotnat10000Procedure.execute(entity);
		}
		if (buttonID == 9) {

			Lrotnat5000Procedure.execute(entity);
		}
		if (buttonID == 10) {

			Lrotnat2000Procedure.execute(entity);
		}
		if (buttonID == 11) {

			Lrotnat1000Procedure.execute(entity);
		}
		if (buttonID == 12) {

			Lrotnat500Procedure.execute(entity);
		}
		if (buttonID == 13) {

			Lrotnat100Procedure.execute(entity);
		}
		if (buttonID == 14) {

			Lrotnat50Procedure.execute(entity);
		}
		if (buttonID == 15) {

			Lrotnat10Procedure.execute(entity);
		}
		if (buttonID == 16) {
			AtmHelper.depositAll(entity);
		}
		if (buttonID == 17 && entity.containerMenu instanceof MinerpModMenus.MenuAccessor menu) {
			long amount = AtmHelper.parsePositiveAmount(menu.getMenuState().get("0:amount_input"));
			AtmHelper.depositAmount(entity, amount);
		}
		if (buttonID == 18 && entity.containerMenu instanceof MinerpModMenus.MenuAccessor menu) {
			long amount = AtmHelper.parsePositiveAmount(menu.getMenuState().get("0:amount_input"));
			AtmHelper.withdrawAmount(entity, amount);
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(BankomatsButtonMessage.TYPE, BankomatsButtonMessage.STREAM_CODEC, BankomatsButtonMessage::handleData);
	}
}