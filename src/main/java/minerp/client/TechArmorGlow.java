package minerp.client;

import minerp.MinerpMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

@EventBusSubscriber(modid = MinerpMod.MODID, value = Dist.CLIENT)
public final class TechArmorGlow {
    private TechArmorGlow() {}

    @SubscribeEvent
    public static void render(RenderPlayerEvent.Post event) {
        var player = event.getEntity();
        if (player.isInvisible()) return;
        var parent = event.getRenderer().getModel();
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String path = id.getPath();
            if (!id.getNamespace().equals(MinerpMod.MODID)) continue;
            String set = path.startsWith("tech_pulse_") ? "tech_pulse" : path.startsWith("tech_bastion_") ? "tech_bastion" : null;
            if (set == null) continue;
            HumanoidModel<?> model = IClientItemExtensions.of(stack).getHumanoidArmorModel(player, stack, slot, parent);
            parent.copyPropertiesTo((HumanoidModel) model);
            model.setAllVisible(false);
            switch (slot) {
                case HEAD -> model.head.visible = true;
                case CHEST -> { model.body.visible = true; model.leftArm.visible = true; model.rightArm.visible = true; }
                case LEGS -> { model.body.visible = true; model.leftLeg.visible = true; model.rightLeg.visible = true; }
                case FEET -> { model.leftLeg.visible = true; model.rightLeg.visible = true; }
                default -> {}
            }
            var texture = ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "textures/models/armor/" + set + "_glow_layer_" + (slot == EquipmentSlot.LEGS ? "2" : "1") + ".png");
            var buffer = event.getMultiBufferSource().getBuffer(RenderType.eyes(texture));
            model.renderToBuffer(event.getPoseStack(), buffer, 15728880, OverlayTexture.NO_OVERLAY);
        }
    }
}
