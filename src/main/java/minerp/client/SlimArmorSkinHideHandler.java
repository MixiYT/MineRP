package minerp.client;

import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.model.PlayerModel;

import minerp.MinerpMod;

@EventBusSubscriber(Dist.CLIENT)
public final class SlimArmorSkinHideHandler {
	private SlimArmorSkinHideHandler() {
	}

	private static boolean isMinerpArmor(ItemStack stack) {
		if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem))
			return false;
		return MinerpMod.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
	}

	@SubscribeEvent
	public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
		Player player = event.getEntity();
		PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
		if (isMinerpArmor(player.getItemBySlot(EquipmentSlot.CHEST))) {
			model.jacket.visible = false;
		}
		if (isMinerpArmor(player.getItemBySlot(EquipmentSlot.LEGS))) {
			model.leftPants.visible = false;
			model.rightPants.visible = false;
		}
	}
}
