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
import minerp.AtmHelper;
import minerp.MinerpMod;

@EventBusSubscriber
public record LayBankButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<LayBankButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "lay_bank_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LayBankButtonMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, LayBankButtonMessage message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, (RegistryFriendlyByteBuf buffer) -> new LayBankButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<LayBankButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final LayBankButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		if ((buttonID != 8) && (!(entity instanceof net.minecraft.server.level.ServerPlayer serverUser) || !minerp.data.AppAccess.require(serverUser))) return;
		Level world = entity.level();
		// security measure to prevent arbitrary chunk generation
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		if (buttonID == 0) {

			Lrpribav10Procedure.execute(entity);
		}
		if (buttonID == 1) {

			Lrpribav100Procedure.execute(entity);
		}
		if (buttonID == 2) {

			Lrpribav50Procedure.execute(entity);
		}
		if (buttonID == 3) {

			Lrpribav500Procedure.execute(entity);
		}
		if (buttonID == 4) {

			Lrotnat10Procedure.execute(entity);
		}
		if (buttonID == 5) {

			Lrotnat50Procedure.execute(entity);
		}
		if (buttonID == 6) {

			Lrotnat100Procedure.execute(entity);
		}
		if (buttonID == 7) {

			Lrotnat500Procedure.execute(entity);
		}
		if (buttonID == 8) {

			TelefoniProcedure.execute(world, x, y, z, entity);
		}
		if (buttonID == 9) {
			AtmHelper.depositAll(entity);
		}
		if (buttonID == 10 && entity.containerMenu instanceof MinerpModMenus.MenuAccessor menu) {
			long amount = AtmHelper.parsePositiveAmount(menu.getMenuState().get("0:amount_input"));
			AtmHelper.depositAmount(entity, amount);
		}
		if (buttonID == 11 && entity.containerMenu instanceof MinerpModMenus.MenuAccessor menu) {
			long amount = AtmHelper.parsePositiveAmount(menu.getMenuState().get("0:amount_input"));
			AtmHelper.withdrawAmount(entity, amount);
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(LayBankButtonMessage.TYPE, LayBankButtonMessage.STREAM_CODEC, LayBankButtonMessage::handleData);
	}
}