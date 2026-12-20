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

import minerp.procedures.TelefoniProcedure;
import minerp.procedures.LaybankdonwloadProcedure;
import minerp.procedures.BuyZonProcedure;
import minerp.network.MinerpModVariables;

import minerp.MinerpMod;

@EventBusSubscriber
public record BankButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<BankButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "laymarket_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BankButtonMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, BankButtonMessage message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, (RegistryFriendlyByteBuf buffer) -> new BankButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<BankButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final BankButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		if ((buttonID != 2) && (!(entity instanceof net.minecraft.server.level.ServerPlayer serverUser) || !minerp.data.AppAccess.require(serverUser))) return;
		Level world = entity.level();
		// security measure to prevent arbitrary chunk generation
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		if (buttonID == 0) {

			LaybankdonwloadProcedure.execute(world, x, y, z, entity);
		}
		if (buttonID == 1) {

			BuyZonProcedure.execute(world, x, y, z, entity);
		}
		if (buttonID == 2) {

			TelefoniProcedure.execute(world, x, y, z, entity);
		}
		if (buttonID == 3) {
			MinerpModVariables.PlayerVariables vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
			vars.BuyVpn = true;
			vars.markSyncDirty();
			TelefoniProcedure.execute(world, x, y, z, entity);
		}
		if (buttonID == 4) {
			MinerpModVariables.PlayerVariables vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
			vars.BuyTgram = true;
			vars.markSyncDirty();
			TelefoniProcedure.execute(world, x, y, z, entity);
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(BankButtonMessage.TYPE, BankButtonMessage.STREAM_CODEC, BankButtonMessage::handleData);
	}
}