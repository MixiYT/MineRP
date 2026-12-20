package minerp.client.gui;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.BackpackMenu;

import minerp.init.MinerpModScreens;

public class BackpackScreen extends AbstractContainerScreen<BackpackMenu> implements MinerpModScreens.ScreenAccessor {
	public BackpackScreen(BackpackMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.imageWidth = 177;
		this.imageHeight = container.courier ? 221 : 161;
	}

	@Override
	public void updateMenuState(int elementType, String name, Object elementState) {
	}

	@Override
	protected void renderSlot(GuiGraphics graphics, net.minecraft.world.inventory.Slot slot) {
		if (menu.courier && slot.index < 54 && minerp.data.Delivery.marker(slot.getItem()).getInt("side") > 1)
			return;
		super.renderSlot(graphics, slot);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		if (menu.courier) for (int i=0;i<54;i++) {
			var slot=menu.slots.get(i);
			var tag=minerp.data.Delivery.marker(slot.getItem());
			int n=tag.getInt("side");
			if(n<2 || n>3 || !tag.getBoolean("anchor")) continue;
			int x=leftPos+slot.x, y=topPos+slot.y, size=n*18-2;
			guiGraphics.pose().pushPose();
			guiGraphics.pose().translate(0,0,230);
			guiGraphics.fill(x,y,x+size,y+size,0xff653b1f);
			guiGraphics.fill(x+1,y+1,x+size-1,y+size-1,0xffc78947);
			guiGraphics.fill(x+size/2-3,y+1,x+size/2+3,y+size-1,0xfff7ce82);
			guiGraphics.fill(x+3,y+size-14,x+size-3,y+size-3,0xfffff1cf);
			guiGraphics.drawString(font,font.plainSubstrByWidth("#"+tag.getLong("id"),size-8),x+4,y+size-13,0xff422814,false);
			guiGraphics.pose().popPose();
		}
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		(menu.courier ? StorageStyle.COURIER : StorageStyle.BACKPACK).draw(guiGraphics, font, leftPos, topPos, imageWidth, imageHeight, menu.slots, playerInventoryTitle);
	}

	@Override
	public boolean keyPressed(int key, int b, int c) {
		if (key == 256) {
			this.minecraft.player.closeContainer();
			return true;
		}
		return super.keyPressed(key, b, c);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
	}

	@Override
	public void init() {
		super.init();
	}
}
