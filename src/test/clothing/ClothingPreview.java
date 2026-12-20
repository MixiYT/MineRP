package minerp.client.gui;

import com.mojang.math.Axis;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(Dist.CLIENT)
public class ClothingPreview extends Screen {
	private int frames;

	public ClothingPreview() {
		super(Component.literal("Clothing preview"));
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		var mc = Minecraft.getInstance();
		if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) mc.setScreen(new ClothingPreview());
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float dt) {
		g.fill(0, 0, width, height, 0xFF172335);
		int column = 0;
		String[] sets = Boolean.getBoolean("minerp.preview.tech") ? new String[]{"tech_pulse", "army", "tech_bastion"}
				: Boolean.getBoolean("minerp.preview.city") ? new String[]{"city_armor_2", "city_armor", "gentleman_armor"}
				: new String[]{"fsb", "army", "officer", "swat", "guard", "rescue"};
		for (String set : sets) {
			int x = width * (2 * column++ + 1) / (2 * sets.length);
			int y = height / 4;
			int i = 0;
			for (var type : new ArmorItem.Type[]{ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS}) {
				var id = ResourceLocation.parse("minerp:" + set + "_" + type.getName());
				var item = (ArmorItem) BuiltInRegistries.ITEM.get(id);
				if (item.getType() != type) throw new AssertionError(id);
				if (set.startsWith("tech_")) {
					var army = (ArmorItem) BuiltInRegistries.ITEM.get(ResourceLocation.parse("minerp:army_" + type.getName()));
					if (item.getDefense() <= army.getDefense() || item.getMaterial().value().toughness() <= army.getMaterial().value().toughness())
						throw new AssertionError(id);
				}
				boolean inner = type == ArmorItem.Type.LEGGINGS;
				var model = new HumanoidModel<>(minecraft.getEntityModels().bakeLayer(inner ? ModelLayers.PLAYER_INNER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR));
				model.setAllVisible(false);
				switch (type) {
					case HELMET -> model.head.visible = true;
					case CHESTPLATE -> model.body.visible = model.leftArm.visible = model.rightArm.visible = true;
					case LEGGINGS -> model.body.visible = model.leftLeg.visible = model.rightLeg.visible = true;
					case BOOTS -> model.leftLeg.visible = model.rightLeg.visible = true;
				}
				var texture = item.getMaterial().value().layers().getFirst().texture(inner);
				if (minecraft.getResourceManager().getResource(texture).isEmpty()) throw new AssertionError(texture);
				for (int side = 0; side < 2; side++) {
					var pose = g.pose();
					pose.pushPose();
					pose.translate(x, y - 38 + side * height / 2, 100);
					pose.scale(49, 49, -49);
					pose.mulPose(Axis.XP.rotationDegrees(6));
					pose.mulPose(Axis.YP.rotationDegrees(13 + side * 180));
					model.renderToBuffer(pose, g.bufferSource().getBuffer(RenderType.armorCutoutNoCull(texture)), 15728880, OverlayTexture.NO_OVERLAY);
					g.flush();
					pose.popPose();
				}
				g.renderItem(item.getDefaultInstance(), x - 34 + i++ * 17, height / 2 - 8);
			}
		}
		g.flush();
		if (++frames == 6) {
			try (var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
				image.writeToFile(new File("outfits.png"));
			} catch (Exception ex) {
				throw new RuntimeException(ex);
			}
			System.out.println("Clothing preview passed");
			minecraft.stop();
		}
	}
}
