/*
 *	MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.client.Minecraft;

import minerp.world.inventory.*;

import minerp.network.MenuStateUpdateMessage;

import minerp.MinerpMod;

import java.util.Map;

public class MinerpModMenus {
	public static final DeferredRegister<MenuType<?>> REGISTRY = DeferredRegister.create(Registries.MENU, MinerpMod.MODID);
	public static final DeferredHolder<MenuType<?>, MenuType<TelefonMenu>> TELEFON = REGISTRY.register("telefon", () -> IMenuTypeExtension.create(TelefonMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<BankMenu>> LAYMARKET = REGISTRY.register("laymarket", () -> IMenuTypeExtension.create(BankMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<LayBankMenu>> LAY_BANK = REGISTRY.register("lay_bank", () -> IMenuTypeExtension.create(LayBankMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<BankomatsMenu>> BANKOMATS = REGISTRY.register("bankomats", () -> IMenuTypeExtension.create(BankomatsMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<XolodilnikMenu>> XOLODILNIK = REGISTRY.register("xolodilnik", () -> IMenuTypeExtension.create(XolodilnikMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<WalletIntMenu>> WALLET_INT = REGISTRY.register("wallet_int", () -> IMenuTypeExtension.create(WalletIntMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<BackpackMenu>> BACKPACK = REGISTRY.register("backpack", () -> IMenuTypeExtension.create(BackpackMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<BackpackMenu>> COURIER_BAG = REGISTRY.register("courier_bag", () -> IMenuTypeExtension.create((id, inv, data) -> new BackpackMenu(id, inv, data, true)));
	public static final DeferredHolder<MenuType<?>, MenuType<TrashMenu>> TRASH = REGISTRY.register("trash", () -> IMenuTypeExtension.create(TrashMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<BoxMenu>> BOX = REGISTRY.register("box", () -> IMenuTypeExtension.create(BoxMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<CopperBoxScreenMenu>> COPPER_BOX_SCREEN = REGISTRY.register("copper_box_screen", () -> IMenuTypeExtension.create(CopperBoxScreenMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<LayZoneMenu>> LAY_ZONE = REGISTRY.register("lay_zone", () -> IMenuTypeExtension.create(LayZoneMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<NotebukScreenMenu>> NOTEBUK_SCREEN = REGISTRY.register("notebuk_screen", () -> IMenuTypeExtension.create(NotebukScreenMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<PostamatMenu>> POSTAMAT = REGISTRY.register("postamat", () -> IMenuTypeExtension.create(PostamatMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<PhoneVpnMenu>> PHONE_VPN = REGISTRY.register("phone_vpn", () -> IMenuTypeExtension.create(PhoneVpnMenu::new));
	public static final DeferredHolder<MenuType<?>, MenuType<PhoneTgramMenu>> PHONE_TGRAM = REGISTRY.register("phone_tgram", () -> IMenuTypeExtension.create(PhoneTgramMenu::new));

	public interface MenuAccessor {
		Map<String, Object> getMenuState();

		Map<Integer, Slot> getSlots();

		default void sendMenuStateUpdate(Player player, int elementType, String name, Object elementState, boolean needClientUpdate) {
			getMenuState().put(elementType + ":" + name, elementState);
			if (player instanceof ServerPlayer serverPlayer) {
				PacketDistributor.sendToPlayer(serverPlayer, new MenuStateUpdateMessage(elementType, name, elementState));
			} else if (player.level().isClientSide) {
				if (Minecraft.getInstance().screen instanceof MinerpModScreens.ScreenAccessor accessor && needClientUpdate)
					accessor.updateMenuState(elementType, name, elementState);
				PacketDistributor.sendToServer(new MenuStateUpdateMessage(elementType, name, elementState));
			}
		}

		default <T> T getMenuState(int elementType, String name, T defaultValue) {
			try {
				return (T) getMenuState().getOrDefault(elementType + ":" + name, defaultValue);
			} catch (ClassCastException e) {
				return defaultValue;
			}
		}
	}
}