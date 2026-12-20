package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.MenuProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.SectionPos;
import net.minecraft.core.BlockPos;

import minerp.world.inventory.PhoneVpnMenu;
import minerp.world.inventory.PhoneTgramMenu;
import minerp.world.inventory.LayZoneMenu;
import minerp.procedures.ZonSelectProcedure;
import minerp.procedures.LdonwlProcedure;
import minerp.procedures.LayMarketProcedure;
import minerp.procedures.BanksProcedure;
import minerp.MinerpMod;

import io.netty.buffer.Unpooled;

@EventBusSubscriber
public record TelefonButtonMessage(int buttonID, int x, int y, int z) implements CustomPacketPayload {
	public static final Type<TelefonButtonMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "telefon_buttons"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TelefonButtonMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, TelefonButtonMessage message) -> {
		buffer.writeInt(message.buttonID);
		buffer.writeInt(message.x);
		buffer.writeInt(message.y);
		buffer.writeInt(message.z);
	}, (RegistryFriendlyByteBuf buffer) -> new TelefonButtonMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

	@Override
	public Type<TelefonButtonMessage> type() {
		return TYPE;
	}

	public static void handleData(final TelefonButtonMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> handleButtonAction(context.player(), message.buttonID, message.x, message.y, message.z)).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void handleButtonAction(Player entity, int buttonID, int x, int y, int z) {
		if(minerp.MinerpMod.MILITARY && buttonID!=3) return;
		Level world = entity.level();
		if (!world.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)))
			return;
		MinerpModVariables.PlayerVariables vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (buttonID == 0) {
			LayMarketProcedure.execute(world, x, y, z, entity);
		} else if (buttonID == 1 && LdonwlProcedure.execute(entity)) {
			if (vars.VpnEnabled) {
				if (entity instanceof ServerPlayer sp)
					sp.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
				return;
			}
			BanksProcedure.execute(world, x, y, z, entity);
		} else if (buttonID == 2 && ZonSelectProcedure.execute(entity) && entity instanceof ServerPlayer serverPlayer) {
			if (vars.VpnEnabled) {
				serverPlayer.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
				return;
			}
			LaptopSyncMessage.sendToPlayer(serverPlayer);
			BlockPos pos = BlockPos.containing(x, y, z);
			serverPlayer.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.literal("LayZone");
				}

				@Override
				public boolean shouldTriggerClientSideContainerClosingOnOpen() {
					return false;
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
					return new LayZoneMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos));
				}
			}, pos);
		} else if (buttonID == 3 && (vars.BuyVpn || minerp.MinerpMod.MILITARY) && entity instanceof ServerPlayer serverPlayer) {
			BlockPos pos = BlockPos.containing(x, y, z);
			serverPlayer.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.literal("VPN");
				}

				@Override
				public boolean shouldTriggerClientSideContainerClosingOnOpen() {
					return false;
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
					return new PhoneVpnMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos));
				}
			}, pos);
		} else if (buttonID == 4 && vars.BuyTgram && entity instanceof ServerPlayer serverPlayer) {
			LaptopSyncMessage.sendToPlayer(serverPlayer);
			BlockPos pos = BlockPos.containing(x, y, z);
			serverPlayer.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.literal("TGram");
				}

				@Override
				public boolean shouldTriggerClientSideContainerClosingOnOpen() {
					return false;
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
					return new PhoneTgramMenu(id, inventory, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(pos));
				}
			}, pos);
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(TelefonButtonMessage.TYPE, TelefonButtonMessage.STREAM_CODEC, TelefonButtonMessage::handleData);
	}
}
