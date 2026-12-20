/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.minecraft.client.renderer.entity.ThrownItemRenderer;

@EventBusSubscriber(Dist.CLIENT)
public class MinerpModEntityRenderers {
	@SubscribeEvent
	public static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(MinerpModBlockEntities.SHOP_SHELF.get(), minerp.client.ShopShelfRenderer::new);
		event.registerEntityRenderer(MinerpModEntities.DIA_PEARL_PROJECTILE.get(), ThrownItemRenderer::new);
		event.registerEntityRenderer(MinerpModEntities.MEGA_PEARL_PROJECTILE.get(), ThrownItemRenderer::new);
	}
}