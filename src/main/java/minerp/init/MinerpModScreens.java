/*
 *	MCreator note: This file will be REGENERATED on each build.
 */
package minerp.init;

import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.api.distmarker.Dist;

import minerp.client.gui.*;

@EventBusSubscriber(Dist.CLIENT)
public class MinerpModScreens {
	@SubscribeEvent
	public static void clientLoad(RegisterMenuScreensEvent event) {
		event.register(MinerpModMenus.TELEFON.get(), TelefonScreen::new);
		event.register(MinerpModMenus.LAYMARKET.get(), BankScreen::new);
		event.register(MinerpModMenus.LAY_BANK.get(), LayBankScreen::new);
		event.register(MinerpModMenus.BANKOMATS.get(), BankomatsScreen::new);
		event.register(MinerpModMenus.XOLODILNIK.get(), XolodilnikScreen::new);
		event.register(MinerpModMenus.WALLET_INT.get(), WalletIntScreen::new);
		event.register(MinerpModMenus.BACKPACK.get(), BackpackScreen::new);
		event.register(MinerpModMenus.COURIER_BAG.get(), BackpackScreen::new);
		event.register(MinerpModMenus.TRASH.get(), TrashScreen::new);
		event.register(MinerpModMenus.BOX.get(), BoxScreen::new);
		event.register(MinerpModMenus.COPPER_BOX_SCREEN.get(), CopperBoxScreenScreen::new);
		event.register(MinerpModMenus.LAY_ZONE.get(), LayZoneScreen::new);
		event.register(MinerpModMenus.NOTEBUK_SCREEN.get(), NotebukScreenScreen::new);
		event.register(MinerpModMenus.POSTAMAT.get(), PostamatScreen::new);
		event.register(MinerpModMenus.PHONE_VPN.get(), PhoneVpnScreen::new);
		event.register(MinerpModMenus.PHONE_TGRAM.get(), PhoneTgramScreen::new);
	}

	public interface ScreenAccessor {
		void updateMenuState(int elementType, String name, Object elementState);
	}
}