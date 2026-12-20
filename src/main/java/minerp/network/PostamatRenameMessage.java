package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.BlockPos;

import minerp.data.MinerpNetworkData;
import minerp.MinerpMod;

@EventBusSubscriber
public record PostamatRenameMessage(BlockPos pos, String name) implements CustomPacketPayload {
	public static final Type<PostamatRenameMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "postamat_rename"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PostamatRenameMessage> STREAM_CODEC = StreamCodec.of(
			(buf, msg) -> {
				buf.writeBlockPos(msg.pos);
				buf.writeUtf(msg.name);
			},
			buf -> new PostamatRenameMessage(buf.readBlockPos(), buf.readUtf())
	);

	@Override
	public Type<PostamatRenameMessage> type() {
		return TYPE;
	}

	public static void handleData(final PostamatRenameMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> {
				if (context.player() instanceof ServerPlayer sp) {
					MinerpNetworkData.get(sp.server).renameCluster(sp.level(), message.pos, message.name);
					sp.displayClientMessage(Component.translatable("gui.minerp.postamat.renamed", message.name), true);
				}
			}).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(PostamatRenameMessage.TYPE, PostamatRenameMessage.STREAM_CODEC, PostamatRenameMessage::handleData);
	}
}
