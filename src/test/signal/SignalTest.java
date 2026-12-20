package minerp.data;
import minerp.init.MinerpModBlocks;
import minerp.network.*;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.io.File;
import minerp.init.MinerpModItems;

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

// Run only in an isolated client with -Dminerp.signalTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class SignalTest extends Screen {
	private static boolean started;
	private static boolean done;
	private int frame;
	private static volatile boolean passed;

	public SignalTest() {
		super(Component.literal("Signal"));
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("minerp.signalTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			var settings = new LevelSettings("Signal test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("SignalTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if (passed && started && !done && mc.player != null && mc.screen == null && mc.getSingleplayerServer() != null) {
			done = true;
			mc.setScreen(new SignalTest());
		}
	}

	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("SIGNAL PASS "+name);
	}

	@SubscribeEvent
	public static void test(PlayerTickEvent.Post event) {
		if(!Boolean.getBoolean("minerp.signalTest") || !(event.getEntity() instanceof ServerPlayer p)
				|| !p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("SignalTest")
				|| p.tickCount!=80) return;
		var world=p.server.overworld();
		var pos=p.blockPosition().east();
		var box=p.blockPosition().west();
		check(CitySignal.online(p),"legacy coverage");
		world.setBlockAndUpdate(pos,MinerpModBlocks.SIGNAL_TOWER.get().defaultBlockState());
		check(CitySignal.bars(p)==4,"tower");
		var db=CitizenRegistry.get(p.server);
		var sites=db.root.getCompound("signal/"+world.dimension().location());
		var tower=sites.getCompound(Long.toString(pos.asLong()));
		tower.putBoolean("off",true);
		check(!CitySignal.online(p),"disabled tower");
		tower.putBoolean("off",false);
		check(CitySignal.strength(sites,pos.east(130),0,0)==2,"attenuation");
		check(CitySignal.strength(sites,pos.east(130),30,0)==0,"underground");
		check(CitySignal.strength(sites,pos.east(257),0,0)==0,"out of range");
		world.setBlockAndUpdate(box,MinerpModBlocks.SIGNAL_JAMMER.get().defaultBlockState());
		check(CitySignal.online(p),"unpowered");
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(MinerpModItems.BATTERY.get(),2));
		var hit=new net.minecraft.world.phys.BlockHitResult(box.getCenter(),net.minecraft.core.Direction.UP,box,false);
		p.gameMode.useItemOn(p,world,p.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND,hit);
		check(!CitySignal.online(p) && p.getMainHandItem().getCount()==1,"battery and interference");
		minerp.network.OfflineTest.verify(p,false);
		check(CitySignal.strength(sites,box.east(32),0,db.now())<0,"jam boundary");
		check(CitySignal.strength(sites,box.east(33),0,db.now())>0,"beyond jam");
		var restored=new CitizenRegistry(db.save(new net.minecraft.nbt.CompoundTag(),world.registryAccess()));
		check(CitySignal.strength(restored.root.getCompound("signal/"+world.dimension().location()),pos,0,db.now())<0,"saved jammer");
		db.advance(600000);
		check(CitySignal.online(p),"expired battery");
		minerp.network.OfflineTest.verify(p,true);
		world.removeBlock(pos,false);
		check(!CitySignal.online(p),"last tower removed");
		world.setBlockAndUpdate(pos,MinerpModBlocks.SIGNAL_TOWER.get().defaultBlockState());
		world.setBlockAndUpdate(box.above(),MinerpModBlocks.SIGNAL_TOWER.get().defaultBlockState());
		world.removeBlock(pos,false);
		check(CitySignal.online(p),"backup");
		passed=true;
	}

	@Override
	public void render(GuiGraphics g,int x,int y,float ticks) {
		g.fill(0,0,width,height,0xff182639);
		int i=0;
		for(var item:List.of(MinerpModItems.SIGNAL_TOWER.get(),MinerpModItems.BATTERY.get(),MinerpModItems.SIGNAL_JAMMER.get())) {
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
				image.writeToFile(new File("signal.png"));
			} catch(Exception e) { throw new RuntimeException(e); }
			minecraft.stop();
		}
	}
}
