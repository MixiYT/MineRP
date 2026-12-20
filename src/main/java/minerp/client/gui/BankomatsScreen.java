package minerp.client.gui;

import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.BankomatsMenu;

import minerp.procedures.LrubProcedure;

import minerp.network.MenuStateUpdateMessage;
import minerp.network.BankomatsButtonMessage;

import minerp.init.MinerpModScreens;

public class BankomatsScreen extends AbstractContainerScreen<BankomatsMenu> implements MinerpModScreens.ScreenAccessor {
	private static final int[] VALUES = {10, 50, 100, 500, 1000, 2000, 5000, 10000};
	private EditBox amount;

	public BankomatsScreen(BankomatsMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		imageWidth = 282;
		imageHeight = 202;
	}

	private static Component label(String key) {
		return Component.translatable("gui.minerp.bankomats." + key);
	}

	@Override
	public void updateMenuState(int type, String name, Object value) {
		if (type == 0 && "amount_input".equals(name) && value instanceof String text && amount != null)
			amount.setValue(text);
	}

	@Override
	protected void renderBg(GuiGraphics g, float ticks, int mouseX, int mouseY) {
		UiStyle.drawPanel(g, leftPos, topPos, imageWidth, imageHeight, 0xFF192537, 0xFF080F1A);
		g.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + 3, 0xFF61E6B9);
		UiStyle.drawPanel(g, leftPos + 8, topPos + 23, 266, 24, 0xFF0D1928, 0xFF31475C);
		g.fill(leftPos + 140, topPos + 54, leftPos + 141, topPos + 150, 0xFF41546B);
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(font, label("title"), 10, 9, UiStyle.TEXT_LIGHT, false);
		g.drawString(font, "LayBank", 230, 9, 0xFF61E6B9, false);
		g.drawString(font, label("balance_label"), 15, 31, 0xFFB7C7DA, false);
		String balance = LrubProcedure.execute(menu.entity);
		g.drawString(font, balance, 267 - font.width(balance), 31, 0xFF61E6B9, false);
		UiStyle.drawCenteredText(g, font, label("deposit_col"), 72, 54, 0xFF61E6B9);
		UiStyle.drawCenteredText(g, font, label("withdraw_col"), 209, 54, 0xFFFFC383);
		g.drawString(font, label("amount_hint"), 10, 160, UiStyle.TEXT_LIGHT, false);
	}

	private void action(Component text, int x, int y, int width, int id) {
		addRenderableWidget(Button.builder(text, button -> {
			if (id == 17 || id == 18)
				PacketDistributor.sendToServer(new MenuStateUpdateMessage(0, "amount_input", amount.getValue()));
			PacketDistributor.sendToServer(new BankomatsButtonMessage(id, menu.x, menu.y, menu.z));
		}).bounds(leftPos + x, topPos + y, width, 18).build());
	}

	@Override
	public void init() {
		super.init();
		for (int i = 0; i < VALUES.length; i++) {
			int x = 9 + i % 2 * 65;
			int y = 67 + i / 2 * 21;
			Component value = Component.literal(VALUES[i] + " LR");
			action(value, x, y, 62, i);
			action(value, x + 137, y, 62, 15 - i);
		}
		String previous = amount == null ? "" : amount.getValue();
		amount = new EditBox(font, leftPos + 95, topPos + 156, 177, 16, label("amount_hint"));
		amount.setMaxLength(9);
		amount.setFilter(s -> s.matches("[0-9]*"));
		amount.setValue(previous);
		addRenderableWidget(amount);
		action(label("button_deposit"), 9, 177, 82, 17);
		action(label("button_withdraw"), 95, 177, 82, 18);
		action(label("button_deposit_all"), 181, 177, 92, 16);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		if (amount.isFocused() && key != 256 && key != 258) {
			amount.keyPressed(key, scan, modifiers);
			return true;
		}
		return super.keyPressed(key, scan, modifiers);
	}
}
