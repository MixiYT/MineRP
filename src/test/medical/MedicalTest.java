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

// Run only in an isolated client with -Dminerp.medicalTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class MedicalTest {
	private static boolean started;
	private static boolean done;
	private int frame;
	private static volatile boolean passed;

	

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("minerp.medicalTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			mc.options.pauseOnLostFocus=false;
			var settings = new LevelSettings("Medical test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("MedicalTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if(mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen && !done) {
			done=true;
			mc.player.respawn();
		}
		if(photo) {
			photo=false;
			try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
				image.writeToFile(new File("hospital.png"));
			} catch(Exception e) { throw new RuntimeException(e); }
		}
		if(passed) mc.stop();
	}
	private static volatile boolean photo;
	private static int phase;
	private static long due;
	private static net.minecraft.core.BlockPos clinic;
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("MED PASS "+name);
	}

	@SubscribeEvent
	public static void test(PlayerTickEvent.Post event) {
		if(!Boolean.getBoolean("minerp.medicalTest") || !(event.getEntity() instanceof ServerPlayer p)
				|| !p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("MedicalTest")) return;
		var world=p.serverLevel();
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		var card=Medical.card(p);
		if(phase==0 && p.tickCount==90) {
			phase=1;
			p.getInventory().setItem(0,new ItemStack(Items.EMERALD,7));
			p.hurt(p.damageSources().generic(),1000);
			check(p.isDeadOrDying(),"ordinary death");
		} else if(phase==1 && p.tickCount==25 && p.isAlive()) {
			check(p.getInventory().getItem(0).getCount()==7 && p.getInventory().getItem(0).is(Items.EMERALD),"respawn inventory");
			Medical.action(p,"set");
			clinic=p.blockPosition();
			v.LRub=500;
			Medical.injury(p,true);
			Medical.injury(p,false);
			p.setHealth(5);
			phase=2;
		} else if(phase==2 && p.tickCount==205) {
			check(p.getHealth()==4,"two hearts");
			var speed=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
			check(speed.getValue()<speed.getBaseValue(),"fracture");
			System.out.println("MED DIAG "+clinic+" "+p.blockPosition()+" "+Medical.action(p,"treat")+" "+v.LRub+" "+p.getHealth()+" "+p.getMaxHealth());
			check(v.LRub==350 && p.getHealth()==p.getMaxHealth(),"paid treatment");
			Medical.action(p,"insure");
			Medical.action(p,"insure");
			check(v.LRub==50,"single insurance payment");
			p.teleportTo(p.getX()+12,p.getY(),p.getZ());
			p.hurt(p.damageSources().generic(),1000);
			due=world.getGameTime()+1200;
			check(card.getLong("wake")==due && p.isAlive(),"unconscious");
			phase=3;
		} else if(phase==3 && world.getGameTime()==due-600) {
			check(card.contains("wake") && !p.blockPosition().closerThan(clinic,8),"halfway");
			photo=true;
		} else if(phase==3 && world.getGameTime()>=due+2) {
			check(!card.contains("wake") && p.blockPosition().closerThan(clinic,2),"hospital transfer");
			check(v.LRub==50 && p.getInventory().getItem(0).getCount()==7,"covered and kept");
			CitizenRegistry.get(p.server).advance(86400001);
			Medical.injury(p,false);
			Medical.action(p,"treat");
			check(card.getLong("debt")==150 && v.LRub==50,"expired policy and debt");
			v.LRub=200;
			Medical.action(p,"pay");
			check(v.LRub==50 && !card.contains("debt"),"debt paid");
			phase=4;
			passed=true;
		}
	}
}
