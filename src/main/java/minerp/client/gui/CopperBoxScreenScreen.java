package minerp.client.gui;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.CopperBoxScreenMenu;

import minerp.init.MinerpModScreens;

public class CopperBoxScreenScreen extends AbstractContainerScreen<CopperBoxScreenMenu> implements MinerpModScreens.ScreenAccessor {

	public CopperBoxScreenScreen(CopperBoxScreenMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.imageWidth = 176;
		this.imageHeight = 185;
	}

	@Override
	public void updateMenuState(int elementType, String name, Object elementState) {
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		StorageStyle.COPPER.draw(guiGraphics, this.font, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, this.menu.slots, this.playerInventoryTitle);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
	}
}
