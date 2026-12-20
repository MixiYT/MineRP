package minerp.client;

import minerp.network.OpenAccessory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(Dist.CLIENT)
public final class AccessoryKeys {
	private static final KeyMapping PACK = new KeyMapping("key.minerp.pack", GLFW.GLFW_KEY_B, "key.categories.inventory");
	private static final KeyMapping WALLET = new KeyMapping("key.minerp.wallet", GLFW.GLFW_KEY_K, "key.categories.inventory");

	@SubscribeEvent
	public static void register(RegisterKeyMappingsEvent event) {
		if (ModList.get().isLoaded("curios")) {
			event.register(PACK);
			event.register(WALLET);
		}
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		if (ModList.get().isLoaded("curios"))
			event.enqueueWork(() -> PackRenderer.register());
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.screen != null) return;
		if (PACK.consumeClick()) PacketDistributor.sendToServer(new OpenAccessory(false));
		if (WALLET.consumeClick()) PacketDistributor.sendToServer(new OpenAccessory(true));
	}
}
