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

import minerp.MinerpMod;

@EventBusSubscriber
public record XolodilnikButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<XolodilnikButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "xolodilnik_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, XolodilnikButtonMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, XolodilnikButtonMessage message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, (RegistryFriendlyByteBuf buffer) -> new XolodilnikButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<XolodilnikButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final XolodilnikButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		Level world = entity.level();
		// security measure to prevent arbitrary chunk generation
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		if (buttonID == 0) {

			Buy2Procedure.execute(entity);
		}
		if (buttonID == 1) {

			Buy1Procedure.execute(entity);
		}
		if (buttonID == 2) {

			Buy3Procedure.execute(entity);
		}
		if (buttonID == 3) {

			Buy4Procedure.execute(entity);
		}
		if (buttonID == 4) {

			PayCardProcedure.execute(entity);
		}
		if (buttonID == 5) {

			PayCashProcedure.execute(entity);
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(XolodilnikButtonMessage.TYPE, XolodilnikButtonMessage.STREAM_CODEC, XolodilnikButtonMessage::handleData);
	}
}