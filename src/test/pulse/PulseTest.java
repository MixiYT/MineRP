package minerp.data;
import minerp.init.MinerpModBlocks;
import minerp.network.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.io.File;
import minerp.init.MinerpModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Run only in an isolated client with -Dminerp.pulseTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class PulseTest {
	private static boolean started;
	private static boolean captured;
	private static volatile boolean done;
	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) throws Exception {
		if (!Boolean.getBoolean("minerp.pulseTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			var settings = new LevelSettings("Pulse test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("PulseTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if(done) { mc.stop(); return; }
		if(mc.screen instanceof minerp.client.gui.PulseScreen screen) {
			var field=screen.getClass().getDeclaredField("state");
			field.setAccessible(true);
			var msg=(PulsePacket)field.get(screen);
			long elapsed=mc.level.getGameTime()-msg.start();
			if(msg.round()==0 && elapsed>=3) screen.keyPressed(32,0,0);
			if(msg.round()>0 && elapsed>=0) {
				if(!captured && elapsed>3) {
					try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
						image.writeToFile(new File("pulse.png"));
					}
					captured=true;
				}
				if(Math.abs(PulseGame.marker(elapsed,msg.round())-msg.zone())<=8) screen.keyPressed(32,0,0);
			}
			if(msg.round()<0) {
				if(!msg.message().startsWith("Получено")) throw new AssertionError(msg.message());
				mc.getSingleplayerServer().execute(()->{
					var p=mc.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
					var db=CitizenRegistry.get(p.server);
					var person=db.citizens.getCompound(p.getStringUUID());
					if(person.getInt("level")!=1 || CitizenRegistry.list(person,"history").size()!=1
							|| p.getInventory().countItem(MinerpModItems.LR_10.get())<3) throw new AssertionError("alarm / prize");
					System.out.println("PULSE PASS three hits, wanted, fine and prize");
					done=true;
				});
			}
		}
	}

	@SubscribeEvent
	public static void test(PlayerTickEvent.Post event) {
		if(!Boolean.getBoolean("minerp.pulseTest") || !(event.getEntity() instanceof ServerPlayer p)
				|| !p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("PulseTest")) return;
		if(p.tickCount>350 && !done) throw new AssertionError("timeout");
		if(p.tickCount!=80) return;
		CitizenRegistry.get(p.server).issue(p.getUUID(),"Tester","Test User","2000-01-01");
		var pos=p.blockPosition().east();
		p.level().setBlockAndUpdate(pos,MinerpModBlocks.BANKOMAT.get().defaultBlockState());
		var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
		p.setItemInHand(hand,new ItemStack(MinerpModItems.PULSE_KEY.get()));
		var hit=new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.WEST,pos,false);
		p.gameMode.useItemOn(p,p.level(),p.getMainHandItem(),hand,hit);
	}
}

