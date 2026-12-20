package minerp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import minerp.init.MinerpModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

final class PackRenderer implements ICurioRenderer {
	static void register() {
		CuriosRendererRegistry.register(MinerpModItems.SMALL_BACKPACK.get(), PackRenderer::new);
		CuriosRendererRegistry.register(MinerpModItems.COURIER_BAG.get(), PackRenderer::new);
	}

	@Override
	public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext context,
			PoseStack pose, RenderLayerParent<T, M> parent, MultiBufferSource buffer, int light,
			float swing, float amount, float partial, float age, float yaw, float pitch) {
		if (!(parent.getModel() instanceof HumanoidModel<?> model)) return;
		pose.pushPose();
		model.body.translateAndRotate(pose);
		boolean courier = stack.is(MinerpModItems.COURIER_BAG.get());
		pose.translate(0, 0.39, courier ? 0.52 : 0.30);
		pose.mulPose(Axis.XP.rotationDegrees(180));
		if (!courier) pose.scale(0.9f, 0.9f, 0.9f);
		Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light,
				OverlayTexture.NO_OVERLAY, pose, buffer, context.entity().level(), context.entity().getId());
		pose.popPose();
	}
}
