package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.server.level.ServerPlayer;
import minerp.world.inventory.TrashMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;


import minerp.procedures.DestroyProcedure;

import minerp.MinerpMod;

@EventBusSubscriber
public record TrashButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<TrashButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "trash_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TrashButtonMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, TrashButtonMessage message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, (RegistryFriendlyByteBuf buffer) -> new TrashButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<TrashButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final TrashButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		if(!(entity instanceof ServerPlayer p) || !(p.containerMenu instanceof TrashMenu menu)
				|| menu.x!=x || menu.y!=y || menu.z!=z || !menu.validBin(p)) return;
		if(buttonID==0) DestroyProcedure.execute(p);
		else if(buttonID==1) menu.beginSearch(p);
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(TrashButtonMessage.TYPE, TrashButtonMessage.STREAM_CODEC, TrashButtonMessage::handleData);
	}
}