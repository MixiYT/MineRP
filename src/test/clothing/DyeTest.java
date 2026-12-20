package minerp.client.gui;

import java.util.List;
import java.io.File;
import io.netty.buffer.Unpooled;
import minerp.init.MinerpModItems;
import minerp.world.inventory.BackpackMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

// Run only in an isolated client with -Dminerp.clothingTest=true.
@EventBusSubscriber(Dist.CLIENT)
public class DyeTest extends Screen {
	private static boolean started;
	private static boolean done;
	private int frame;
	private final ItemStack[][] samples = new ItemStack[3][4];

	public DyeTest() {
		super(Component.literal("Clothing"));
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		if (!Boolean.getBoolean("minerp.clothingTest")) return;
		var mc = Minecraft.getInstance();
		if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
			started = true;
			var settings = new LevelSettings("Dye test", GameType.SURVIVAL, false, Difficulty.PEACEFUL, false, new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("DyeTest" + System.currentTimeMillis(), settings, new WorldOptions(7L, false, false),
					access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
		}
		if (started && !done && mc.player != null && mc.screen == null && mc.getSingleplayerServer() != null) {
			done = true;
			mc.setScreen(new DyeTest());
		}
	}

	private static void check(boolean valid, Object reason) {
		if (!valid) throw new AssertionError(reason);
	}

	private BackpackMenu open(int source) {
		var player = minecraft.player;
		var data = new FriendlyByteBuf(Unpooled.buffer());
		data.writeBlockPos(player.blockPosition());
		data.writeByte(source);
		try {
			return new BackpackMenu(1, player.getInventory(), data, true);
		} finally {
			data.release();
		}
	}

	@Override
	protected void init() {
		var recipe = new ArmorDyeRecipe(CraftingBookCategory.MISC);
		int row = 0;
		for (String set : List.of("puffer", "basic", "fleece")) {
			int col = 0;
			for (String part : List.of("helmet", "chestplate", "leggings", "boots")) {
				var id = ResourceLocation.parse("minerp:" + set + "_" + part);
				var stack = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
				check(CauldronInteraction.WATER.map().get(stack.getItem()) == CauldronInteraction.DYED_ITEM, id);
				var grid = CraftingInput.of(2, 2, List.of(stack, new ItemStack(List.of(Items.RED_DYE, Items.LIME_DYE, Items.BLUE_DYE).get(row)), new ItemStack(Items.WHITE_DYE), ItemStack.EMPTY));
				check(recipe.matches(grid, minecraft.level), id);
				var dyed = recipe.assemble(grid, minecraft.level.registryAccess());
				int color = DyedItemColor.getOrDefault(dyed, -1);
				check(color != -1 && minecraft.getItemColors().getColor(dyed, 0) == color, id);
				check(minecraft.getItemColors().getColor(dyed, 1) == -1, id);
				check(IClientItemExtensions.of(dyed).getDefaultDyeColor(dyed) == color, id);
				samples[row][col++] = dyed;
			}
			row++;
		}
		var bag = MinerpModItems.COURIER_BAG.get().getDefaultInstance();
		check(!recipe.matches(CraftingInput.of(2, 1, List.of(bag, new ItemStack(Items.BLUE_DYE))), minecraft.level), "yellow bag");
		minecraft.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bag);
		var menu = open(0);
		check(menu.getSlots().size() == 54, "capacity");
		check(!menu.getSlot(0).mayPlace(bag) && !menu.getSlot(0).mayPlace(MinerpModItems.SMALL_BACKPACK.get().getDefaultInstance()), "nesting");
		menu.getSlot(53).set(new ItemStack(Items.APPLE, 7));
		check(open(0).getSlot(53).getItem().getCount() == 7, "last slot");
		var equipped = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(minecraft.player).orElseThrow();
		var back = equipped.getStacksHandler("back").orElseThrow().getStacks();
		check(back.isItemValid(0, bag), "Curios back tag");
		minecraft.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		equipped.setEquippedCurio("back", 0, bag);
		var worn = open(2);
		check(worn.getSlot(53).getItem().getCount() == 7, "Curios contents");
		worn.quickMoveStack(minecraft.player, 53);
		check(open(2).getSlot(53).getItem().isEmpty(), "shift-click from bag");
		for (String set : List.of("fsb", "army", "officer", "swat", "guard", "rescue")) {
			for (String part : List.of("helmet", "chestplate", "leggings", "boots")) {
				var id = ResourceLocation.parse("minerp:" + set + "_" + part);
				var uniform = BuiltInRegistries.ITEM.get(id).getDefaultInstance();
				check(!uniform.isEmpty() && !recipe.matches(CraftingInput.of(2, 1, List.of(uniform, new ItemStack(Items.BLUE_DYE))), minecraft.level), id);
			}
		}
		System.out.println("Dye and courier checks passed");
	}

	@Override
	public void render(GuiGraphics g, int x, int y, float ticks) {
		g.fill(0, 0, width, height, 0xFF182639);
		g.pose().pushPose();
		g.pose().translate(width / 2 - 150, height / 2 - 65, 0);
		g.pose().scale(2, 2, 2);
		for (int r = 0; r < 3; r++)
			for (int c = 0; c < 4; c++) g.renderItem(samples[r][c], 20 * c, 22 * r);
		g.pose().translate(86, 0, 0);
		g.pose().scale(4, 4, 4);
		g.renderItem(MinerpModItems.COURIER_BAG.get().getDefaultInstance(), 0, 0);
		g.pose().popPose();
		g.flush();
		if (++frame == 8) {
			try (var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
				image.writeToFile(new File("dyes.png"));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			minecraft.stop();
		}
	}
}
