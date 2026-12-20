/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

import minerp.MinerpMod;

public class MinerpModSounds {
	public static final DeferredRegister<SoundEvent> REGISTRY = DeferredRegister.create(Registries.SOUND_EVENT, MinerpMod.MODID);
	public static final DeferredHolder<SoundEvent, SoundEvent> CASH_MACHINE_SOUND_1 = REGISTRY.register("cash_machine_sound_1", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "cash_machine_sound_1")));
	public static final DeferredHolder<SoundEvent, SoundEvent> CASH_MACHINE_SOUND_2 = REGISTRY.register("cash_machine_sound_2", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "cash_machine_sound_2")));
	public static final DeferredHolder<SoundEvent, SoundEvent> STRIKE_AXE = REGISTRY.register("strike_axe", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "strike_axe")));
	public static final DeferredHolder<SoundEvent, SoundEvent> LIHTING_SOUND = REGISTRY.register("lihting_sound", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "lihting_sound")));
	public static final DeferredHolder<SoundEvent, SoundEvent> WALLET_OPEN = REGISTRY.register("wallet_open", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "wallet_open")));
	public static final DeferredHolder<SoundEvent, SoundEvent> MOBILE_START = REGISTRY.register("mobile_start", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "mobile_start")));
	public static final DeferredHolder<SoundEvent, SoundEvent> SMASHMOUTH_ALLSTAR = REGISTRY.register("smashmouth_allstar", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "smashmouth_allstar")));
	public static final DeferredHolder<SoundEvent, SoundEvent> SXCBEASTPHONK = REGISTRY.register("sxcbeastphonk", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "sxcbeastphonk")));
	public static final DeferredHolder<SoundEvent, SoundEvent> MINECRAFTPHONK = REGISTRY.register("minecraftphonk", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "minecraftphonk")));
	public static final DeferredHolder<SoundEvent, SoundEvent> JOPKASOROKDVA = REGISTRY.register("jopkasorokdva", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "jopkasorokdva")));
	public static final DeferredHolder<SoundEvent, SoundEvent> BADPIGGESTHEME = REGISTRY.register("badpiggestheme", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "badpiggestheme")));
	public static final DeferredHolder<SoundEvent, SoundEvent> METALPIPEPHONK = REGISTRY.register("metalpipephonk", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "metalpipephonk")));
	public static final DeferredHolder<SoundEvent, SoundEvent> UNDERTALE_SHOPTHEME = REGISTRY.register("undertale_shoptheme", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "undertale_shoptheme")));
	public static final DeferredHolder<SoundEvent, SoundEvent> UNDRETALE_FALLENDOWN = REGISTRY.register("undretale_fallendown", () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("minerp", "undretale_fallendown")));
}