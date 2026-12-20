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
import minerp.MinerpMod;

@EventBusSubscriber
public record LayZoneButtonMessage(int buttonID, int x, int y, int z, String clusterKey, int speedTier) implements CustomPacketPayload {
	public static final Type<LayZoneButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "lay_zone_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LayZoneButtonMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
		buffer.writeUtf(message.clusterKey);
		buffer.writeInt(message.speedTier);
	}, buffer -> new LayZoneButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readUtf(), buffer.readInt()));

	@Override
	public Type<LayZoneButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final LayZoneButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z, message.clusterKey, message.speedTier)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z, String clusterKey, int speedTier) {
		Level world = entity.level();
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		if (buttonID == 0) {
			TelefoniProcedure.execute(world, x, y, z, entity);
		} else if (buttonID >= 1 && buttonID <= 6 && entity instanceof ServerPlayer sp) {
			LaptopActionMessage.placeLayZonOrder(sp, buttonID - 1, speedTier, clusterKey);
			LaptopSyncMessage.sendToPlayer(sp);
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(LayZoneButtonMessage.TYPE, LayZoneButtonMessage.STREAM_CODEC, LayZoneButtonMessage::handleData);
	}
}
