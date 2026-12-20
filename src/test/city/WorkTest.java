package minerp.data;

import minerp.network.MinerpModVariables;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class WorkTest {
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("JOBS PASS "+name);
	}
	static void run(ServerPlayer p) {
		var db=CitizenRegistry.get(p.server);
		var other=FakePlayerFactory.getMinecraft(p.serverLevel());
		db.issue(p.getUUID(),"Dev","Test Admin","2000-01-01");
		db.issue(other.getUUID(),"Employee","Test Worker","2000-01-01");
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		var w=other.getData(MinerpModVariables.PLAYER_VARIABLES);
		v.LRub=500;
		w.LRub=0;
		MineJobs.execute(p,db,new String[]{"join"});
		db.roles.putString(p.getStringUUID(),"fsb");
		check(!Professions.allowed(db,p.getStringUUID(),"seller"),"occupation cap");
		db.roles.remove(p.getStringUUID());
		check(Professions.allowed(db,p.getStringUUID(),"seller"),"two occupations");
		p.getInventory().setItem(0,new ItemStack(Items.DIAMOND));
		var post=new String[]{"post","free","0","0","2","200"};
		MineJobs.execute(p,db,post);
		check(v.LRub==300,"reserved");
		String id=Long.toString(db.root.getLong("workSerial"));
		MineJobs.execute(p,db,new String[]{"cancel","mine","0",id});
		check(v.LRub==500,"refund");
		MineJobs.execute(p,db,post);
		id=Long.toString(db.root.getLong("workSerial"));
		MineJobs.execute(other,db,new String[]{"take","free","0",id});
		try {
			MineJobs.execute(p,db,new String[]{"cancel","mine","0",id});
			throw new AssertionError("cancel accepted job");
		} catch(IllegalArgumentException expected) { check(v.LRub==300,"accepted job protected"); }
		other.getInventory().setItem(0,new ItemStack(Items.DIAMOND,2));
		MineJobs.execute(other,db,new String[]{"finish","mine","0",id});
		check(w.LRub==200 && other.getInventory().getItem(0).isEmpty(),"item handoff and payout");
		MineJobs.execute(p,db,new String[]{"collect","mine","0",id});
		MineJobs.execute(p,db,new String[]{"collect","mine","0",id});
		check(p.getInventory().getItem(0).getCount()==3 && w.LRub==200,"single collection");
	}
}
