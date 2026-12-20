package minerp.network;

import minerp.data.MinerpNetworkData;
import net.minecraft.server.level.ServerPlayer;

public final class OfflineTest {
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("OFFLINE PASS "+name);
	}

	public static void verify(ServerPlayer p, boolean online) {
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		var data=MinerpNetworkData.get(p.server);
		var target=data.registerCluster(p.serverLevel(),p.blockPosition());
		var chat=data.getChannelsForPlayer(p.getScoreboardName()).stream().filter(c->c.id.equals("global")).findFirst().orElseThrow();
		int messages=chat.messages.size();
		vars.LRub=500;
		LaptopActionMessage.handleAction(p,12,"Saved locally");
		check(vars.NotesText.equals("Saved locally"),"notes");
		LaptopActionMessage.handleAction(p,1,"global|Signal test");
		check(chat.messages.size()==messages+(online?1:0),"chat online="+online);
		LaptopActionMessage.placeLayZonOrder(p,0,2,target.key);
		check(vars.LRub==(online?490:500) && data.getPendingOrders(p.getUUID()).size()==(online?1:0),"purchase online="+online);
	}
}
