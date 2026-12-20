package minerp.init;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import minerp.MinerpMod;

@EventBusSubscriber
public final class UrbanClothing {
	public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, MinerpMod.MODID);
	static final List<DeferredItem<ArmorItem>> PIECES = new ArrayList<>();

	private static final List<DeferredItem<ArmorItem>> DYEABLE = new ArrayList<>();

	static Item[] dyeableItems() {
		return DYEABLE.stream().map(DeferredItem::get).toArray(Item[]::new);
	}

	@SubscribeEvent
	public static void setup(FMLCommonSetupEvent event) {
		event.enqueueWork(() -> {
			for (Item item : dyeableItems())
				CauldronInteraction.WATER.map().put(item, CauldronInteraction.DYED_ITEM);
		});
	}

	private UrbanClothing() {
	}

	private static final List<String> MILITARY = List.of("fsb", "army", "officer", "swat", "recon", "desert",
			"commander", "assault", "naval", "winter_ops", "alpine", "marine", "aviator", "forest");

	private enum Grade {
		CIVILIAN(4, 5, 5, 4, 1f),
		MILITARY(6, 10, 10, 6, 1f),
		TECH(8, 14, 11, 7, 4f);

		final Map<Type, Integer> defense;
		final float toughness;

		Grade(int helmet, int chest, int legs, int boots, float toughness) {
			this.defense = Map.of(Type.HELMET, helmet, Type.CHESTPLATE, chest, Type.LEGGINGS, legs, Type.BOOTS, boots, Type.BODY, chest);
			this.toughness = toughness;
		}
	}

	static void register(DeferredRegister.Items items) {
		for (String set : List.of("varsity", "utility", "track", "hoodie", "flannel", "denim", "rainwear", "tailored",
				"guard", "rescue", "mechanic", "barista", "skater", "hiker"))
			registerSet(items, set, Grade.CIVILIAN, false);
		for (String set : MILITARY)
			registerSet(items, set, Grade.MILITARY, false);
		for (String set : List.of("tech_pulse", "tech_bastion"))
			registerSet(items, set, Grade.TECH, false);
		for (String set : List.of("puffer", "basic", "fleece"))
			registerSet(items, set, Grade.CIVILIAN, true);
	}

	private static void registerSet(DeferredRegister.Items items, String set, Grade grade, boolean dyeable) {
		var texture = ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, set);
		var layers = dyeable
				? List.of(new ArmorMaterial.Layer(texture, "", true), new ArmorMaterial.Layer(texture, "_overlay", false))
				: List.of(new ArmorMaterial.Layer(texture));
		var material = MATERIALS.register(set, () -> new ArmorMaterial(
				grade.defense,
				9, grade == Grade.TECH ? SoundEvents.ARMOR_EQUIP_NETHERITE : SoundEvents.ARMOR_EQUIP_LEATHER,
				() -> Ingredient.of(grade == Grade.TECH ? Items.NETHERITE_INGOT : MinerpModItems.CLOTH.get()),
				layers, grade.toughness, 0.1f));
		for (Type type : List.of(Type.HELMET, Type.CHESTPLATE, Type.LEGGINGS, Type.BOOTS)) {
			DeferredItem<ArmorItem> piece = items.register(set + "_" + type.getName(),
					() -> new ArmorItem(material, type, new Item.Properties().durability(type.getDurability(grade == Grade.TECH ? 45 : 35))));
			PIECES.add(piece);
			if (dyeable) DYEABLE.add(piece);
		}
	}
}
