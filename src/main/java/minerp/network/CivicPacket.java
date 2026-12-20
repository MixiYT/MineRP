package minerp.network;

import minerp.MinerpMod;
import minerp.data.CivicService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.network.codec.StreamCodec;

@EventBusSubscriber
public record CivicPacket(CompoundTag data) implements CustomPacketPayload {
	public static final Type<CivicPacket> TYPE = new Type<>(ResourceLocation.parse("minerp:civic"));
	@Override public Type<CivicPacket> type() { return TYPE; }

	public record Request(String text) implements CustomPacketPayload {
		static final Type<Request> TYPE = new Type<>(ResourceLocation.parse("minerp:civic_action"));
		@Override public Type<Request> type() { return TYPE; }
	}

	@SubscribeEvent
	public static void register(RegisterPayloadHandlersEvent event) {
		var registrar = event.registrar(MinerpMod.MODID);
		registrar.playToServer(Request.TYPE, StreamCodec.of((buf, msg) -> buf.writeUtf(msg.text(), 384),
				buf -> new Request(buf.readUtf(384))), (msg, ctx) -> {
			if (ctx.player() instanceof ServerPlayer player) {
				if(MinerpMod.MILITARY && !msg.text().startsWith("rack:")) return;
				if (msg.text().startsWith("jobs:")) { minerp.data.MineJobs.handle(player,msg.text().substring(5)); return; }
				if (msg.text().startsWith("medical:")) { minerp.data.Medical.handle(player,msg.text().substring(8)); return; }
				if (msg.text().startsWith("install:")) { minerp.data.AppLibrary.install(player,msg.text().substring(8)); return; }
				if (msg.text().startsWith("shop:")) { minerp.data.ShopData.handle(player,msg.text().substring(5)); return; }
				if (msg.text().startsWith("rack:")) { minerp.data.ServerRacks.handle(player,msg.text().substring(5)); return; }
				if (msg.text().startsWith("home:")) { minerp.data.Homes.handle(player,msg.text().substring(5)); return; }
				if (msg.text().startsWith("delivery:")) minerp.data.Delivery.handle(player, msg.text().substring(9));
				else CivicService.handle(player, msg.text());
			}
		});
		registrar.playToClient(TYPE, StreamCodec.of((buf, msg) -> buf.writeNbt(msg.data()),
				buf -> new CivicPacket(buf.readNbt())), (msg, ctx) -> minerp.client.gui.CivicScreen.receive(msg.data()));
	}

	public static void show(ServerPlayer player, String page, CompoundTag data) {
		data.putString("page", page);
		PacketDistributor.sendToPlayer(player, new CivicPacket(data));
	}
}
