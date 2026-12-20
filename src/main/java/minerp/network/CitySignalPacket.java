package minerp.network;

import minerp.MinerpMod;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber
public record CitySignalPacket(int strength) implements CustomPacketPayload {
	private static final Type<CitySignalPacket> TYPE=new Type<>(ResourceLocation.parse("minerp:city_signal"));
	public static int bars=4;
	public static boolean jammed;

	@Override public Type<CitySignalPacket> type() { return TYPE; }

	@SubscribeEvent
	public static void register(RegisterPayloadHandlersEvent event) {
		event.registrar(MinerpMod.MODID).playToClient(TYPE,
				StreamCodec.of((buf,msg)->buf.writeByte(msg.strength()),buf->new CitySignalPacket(buf.readByte())),
				(msg,ctx)->{
					jammed=msg.strength()<0;
					bars=Math.max(0,msg.strength());
				});
	}
}
