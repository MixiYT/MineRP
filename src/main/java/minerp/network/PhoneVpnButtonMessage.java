package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.SectionPos;

import minerp.procedures.TelefoniProcedure;
import minerp.AtmHelper;
import minerp.MinerpMod;

@EventBusSubscriber
public record PhoneVpnButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<PhoneVpnButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "phone_vpn_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PhoneVpnButtonMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, buffer -> new PhoneVpnButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<PhoneVpnButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final PhoneVpnButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		if ((buttonID == 1 || buttonID == 2) && (!(entity instanceof net.minecraft.server.level.ServerPlayer serverUser) || !minerp.data.AppAccess.require(serverUser))) return;
		Level world = entity.level();
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		if (buttonID == 0) {
			TelefoniProcedure.execute(world, x, y, z, entity);
		} else if (entity instanceof ServerPlayer sp) {
			switch (buttonID) {
				case 1 -> AtmHelper.activateFreeVpn(sp);
				case 2 -> AtmHelper.activateOrBuyPaidVpn(sp);
				case 4 -> minerp.data.ServerRacks.rent(sp);
				case 3 -> AtmHelper.disableVpn(sp);
			}
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(PhoneVpnButtonMessage.TYPE, PhoneVpnButtonMessage.STREAM_CODEC, PhoneVpnButtonMessage::handleData);
	}
}
