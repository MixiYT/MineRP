/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import minerp.client.particle.ShineParticle;

@EventBusSubscriber(Dist.CLIENT)
public class MinerpModParticles {
	@SubscribeEvent
	public static void registerParticles(RegisterParticleProvidersEvent event) {
		event.registerSpriteSet(MinerpModParticleTypes.SHINE.get(), ShineParticle::provider);
	}
}