package minerp.data;

import minerp.network.MinerpModVariables.PlayerVariables;

public class AppTest {
	public static void main(String[] args) {
		for(int action:new int[]{1,3,4,5,6,7,8,9,10,11,13,14,15,16,17,18,19,20,21})
			assert !AppAccess.local(action,true) : "network operation "+action;
		assert AppAccess.local(12,false) && AppAccess.local(22,false);
		assert AppAccess.local(0,true) && !AppAccess.local(0,false);
		var v=new PlayerVariables();
		v.BuyTgram=true;
		if(minerp.MinerpMod.MILITARY) {
			v.installedApps=-1;
			v.BuyBank=v.BuyZon=true;
			for(int id=0;id<AppLibrary.END;id++) {
				assert AppLibrary.has(v,id)==(id==2 || id==4 || id==15 || id==21);
				assert !AppLibrary.grant(v,id,AppLibrary.mobile(id));
				assert !AppLibrary.uninstall(v,id,AppLibrary.mobile(id));
			}
			System.out.println("Military app restrictions passed");
			return;
		}
		assert AppLibrary.has(v,22) && !AppLibrary.has(v,1);
		assert !AppLibrary.grant(v,20,true);
		v.LRub=500;
		assert !AppLibrary.grant(v,20,false);
		assert AppLibrary.grant(v,20,true);
		assert !AppLibrary.grant(v,20,true) && v.LRub==250;
		assert !AppLibrary.grant(v,28,true) && !AppLibrary.grant(v,-1,false);
		assert !AppLibrary.has(v,AppLibrary.JOBS);
		assert AppLibrary.grant(v,AppLibrary.JOBS,false);
		assert !AppLibrary.grant(v,AppLibrary.JOBS,true);
		assert AppLibrary.grant(v,18,false) && !AppLibrary.has(v,27);
		var loaded=new PlayerVariables();
		loaded.deserializeNBT(null,v.serializeNBT(null));
		assert AppLibrary.has(loaded,AppLibrary.JOBS);
		assert AppLibrary.uninstall(loaded,AppLibrary.JOBS,false);
		assert !AppLibrary.has(loaded,AppLibrary.JOBS);
		assert AppLibrary.duration(20,300)>AppLibrary.duration(20,20);
		assert !AppLibrary.uninstall(loaded,20,false);
		assert AppLibrary.uninstall(loaded,20,true) && !AppLibrary.has(loaded,20);
		assert AppLibrary.grant(loaded,20,true) && loaded.LRub==250;
		assert AppLibrary.uninstall(loaded,18,false) && !AppLibrary.has(loaded,18);
		assert AppLibrary.grant(loaded,18,false);
		assert AppLibrary.has(loaded,18) && AppLibrary.has(loaded,22) && AppLibrary.has(loaded,20);
	}
}
