package minerp.data;
import minerp.init.MinerpModBlocks;
import minerp.network.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static minerp.init.MinerpModBlocks.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.io.File;
import minerp.init.MinerpModItems;
import minerp.world.inventory.BackpackMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Run only in an isolated client with -Dminerp.stressTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class StressTest {
	private static boolean started;
	private static boolean done;
	private int frame;
	private static volatile boolean passed;

	

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("minerp.stressTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			mc.options.pauseOnLostFocus=false;
			var settings = new LevelSettings("Stress test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("StressTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if(passed) mc.stop();
	}
	private static int t;
	private static long previous;
	private static final StringBuilder csv=new StringBuilder("tick,phase,work_ns,interval_ns,workload_ns,used_mb\n");
	private static final List<ServerPlayer> actors=new ArrayList<>();
	private static final List<BlockPos> bins=new ArrayList<>();
	private static final List<String> destinations=new ArrayList<>();
	private static final Map<String,Integer> counters=new TreeMap<>();
	private static long workload;
	private static void count(String key) { counters.merge(key,1,Integer::sum); }

	@SubscribeEvent
	public static void run(ServerTickEvent.Pre e) throws Exception {
		var server=e.getServer();
		if(!Boolean.getBoolean("minerp.stressTest") || !server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("StressTest")
				|| server.getPlayerCount()==0 || passed) return;
		long now=System.nanoTime();
		var w=server.overworld();
		var p=server.getPlayerList().getPlayers().getFirst();
		if(t>0) {
			long elapsed=server.getTickTimesNanos()[(server.getTickCount()-1)%100];
			var rt=Runtime.getRuntime();
			csv.append(t).append(',').append(phase(t)).append(',').append(elapsed).append(',').append(now-previous).append(',').append(workload)
				.append(',').append((rt.totalMemory()-rt.freeMemory())/1048576).append('\n');
			if(t%200==0) System.out.println("STRESS "+t+" "+phase(t)+" "+counters);
		}
		previous=now;
		t++;
		if(t>2400) {
			java.nio.file.Files.writeString(java.nio.file.Path.of("ticks.csv"),csv);
			System.out.println("STRESS DONE "+counters);
			passed=true;
			return;
		}
		if(t==1) p.teleportTo(.5,-60,.5);
		if(t>500 && t<=620) setup(p,w,t-501);
		if(t>700) exercise(p,w,t>1900?24:6);
		workload=System.nanoTime()-now;
	}

	private static String phase(int i) {
		if(i<=100) return "warmup";
		if(i<=500) return "baseline";
		if(i<=700) return "construction";
		return i<=1900?"city":"peak";
	}

	private static void setup(ServerPlayer p,ServerLevel w,int n) {
		var db=CitizenRegistry.get(p.server);
		var data=MinerpNetworkData.get(p.server);
		if(n<24) {
			var actor=FakePlayerFactory.get(w,new GameProfile(new UUID(12,n+1),"Worker"+n));
			actors.add(actor);
			actor.setPos(n-12,-60,2);
			actor.getData(MinerpModVariables.PLAYER_VARIABLES).LRub=100000;
			db.issue(actor.getUUID(),"Worker"+n,"Test Worker","2000-01-01");
		}
		if(n==0) {
			db.issue(p.getUUID(),"Dev","Test Citizen","2000-01-01");
			var anchor=new BlockPos(0,-60,8);
			w.setBlockAndUpdate(anchor,LAYZON_WAREHOUSE.get().defaultBlockState());
			for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++) {
				var pos=new BlockPos(i*16+3,-60,j*16+3);
				w.setBlockAndUpdate(pos,POSTAMAT.get().defaultBlockState());
				destinations.add(data.registerCluster(w,pos).key);
			}
			for(int i=0;i<32;i++) {
				var pos=new BlockPos(i-16,-60,5);
				w.setBlockAndUpdate(pos,COPPER_TRASH_CAN.get().defaultBlockState());
				w.getBlockEntity(pos).getPersistentData().putString(CityTrash.AREA,"market");
				bins.add(pos);
			}
			for(int i=0;i<16;i++) {
				var pos=new BlockPos(i-8,-60,-5);
				w.setBlockAndUpdate(pos,FRIDGE.get().defaultBlockState());
				FRIDGE.get().setPlacedBy(w,pos,w.getBlockState(pos),p,new ItemStack(FRIDGE.get()));
				((BaseContainerBlockEntity)w.getBlockEntity(pos)).setItem(0,new ItemStack(Items.BREAD,12));
				w.setBlockAndUpdate(pos.north(),DESKTOP_PC.get().defaultBlockState());
				w.setBlockAndUpdate(pos.north(2),NOTE_BOUK.get().defaultBlockState());
			}
		}
		for(int j=0;j<20;j++) {
			var h=new CompoundTag();
			h.putInt("id",20*n+j+1);
			h.putString("owner",actors.get(j%actors.size()).getStringUUID());
			h.putLong("due",db.now()+20000+n*300);
			h.putInt("rent",100);
			Homes.all(db).add(h);
		}
		var shop=new CompoundTag();
		var shops=db.root.getCompound("shops");
		shops.put("shop"+n,shop);
		db.root.put("shops",shops);
		for(int j=0;j<10;j++) {
			var r=new CompoundTag();
			r.putLong("id",j);
			ShopLedger.hold(shop,r,db.now()-ShopLedger.WINDOW+20000+n*300+j*500,1000,3);
		}
		for(int j=0;j<4;j++) {
			var dest=data.getCluster(destinations.get((n+j)%destinations.size()));
			Delivery.offer(data,data.warehouses.values().iterator().next(),dest,actors.get(n%actors.size()).getUUID(),
					new MinerpNetworkData.PendingOrder(new ItemStack(Items.BREAD),w.getGameTime()+350+n*10,"Fast",dest.key),p.server);
		}
		if(n<64) {
			var pos=new BlockPos((n%8-4)*12,-60,(n/8-4)*12);
			if(pos.getX()==0 && pos.getZ()==0) pos=pos.above(5);
			w.setBlockAndUpdate(pos,POWER_PANEL.get().defaultBlockState());
			w.setBlockAndUpdate(pos.east(4),SOLAR_PANEL.get().defaultBlockState());
			var credit=db.root.getCompound("power/"+w.dimension().location()).getCompound(Long.toString(pos.asLong()));
			credit.putLong("a",pos.offset(-4,-1,-3).asLong());
			credit.putLong("b",pos.offset(4,3,3).asLong());
			PowerGrid.invalidate(db);
			PowerGrid.owner(p,pos);
			PowerGrid.interact(p,pos);
			PowerGrid.interact(p,pos.east(4));
			for(int j=1;j<=4;j++) w.setBlockAndUpdate(pos.west(j),COPPERLAMP.get().defaultBlockState());
			if(n%4==0) w.setBlockAndUpdate(pos.north(2),SIGNAL_TOWER.get().defaultBlockState());
			w.setBlockAndUpdate(pos.south(),BANKOMAT.get().defaultBlockState());
			var rackPos=pos.south(2);
			w.setBlockAndUpdate(rackPos,SERVER_RACK.get().defaultBlockState());
			ServerRacks.place(p,rackPos);
			var rack=db.root.getCompound("rackGrid").getCompound(p.getStringUUID()).getCompound("racks").getCompound(w.dimension().location()+"/"+rackPos.asLong());
			var tiers=new CompoundTag();
			for(int j=0;j<20;j++) tiers.putInt(""+j,2);
			rack.put("tiers",tiers);
			rack.putInt("mode0",1);
			rack.putInt("mode1",2);
			ServerRacks.measure(rack);
		}
	}

	private static void exercise(ServerPlayer p,ServerLevel w,int intensity) {
		var db=CitizenRegistry.get(p.server);
		var data=MinerpNetworkData.get(p.server);
		for(int i=0;i<intensity;i++) {
			var a=actors.get((t+i)%actors.size());
			CitySignal.bars(a);
			count("signal");
			data.pendingView(a.getUUID(),w.registryAccess());
			count("orders");
			Exchange.trade(i%4,1,Exchange.price(i%4,t/1200),t/1200,10000,0);
			count("exchange");
			if(t%20==0) {
				data.addTgramMessage("global",a.getScoreboardName(),"Test "+t);
				count("chat");
				PulseGame.reserve(db,a.getStringUUID(),"bank-"+i);
				if(t%100==0) {
					Medical.injury(a,true);
					Medical.aid(a,true);
					count("medical");
				}
			}
		}
		if(t%20==0) {
			var actor=actors.get(t/20%actors.size());
			actor.getInventory().setItem(0,new ItemStack(Items.PAPER,3));
			MineJobs.execute(actor,db,new String[]{"post","free","0","0","1","50"});
			String id=Long.toString(db.root.getLong("workSerial"));
			var worker=actors.get((t/20+1)%actors.size());
			worker.getInventory().setItem(0,new ItemStack(Items.PAPER));
			MineJobs.execute(worker,db,new String[]{"take","free","0",id});
			MineJobs.execute(worker,db,new String[]{"finish","mine","0",id});
			MineJobs.execute(actor,db,new String[]{"collect","mine","0",id});
			count("contracts");
			var bin=w.getBlockEntity(bins.get(t/20%bins.size()));
			if(CityTrash.isBin(bin)) CityTrash.search(bin,p);
			count("trash");
		}
		if(t%200==0) {
			var pos=new BlockPos(-44,-60,-48);
			if(w.getBlockState(pos).is(SOLAR_PANEL.get())) w.removeBlock(pos,false);
			else w.setBlockAndUpdate(pos,SOLAR_PANEL.get().defaultBlockState());
			count("topology");
		}
		if(t==1400 || t==2200) {
			p.server.saveEverything(true,false,false);
			count("save");
		}
	}
}
