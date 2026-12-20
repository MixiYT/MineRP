package minerp.data;

import minerp.network.CivicPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

public final class AppAccess {
	private AppAccess() {}

	// Refresh reads only the last snapshot offline. Notes, art and disabling VPN are local.
	static boolean local(int action, boolean vpnEnabled) {
		return action == 2 || action == 12 || action == 22 || action == 0 && vpnEnabled;
	}

	public static boolean allow(ServerPlayer p, int action, boolean vpnEnabled) {
		return local(action,vpnEnabled) || require(p);
	}

	public static boolean require(ServerPlayer p) {
		if (CitySignal.online(p)) return true;
		CivicPacket.show(p,"offline",new CompoundTag());
		return false;
	}
}
