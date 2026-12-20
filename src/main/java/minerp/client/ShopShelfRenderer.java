package minerp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import minerp.block.ShopBlock;
import minerp.block.entity.ShopShelfEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;

public final class ShopShelfRenderer implements BlockEntityRenderer<ShopShelfEntity> {
	private final ItemRenderer renderer;

	public ShopShelfRenderer(BlockEntityRendererProvider.Context context) {
		renderer = context.getItemRenderer();
	}

	@Override public void render(ShopShelfEntity shelf, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		if (shelf.sample().isEmpty()) return;
		pose.pushPose();
		pose.translate(.5, .54, .5);
		pose.mulPose(Axis.YP.rotationDegrees(-shelf.getBlockState().getValue(ShopBlock.FACING).toYRot()));
		pose.translate(0, 0, .13);
		pose.scale(.64f, .64f, .64f);
		renderer.renderStatic(shelf.sample(), ItemDisplayContext.GUI, light, overlay, pose, buffers, shelf.getLevel(), 0);
		pose.popPose();
	}
}
