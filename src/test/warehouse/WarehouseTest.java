package minerp.data;
import minerp.init.MinerpModBlocks;
import minerp.network.*;
import java.util.UUID;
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

// Run only in an isolated client with -Dminerp.warehouseTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class WarehouseTest extends Screen {
	private static boolean started;
	private static boolean done;
	private int frame;
	private static volatile boolean passed;

	public WarehouseTest() {
		super(Component.literal("LayZon"));
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("minerp.warehouseTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			var settings = new LevelSettings("Warehouse test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("WarehouseTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if (passed && started && !done && mc.player != null && mc.screen == null && mc.getSingleplayerServer() != null) {
			done = true;
			mc.setScreen(new WarehouseTest());
		}
	}

	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("WAREHOUSE PASS "+name);
	}

	@SubscribeEvent
	public static void test(PlayerTickEvent.Post event) {
		if(!Boolean.getBoolean("minerp.warehouseTest") || !(event.getEntity() instanceof ServerPlayer p)
				|| !p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("WarehouseTest")
				|| p.tickCount!=80) return;
		var world=p.server.overworld();
		var pos=p.blockPosition().east();
		var box=p.blockPosition().west();
		var data=MinerpNetworkData.get(p.server);
		var post=(minerp.block.PostamatBlock)MinerpModBlocks.POSTAMAT.get();
		world.setBlockAndUpdate(box,post.defaultBlockState());
		post.useWithoutItem(post.defaultBlockState(),world,box,p,null);
		var target=MinerpNetworkData.clusterKey(world,box);
		var vars=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		vars.LRub=5000;
		CitizenRegistry.get(p.server).issue(p.getUUID(),"Courier","Test User","2000-01-01");
		world.setBlockAndUpdate(pos,MinerpModBlocks.LAYZON_WAREHOUSE.get().defaultBlockState());
		String source=MinerpNetworkData.warehouseKey(world,pos);
		check(data.warehouses.containsKey(source) && data.getAllClusters().size()==1,"warehouse placement");
		LaptopActionMessage.placeLayZonOrder(p,0,2,target);
		var slow=data.getPendingOrders(p.getUUID()).getFirst();
		long now=world.getGameTime();
		check(slow.offerAt()==now+(slow.deliverAtTick()-now+1)/2,"delayed publication");
		LaptopActionMessage.placeLayZonOrder(p,0,1,target);
		var job=Delivery.jobs(data).getCompound(0);
		check(job.getLong("layDue")==now+7200 && vars.LRub==4945,"fast purchase");
		long id=job.getLong("id");
		Delivery.handle(p,"take|free|0|"+id);
		check(!job.contains("courier"),"self delivery denied");
		UUID buyer=UUID.randomUUID();
		job.putUUID("recipient",buyer);
		Delivery.handle(p,"take|free|0|"+id);
		check(job.hasUUID("courier"),"accept");
		Delivery.collect(p,source);
		check(job.getBoolean("picked")
			&& p.getInventory().items.stream().anyMatch(i->Delivery.marker(i).getLong("id")==id),"pickup");
		Delivery.handle(p,"finish|mine|0|"+id);
		Delivery.handle(p,"finish|mine|0|"+id);
		var locker=data.getCluster(target).getLocker(buyer);
		check(locker.getFirst().is(MinerpModItems.BOTTLE_WATER.get()) && locker.getFirst().getCount()==1
				&& vars.LRub==4945+job.getInt("fee") && vars.LRub>4945,"single payment and item");
		LaptopActionMessage.placeLayZonOrder(p,1,1,target);
		var auto=Delivery.jobs(data).getCompound(0);
		auto.putUUID("recipient",buyer);
		auto.putLong("layDue",now);
		for(int i=0;i<locker.size();i++) locker.set(i,new ItemStack(Items.STONE,64));
		Delivery.tick(p.server,data);
		check(auto.contains("cargo") && auto.contains("done"),"offline full locker");
		var restored=MinerpNetworkData.load(data.save(new net.minecraft.nbt.CompoundTag(),world.registryAccess()),world.registryAccess());
		var slots=restored.getCluster(target).getLocker(buyer);
		slots.set(0,ItemStack.EMPTY);
		Delivery.tick(p.server,restored);
		Delivery.tick(p.server,restored);
		check(slots.getFirst().is(MinerpModItems.BANDAGE.get()) && slots.getFirst().getCount()==1
				&& restored.pendingView(buyer,world.registryAccess()).isEmpty(),"restart and retry");
		var waiting=restored.getPendingOrders(p.getUUID()).getFirst();
		check(!restored.dispatch(p.server,p.getUUID(),waiting,waiting.offerAt()-1),"hidden before midpoint");
		check(restored.dispatch(p.server,p.getUUID(),waiting,waiting.offerAt()),"visible at midpoint");
		check(Delivery.jobs(restored).getCompound(0).getLong("layDue")==slow.deliverAtTick(),"unchanged deadline");
		world.removeBlock(pos,false);
		check(data.warehouses.isEmpty(),"warehouse removal");
		p.closeContainer();
		var fallback=new MinerpNetworkData.PendingOrder(new ItemStack(Items.DIAMOND),now+7200,"Fast",target,now);
		check(!data.dispatch(p.server,buyer,fallback,now),"no warehouse before deadline");
		check(!data.dispatch(p.server,buyer,fallback,now+7200),"offline fallback retained");
		locker.set(0,ItemStack.EMPTY);
		check(data.dispatch(p.server,buyer,fallback,now+7220) && locker.getFirst().is(Items.DIAMOND),"offline fallback retry");
		passed=true;
	}

	@Override
	public void render(GuiGraphics g,int x,int y,float ticks) {
		g.fill(0,0,width,height,0xff182639);
		int i=0;
		for(var item:List.of(MinerpModItems.LAYZON_WAREHOUSE.get(),MinerpModItems.PARCEL.get(),MinerpModItems.POSTAMAT.get())) {
			int center=width/2+(i++-1)*130;
			g.pose().pushPose();
			g.pose().translate(center-32,height/2-36,0);
			g.pose().scale(4,4,4);
			g.renderItem(item.getDefaultInstance(),0,0);
			g.pose().popPose();
			g.drawCenteredString(font,item.getDescription(),center,height/2+38,0xffffff);
		}
		g.flush();
		if(++frame==10) {
			try(var image=Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
				image.writeToFile(new File("warehouse.png"));
			} catch(Exception e) { throw new RuntimeException(e); }
			minecraft.stop();
		}
	}
}
