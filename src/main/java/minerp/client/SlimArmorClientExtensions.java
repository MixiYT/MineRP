package minerp.client;

import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.Minecraft;

import minerp.init.MinerpModItems;
import minerp.MinerpMod;

@EventBusSubscriber(Dist.CLIENT)
public final class SlimArmorClientExtensions {
	public static final ModelLayerLocation SLIM_HELMET_ARMOR = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "slim_helmet_armor"), "main");
	public static final ModelLayerLocation SLIM_OUTER_ARMOR = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "slim_outer_armor"), "main");
	public static final ModelLayerLocation NARROW_OUTER_ARMOR = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "narrow_outer_armor"), "main");
	public static final ModelLayerLocation SLIM_INNER_ARMOR = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "slim_inner_armor"), "main");

	private static HumanoidModel<LivingEntity> helmetModel;
	private static HumanoidModel<LivingEntity> outerModel;
	private static HumanoidModel<LivingEntity> narrowOuterModel;
	private static HumanoidModel<LivingEntity> innerModel;

	private SlimArmorClientExtensions() {
	}

	@SubscribeEvent
	public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(SLIM_HELMET_ARMOR, () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.65F), 0.0F), 64, 32));
		event.registerLayerDefinition(SLIM_OUTER_ARMOR, () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.38F), 0.0F), 64, 32));
		event.registerLayerDefinition(NARROW_OUTER_ARMOR, () -> LayerDefinition.create(narrowMesh(), 64, 32));
		event.registerLayerDefinition(SLIM_INNER_ARMOR, () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.28F), 0.0F), 64, 32));
	}

	private static MeshDefinition narrowMesh() {
		CubeDeformation padding = new CubeDeformation(0.38F);
		MeshDefinition mesh = HumanoidModel.createMesh(padding, 0.0F);
		CubeDeformation sleevePadding = new CubeDeformation(-0.12F, 0.38F, 0.38F);
		mesh.getRoot().addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16)
				.addBox(-2.5F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, sleevePadding), PartPose.offset(-5.0F, 2.0F, 0.0F));
		mesh.getRoot().addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror()
				.addBox(-1.5F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, sleevePadding), PartPose.offset(5.0F, 2.0F, 0.0F));
		return mesh;
	}

	@SubscribeEvent
	public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
		IClientItemExtensions slimExt = new IClientItemExtensions() {
			@Override
			public int getDefaultDyeColor(ItemStack stack) {
				return DyedItemColor.getOrDefault(stack, -1);
			}

			@Override
			public HumanoidModel<?> getHumanoidArmorModel(LivingEntity livingEntity, ItemStack itemStack, EquipmentSlot equipmentSlot, HumanoidModel<?> original) {
				if (outerModel == null) {
					helmetModel = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(SLIM_HELMET_ARMOR));
					outerModel = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(SLIM_OUTER_ARMOR));
					narrowOuterModel = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(NARROW_OUTER_ARMOR));
					innerModel = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(SLIM_INNER_ARMOR));
				}
				if (equipmentSlot == EquipmentSlot.HEAD)
					return helmetModel;
				if (equipmentSlot == EquipmentSlot.LEGS)
					return innerModel;
				boolean slim = livingEntity instanceof AbstractClientPlayer player && player.getSkin().model() == PlayerSkin.Model.SLIM;
				return equipmentSlot == EquipmentSlot.CHEST && slim ? narrowOuterModel : outerModel;
			}
		};

		for (var entry : MinerpModItems.REGISTRY.getEntries()) {
			if (entry.get() instanceof ArmorItem armorItem) {
				event.registerItem(slimExt, armorItem);
			}
		}
	}
}
