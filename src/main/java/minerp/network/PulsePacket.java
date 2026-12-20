package minerp.network;

import minerp.MinerpMod;
import minerp.data.PulseGame;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber
public record PulsePacket(long id,int round,int zone,long start,String message) implements CustomPacketPayload {
	public static final Type<PulsePacket> TYPE=new Type<>(ResourceLocation.parse("minerp:pulse"));
	@Override public Type<PulsePacket> type() { return TYPE; }

	public record Press(long id,int round) implements CustomPacketPayload {
		static final Type<Press> TYPE=new Type<>(ResourceLocation.parse("minerp:pulse_press"));
		@Override public Type<Press> type() { return TYPE; }
	}

	@SubscribeEvent
	public static void register(RegisterPayloadHandlersEvent event) {
		var registrar=event.registrar(MinerpMod.MODID);
		registrar.playToServer(Press.TYPE,StreamCodec.of((buf,msg)->{
			buf.writeLong(msg.id());
			buf.writeInt(msg.round());
		},buf->new Press(buf.readLong(),buf.readInt())),(msg,ctx)->{
			if(ctx.player() instanceof ServerPlayer player) PulseGame.press(player,msg);
		});
		registrar.playToClient(TYPE,StreamCodec.of((buf,msg)->{
			buf.writeLong(msg.id());
			buf.writeInt(msg.round());
			buf.writeInt(msg.zone());
			buf.writeLong(msg.start());
			buf.writeUtf(msg.message(),160);
		},buf->new PulsePacket(buf.readLong(),buf.readInt(),buf.readInt(),buf.readLong(),buf.readUtf(160))),
				(msg,ctx)->minerp.client.gui.PulseScreen.receive(msg));
	}
}
