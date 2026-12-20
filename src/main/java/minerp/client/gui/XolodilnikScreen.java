package minerp.client.gui;

import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.XolodilnikMenu;

import minerp.init.MinerpModItems;
import minerp.network.XolodilnikButtonMessage;
import minerp.network.MinerpModVariables;

import minerp.init.MinerpModScreens;

public class XolodilnikScreen extends AbstractContainerScreen<XolodilnikMenu> implements MinerpModScreens.ScreenAccessor {
	private Button payment;

	public XolodilnikScreen(XolodilnikMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		imageWidth = 176;
		imageHeight = 178;
	}

	@Override
	public void updateMenuState(int type, String name, Object value) {
	}

	private boolean byCard() {
		return menu.entity.getData(MinerpModVariables.PLAYER_VARIABLES).PayCard;
	}

	private Component paymentLabel() {
		return Component.translatable(byCard() ? "gui.minerp.soda.pay_card" : "gui.minerp.soda.pay_cash");
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float ticks) {
		payment.setMessage(paymentLabel());
		super.render(g, mouseX, mouseY, ticks);
		renderTooltip(g, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics g, float ticks, int mouseX, int mouseY) {
		UiStyle.drawPanel(g, leftPos, topPos, imageWidth, imageHeight, 0xFF202C3C, 0xFF0B111C);
		g.fill(leftPos + 1, topPos + 1, leftPos + 175, topPos + 3, 0xFFFFBD67);
		for (var slot : menu.slots)
			UiStyle.drawPanel(g, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, 0xFF41546B, 0xFF101927);
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		UiStyle.drawCenteredText(g, font, Component.translatable("gui.minerp.soda.title"), 88, 8, 0xFFFFCD82);
		g.renderItem(MinerpModItems.BOTTLE_WATER.get().getDefaultInstance(), 18, 20);
		g.renderItem(MinerpModItems.CHIPS.get().getDefaultInstance(), 59, 20);
		g.renderItem(MinerpModItems.MOTOCOLA.get().getDefaultInstance(), 100, 20);
		g.renderItem(MinerpModItems.CHOCOLATE.get().getDefaultInstance(), 141, 20);
		g.drawString(font, playerInventoryTitle, 8, 84, 0xFFC6D4E4, false);
	}

	private void send(int id) {
		PacketDistributor.sendToServer(new XolodilnikButtonMessage(id, menu.x, menu.y, menu.z));
	}

	private void offer(int column, int id, int price) {
		Button buy = Button.builder(Component.literal(price + " LR"), b -> send(id))
				.bounds(leftPos + 7 + column * 41, topPos + 39, 39, 18).build();
		buy.setTooltip(Tooltip.create(Component.translatable("gui.minerp.soda.tip_" + (column + 1))));
		addRenderableWidget(buy);
	}

	@Override
	public void init() {
		super.init();
		offer(0, 1, 10);
		offer(1, 0, 50);
		offer(2, 2, 100);
		offer(3, 3, 150);
		payment = addRenderableWidget(Button.builder(paymentLabel(), b -> send(byCard() ? 5 : 4))
				.bounds(leftPos + 7, topPos + 61, 138, 19).build());
		payment.setTooltip(Tooltip.create(Component.translatable("gui.minerp.soda.toggle")));
	}
}
