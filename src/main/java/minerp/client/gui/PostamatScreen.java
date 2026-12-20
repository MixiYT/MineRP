package minerp.client.gui;

import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.PostamatMenu;
import minerp.network.PostamatRenameMessage;

public class PostamatScreen extends AbstractContainerScreen<PostamatMenu> {
	private EditBox nameInput;

	public PostamatScreen(PostamatMenu container, Inventory inventory, Component title) {
		super(container, inventory, title);
		this.imageWidth = 176;
		this.imageHeight = 184;
	}

	@Override
	public void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.literal("MineDelivery"), e -> DeliveryScreen.open("mine")).bounds(leftPos+43, topPos-21, 90, 19).build());
		nameInput = new EditBox(this.font, this.leftPos + 8, this.topPos + 17, 108, 14, Component.translatable("gui.minerp.postamat.name_hint"));
		nameInput.setMaxLength(24);
		nameInput.setValue(this.menu.initialName);
		this.addRenderableWidget(nameInput);

		this.addRenderableWidget(Button.builder(Component.translatable("gui.minerp.postamat.rename_btn"), e -> {
			PacketDistributor.sendToServer(new PostamatRenameMessage(this.menu.pos, nameInput.getValue()));
		}).bounds(this.leftPos + 120, this.topPos + 16, 48, 16).build());
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		StorageStyle.LOCKER.draw(guiGraphics, this.font, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, this.menu.slots, this.playerInventoryTitle);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
	}

	@Override
	public boolean keyPressed(int key, int b, int c) {
		if (key == 256) {
			this.minecraft.player.closeContainer();
			return true;
		}
		if (nameInput != null && nameInput.isFocused()) {
			nameInput.keyPressed(key, b, c);
			return true;
		}
		return super.keyPressed(key, b, c);
	}
}
