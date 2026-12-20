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

// Run only in an isolated client with -Dminerp.cityTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class CityTest {
	private static boolean started;
	private static boolean done;
	private int frame;
	private static volatile boolean passed;

	

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("minerp.cityTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			mc.options.pauseOnLostFocus=false;
			mc.options.tutorialStep=net.minecraft.client.tutorial.TutorialSteps.NONE;
			var settings = new LevelSettings("City test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("CityTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if(minerp.MinerpMod.MILITARY) {
			if(mc.screen instanceof minerp.client.gui.TelefonScreen && ++frames==12) {
				snap(mc,"military-phone");
				mc.screen.mouseClicked(mc.screen.width/2-48,mc.screen.height/2-88,0);
			}
			if(frames==24 && mc.screen instanceof minerp.client.gui.TelefonScreen) snap(mc,"military-map");
			if(mc.screen instanceof minerp.client.gui.NotebukScreenScreen desktop && ++militaryFrames==15) {
				check(desktop.children().stream().filter(c->c instanceof net.minecraft.client.gui.components.ImageButton b && b.visible && b.getY()<(desktop.height-196)/2+144).count()==3,"Only map, VPN and racks");
				snap(mc,"military-pc");
				desktop.mouseClicked((desktop.width-320)/2+97,(desktop.height-196)/2+12,0);
			}
			if(militaryFrames==30 && mc.screen instanceof minerp.client.gui.NotebukScreenScreen) snap(mc,"military-pc-map");
			if(passed) {
				check(frames>=24 && militaryFrames>=30,"Military devices");
				mc.stop();
			}
			return;
		}
		if(passed && mc.screen instanceof minerp.client.gui.TrashScreen && ++frames==12) {
			snap(mc,"trash");
			mc.player.closeContainer();
			done=true;
		}
		if(done && ++frames==35) {
			snap(mc,"needs");
			var server=mc.getSingleplayerServer();
			server.execute(()->{
				var p=server.getPlayerList().getPlayers().getFirst();
				var pos=p.blockPosition().north();
				var pc=(minerp.block.DesktopPcBlock)MinerpModBlocks.DESKTOP_PC.get();
				p.serverLevel().setBlockAndUpdate(pos,pc.defaultBlockState());
				pc.useWithoutItem(pc.defaultBlockState(),p.serverLevel(),pos,p,null);
			});
		}
		if(done && frames>760) throw new AssertionError("MineOS did not finish");
		if(done && frames>=55 && mc.screen!=null) {
			var screen=mc.screen;
			int x=(screen.width-320)/2,y=(screen.height-196)/2;
			if(frames==55) screen.mouseClicked(x+32,y+13,0);
			if(frames==65) {
				screen.mouseClicked(x+40,y+37,0);
				for(char c:"MineJobs".toCharArray()) screen.charTyped(c,0);
			}
			if(frames==75) {
				snap(mc,"store");
				screen.mouseClicked(x+275,y+81,0);
			}
			if(frames==95) snap(mc,"download");
			if(frames==190) {
				snap(mc,"installed");
				check(AppLibrary.has(mc.player.getData(MinerpModVariables.PLAYER_VARIABLES),AppLibrary.JOBS),"Store download");
				screen.mouseClicked(x+307,y+9,0);
			}
			if(frames==200) {
				snap(mc,"desktop");
				screen.mouseClicked(x+160,y+14,0);
			}
			if(frames==220) {
				check(screen instanceof minerp.client.gui.NotebukScreenScreen,"PC stays open");
				check(minerp.client.gui.DesktopAssertions.jobsOpen(),"MineJobs opened");
				snap(mc,"jobs");
			}
			if(frames==230) screen.mouseClicked(x+307,y+9,0);
			if(frames==240) screen.mouseClicked(x+32,y+13,0);
			if(frames==250) screen.mouseClicked(x+204,y+57,0);
			if(frames==260 || frames==270) screen.mouseClicked(x+275,y+81,0);
			if(frames==295) {
				check(!AppLibrary.has(mc.player.getData(MinerpModVariables.PLAYER_VARIABLES),AppLibrary.JOBS),"Store removal");
				mc.player.closeContainer();
				var server=mc.getSingleplayerServer();
				server.execute(()->{
					var player=server.getPlayerList().getPlayers().getFirst();
					var w=player.serverLevel();
					var pc=player.blockPosition().north();
					var laptop=(minerp.block.NoteBoukBlock)MinerpModBlocks.NOTE_BOUK.get();
					var apps=player.getData(MinerpModVariables.PLAYER_VARIABLES);
					for(int i=1;i<AppLibrary.END;i++) if(!AppLibrary.mobile(i)) AppLibrary.grant(apps,i,false);
					apps.LRub=2000;
					apps.markSyncDirty();
					var db=CitizenRegistry.get(server);
					var host=new net.minecraft.nbt.CompoundTag();
					var racks=new net.minecraft.nbt.CompoundTag();
					var rack=new net.minecraft.nbt.CompoundTag();
					var tiers=new net.minecraft.nbt.CompoundTag();
					for(int j=0;j<4;j++) tiers.putInt(""+j,1);
					rack.put("tiers",tiers);
					rack.putInt("mode0",2);
					rack.putBoolean("running",true);
					rack.putLong("since",db.now());
					rack.putUUID("key",java.util.UUID.randomUUID());
					ServerRacks.measure(rack);
					racks.put("minecraft:overworld/0",rack);
					host.put("racks",racks);
					host.putDouble("balance",500);
					if(!db.root.contains("rackGrid"))db.root.put("rackGrid",new net.minecraft.nbt.CompoundTag());
					db.root.getCompound("rackGrid").put(java.util.UUID.randomUUID().toString(),host);
					w.setBlockAndUpdate(pc,laptop.defaultBlockState());
					laptop.useWithoutItem(w.getBlockState(pc),w,pc,player,null);
					laptop.useWithoutItem(w.getBlockState(pc),w,pc,player,null);
				});
			}
			if(frames==320) {
				check(screen instanceof minerp.client.gui.NotebukScreenScreen,"laptop stays open");
				check(screen.children().stream().filter(c->c instanceof net.minecraft.client.gui.components.ImageButton b && b.visible && b.getY()<y+144).count()==22,"all installed icons");
				snap(mc,"laptop");
				screen.mouseClicked(x+187,y+118,0);
			}
			if(frames==340) {
				check(minerp.client.gui.DesktopAssertions.healthOpen(),"MineHealth opened");
				snap(mc,"health");
				screen.mouseClicked(x+93,y+183,0);
			}
			if(frames==355) {
				snap(mc,"vpn");
				screen.mouseClicked(x+160,y+96,0);
			}
			if(frames==375) {
				snap(mc,"rental");
				var v=mc.player.getData(MinerpModVariables.PLAYER_VARIABLES);
				check(v.VpnEnabled && v.VpnTier==3 && v.LRub==1000,"VPN rental");
				screen.mouseClicked(x+160,y+96,0);
			}
			if(frames==395) {
				check(mc.player.getData(MinerpModVariables.PLAYER_VARIABLES).LRub==1000,"VPN reconnect");
				var server=mc.getSingleplayerServer();
				server.execute(()->{
					var player=server.getPlayerList().getPlayers().getFirst();
					var v=player.getData(MinerpModVariables.PLAYER_VARIABLES);
					player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,minerp.init.MinerpModItems.SMARTPHONE.get().getDefaultInstance());
					AppLibrary.grant(v,21,true);
					minerp.AtmHelper.disableVpn(player);
					TelefonButtonMessage.handleButtonAction(player,3,player.getBlockX(),player.getBlockY(),player.getBlockZ());
				});
			}
			if(frames==415) {
				check(screen instanceof minerp.client.gui.PhoneVpnScreen,"Phone VPN open");
				screen.mouseClicked(screen.width/2,screen.height/2+49,0);
			}
			if(frames==435) {
				snap(mc,"phone-rental");
				var v=mc.player.getData(MinerpModVariables.PLAYER_VARIABLES);
				check(v.VpnEnabled && v.VpnTier==3 && v.LRub==1000,"Phone VPN reconnect");
				mc.player.closeContainer();
				var server=mc.getSingleplayerServer();
				server.execute(()->{
					var player=server.getPlayerList().getPlayers().getFirst();
					var loc=player.blockPosition().east();
					player.serverLevel().setBlockAndUpdate(loc,MinerpModBlocks.SERVER_RACK.get().defaultBlockState());
					ServerRacks.place(player,loc);
					var owner=CitizenRegistry.get(server).root.getCompound("rackGrid").getCompound(player.getStringUUID());
					owner.putDouble("balance",500);
					var racks=owner.getCompound("racks");
					var r=racks.getCompound(racks.getAllKeys().iterator().next());
					var parts=new net.minecraft.nbt.CompoundTag();
					for(int j=0;j<4;j++) parts.putInt(""+j,1);
					r.put("tiers",parts);
					ServerRacks.measure(r);
					ServerRacks.open(player,loc);
				});
			}
			if(frames==445) screen.mouseClicked(screen.width/2,screen.height/2-51,0);
			if(frames==450) screen.mouseClicked(screen.width/2+96,screen.height/2+49,0);
			if(frames==455) {
				screen.mouseClicked(screen.width/2-100,screen.height/2-51,0);
				screen.mouseClicked(screen.width/2+96,screen.height/2+49,0);
			}
			if(frames==590) {
				snap(mc,"hosting");
				screen.mouseClicked(screen.width/2+96,screen.height/2-51,0);
			}
			if(frames==610) {
				snap(mc,"placement");
				check(mc.player.getData(MinerpModVariables.PLAYER_VARIABLES).LRub==1000,"Hosting does not debit bank, balance="+mc.player.getData(MinerpModVariables.PLAYER_VARIABLES).LRub);
				screen.onClose();
				var server=mc.getSingleplayerServer();
				server.execute(()->{
					var player=server.getPlayerList().getPlayers().getFirst();
					var world=player.serverLevel();
					var db=CitizenRegistry.get(server);
					var at=player.blockPosition().south(4);
					var house=new net.minecraft.nbt.CompoundTag();
					house.putString("owner",player.getStringUUID());
					house.putInt("id",1001);
					house.putString("name","Северная, 12");
					house.putString("kind","house");
					house.putString("dim",Homes.dimension(player));
					house.putLong("a",at.west().asLong());
					house.putLong("b",at.east().above(3).asLong());
					Homes.all(db).add(house);
					world.setBlockAndUpdate(at,MinerpModBlocks.POWER_PANEL.get().defaultBlockState());
					var bill=db.root.getCompound("power/"+Homes.dimension(player)).getCompound(Long.toString(at.asLong()));
					bill.putLong("debt",75);
					var v=player.getData(MinerpModVariables.PLAYER_VARIABLES);
					AppLibrary.grant(v,27,true);
					v.markSyncDirty();
					player.getMainHandItem().use(world,player,net.minecraft.world.InteractionHand.MAIN_HAND);
				});
			}
			if(frames==630) screen.mouseClicked(screen.width/2+46,screen.height/2-89,0);
			if(frames==650) {
				snap(mc,"home-list");
				screen.mouseClicked(screen.width/2,screen.height/2-64,0);
			}
			if(frames==670) {
				snap(mc,"energy");
				screen.mouseClicked(screen.width/2,screen.height/2+76,0);
			}
			if(frames==690) {
				snap(mc,"paid");
				check(mc.player.getData(MinerpModVariables.PLAYER_VARIABLES).LRub==925,"MineHome energy payment");
				mc.stop();
			}
		}
	}

	private static int frames,militaryFrames;
	private static net.minecraft.core.BlockPos pos;
	private static void snap(Minecraft mc,String name) {
		try(var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
			image.writeToFile(new File(name+".png"));
		} catch(Exception e) { throw new RuntimeException(e); }
	}
	private static void check(boolean ok,String name) {
		if(!ok) throw new AssertionError(name);
		System.out.println("CITY PASS "+name);
	}

	@SubscribeEvent
	public static void test(PlayerTickEvent.Post event) {
		if(!Boolean.getBoolean("minerp.cityTest") || !(event.getEntity() instanceof ServerPlayer p)
				|| !p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toString().contains("CityTest")) return;
		var world=p.serverLevel();
		var v=p.getData(MinerpModVariables.PLAYER_VARIABLES);
		int t=p.tickCount;
		if(minerp.MinerpMod.MILITARY) {
			var at=p.blockPosition().north();
			if(t==30) {
				v.fatigue=100;
				v.thirsty=0;
				v.installedApps=-1;
				v.BuyTgram=v.BuyBank=v.BuyZon=true;
				v.markSyncDirty();
				p.setSprinting(true);
				check(p.isSprinting(),"Military sprint");
				ShopData.place(p,at,"shop_stock");
				check(!CitizenRegistry.get(p.server).root.contains("shops"),"No military shops");
				p.getInventory().add(MinerpModItems.BANK_CARD.get().getDefaultInstance());
				var atm=(minerp.block.BankomatBlock)MinerpModBlocks.BANKOMAT.get();
				world.setBlockAndUpdate(at,atm.defaultBlockState());
				atm.useWithoutItem(world.getBlockState(at),world,at,p,null);
				check(p.containerMenu instanceof minerp.world.inventory.BankomatsMenu,"Military ATM");
				p.closeContainer();
				world.removeBlock(at,false);
				var phone=MinerpModItems.SMARTPHONE.get().getDefaultInstance();
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,phone);
				phone.use(world,p,net.minecraft.world.InteractionHand.MAIN_HAND);
			}
			if(t==90) {
				p.closeContainer();
				var pc=(minerp.block.DesktopPcBlock)MinerpModBlocks.DESKTOP_PC.get();
				world.setBlockAndUpdate(at,pc.defaultBlockState());
				pc.useWithoutItem(world.getBlockState(at),world,at,p,null);
			}
			if(t==150) {
				check(v.thirsty==0 && v.fatigue==100 && !minerp.event.PlayerNeeds.exhausted(p),"Military needs inactive");
				check(p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getModifier(net.minecraft.resources.ResourceLocation.parse("minerp:dehydration"))==null,"No thirst penalty");
				passed=true;
			}
			return;
		}
		if(t==35) {
			var db=CitizenRegistry.get(p.server);
			var stock=(minerp.block.ShopBlock)MinerpModBlocks.SHOP_STOCK.get();
			var first=p.blockPosition().east(3);
			var second=p.blockPosition().west(3);
			for(var at:java.util.List.of(first,second)) {
				world.setBlockAndUpdate(at,stock.defaultBlockState());
				stock.setPlacedBy(world,at,stock.defaultBlockState(),p,ItemStack.EMPTY);
			}
			check(db.root.getCompound("shopBlocks").size()==2,"Two shop locations");
			check(db.root.getCompound("shops").size()==1 && db.root.getCompound("shops").contains(p.getStringUUID()),"One shared store per owner");
			world.removeBlock(first,false);
			check(db.root.getCompound("shopBlocks").size()==1 && db.root.getCompound("shops").size()==1,"Second shop survives removal");
			world.removeBlock(second,false);
			FridgeTest.run(p);
			ComputerTest.run(p);
			PowerTest.run(p);
			PowerGridTest.run(p);
			WorkTest.run(p);
		}
		if(t==60) {
			v.thirsty=0;
			v.fatigue=100;
			v.markSyncDirty();
			p.setSprinting(true);
			check(!p.isSprinting(),"exhaustion blocks sprint");
		}
		if(t==85) {
			var speed=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
			check(speed.getValue()<speed.getBaseValue(),"dehydration");
			new ItemStack(MinerpModItems.BOTTLE_WATER.get()).finishUsingItem(world,p);
			check(v.thirsty==2 && speed.getValue()==speed.getBaseValue(),"drink");
			var saved=new MinerpModVariables.PlayerVariables();
			saved.deserializeNBT(world.registryAccess(),v.serializeNBT(world.registryAccess()));
			check(saved.thirsty==2 && saved.fatigue==100,"saved needs");
		}
		if(t==100 || t==180) {
			pos=p.blockPosition().east();
			var block=t==100?MinerpModBlocks.COPPER_TRASH_CAN.get():MinerpModBlocks.ALUMINUM_TRASH_CAN.get();
			world.setBlockAndUpdate(pos,block.defaultBlockState());
			var bin=(net.minecraft.world.level.block.entity.BaseContainerBlockEntity)world.getBlockEntity(pos);
			check(CityTrash.remaining(bin,p)==-1,"unmarked");
			bin.getPersistentData().putString(CityTrash.AREA,"industrial");
			for(int i=0;i<12;i++) bin.setItem(i,new ItemStack(Items.STONE));
			CityTrash.search(bin,p);
			check(CityTrash.remaining(bin,p)==0,"full");
			for(int i=1;i<12;i++) bin.setItem(i,ItemStack.EMPTY);
			if(block instanceof minerp.block.CopperTrashCanBlock b) b.useWithoutItem(block.defaultBlockState(),world,pos,p,null);
			else ((minerp.block.AluminumTrashCanBlock)block).useWithoutItem(block.defaultBlockState(),world,pos,p,null);
			TrashButtonMessage.handleButtonAction(p,1,pos.getX(),pos.getY(),pos.getZ());
		}
		if(t==150 || t==230) check(p.containerMenu.getSlot(1).getItem().isEmpty(),"before timer");
		if(t==165 || t==245) {
			var bin=(net.minecraft.world.level.block.entity.BaseContainerBlockEntity)world.getBlockEntity(pos);
			check(bin.getItem(0).is(Items.STONE) && !bin.getItem(1).isEmpty() && bin.getItem(4).isEmpty(),"loot");
			for(int slot=1;slot<4;slot++) {
				var found=bin.getItem(slot);
				if(found.is(Items.PAPER) || found.is(Items.GLASS_BOTTLE))
					check(ItemStack.isSameItemSameComponents(found,found.getItem().getDefaultInstance()),"Vanilla item stack");
			}
			check(CityTrash.remaining(bin,p)>=3599,"one hour");
			long next=bin.getPersistentData().getLong(CityTrash.NEXT);
			CityTrash.search(bin,p);
			check(next==bin.getPersistentData().getLong(CityTrash.NEXT),"no reroll");
			if(t==165) p.closeContainer();
			else {
				check(v.fatigue<100,"rest");
				p.setSprinting(true);
				check(p.isSprinting(),"sprint restored");
				p.setSprinting(false);
				bin.setItem(0,new ItemStack(minerp.init.MinerpModItems.SCRAP_METAL.get()));
				bin.setItem(1,new ItemStack(minerp.init.MinerpModItems.BROKEN_ELECTRONICS.get()));
				bin.setItem(2,new ItemStack(Items.PAPER));
				bin.setItem(3,new ItemStack(Items.GLASS_BOTTLE));
				passed=true;
			}
		}
	}
}
