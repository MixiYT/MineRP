package minerp.data;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.StructureTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

import minerp.network.MinerpModVariables;

import java.util.List;

public final class NetworkPingHelper {
	private static final double MAX_BONUS_DIST = 96.0;

	private NetworkPingHelper() {
	}

	public static int computePingMs(ServerPlayer player) {
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		var rng = player.serverLevel().random;

		int basePing;
		if (!vars.VpnEnabled) {
			// Without VPN: small, almost unnoticeable (20-55 ms)
			basePing = 20 + rng.nextInt(36);
		} else if (vars.VpnTier >= 2) {
			// Paid Pro VPN: between no VPN and Free VPN (85-145 ms)
			basePing = 85 + rng.nextInt(61);
		} else {
			// Free VPN: noticeable (200-305 ms)
			basePing = 200 + rng.nextInt(106);
		}

		double proximity = computeStructureProximity(player);
		// Closer to populated structures -> up to 55% lower ping
		double factor = 1.0 - 0.55 * proximity;
		return Math.max(8, (int) Math.round(basePing * factor));
	}

	private static double computeStructureProximity(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		double minDist = MAX_BONUS_DIST;

		AABB box = player.getBoundingBox().inflate(MAX_BONUS_DIST);
		List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e instanceof Villager || e instanceof AbstractIllager || e instanceof WanderingTrader || e instanceof Witch || e instanceof IronGolem);
		for (LivingEntity e : entities) {
			double d = e.distanceTo(player);
			if (d < minDist) {
				minDist = d;
			}
		}

		if (minDist > 16.0) {
			BlockPos villagePos = level.findNearestMapStructure(StructureTags.VILLAGE, player.blockPosition(), 6, false);
			if (villagePos != null) {
				double dx = villagePos.getX() - player.getX();
				double dz = villagePos.getZ() - player.getZ();
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < minDist) {
					minDist = d;
				}
			}
		}

		if (minDist >= MAX_BONUS_DIST)
			return 0.0;
		if (minDist <= 8.0)
			return 1.0;
		return 1.0 - ((minDist - 8.0) / (MAX_BONUS_DIST - 8.0));
	}
}
