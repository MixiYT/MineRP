package minerp.client.gui;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.WalletIntMenu;

import minerp.init.MinerpModScreens;
import minerp.AtmHelper;

import com.mojang.blaze3d.systems.RenderSystem;

public class WalletIntScreen extends AbstractContainerScreen<WalletIntMenu> implements MinerpModScreens.ScreenAccessor {
	private final Level world;
	private final int x, y, z;
	private final Player entity;
	private boolean menuStateUpdateActive = false;
	private static final ResourceLocation BACKGROUND = ResourceLocation.parse("minerp:textures/screens/wallet_int.png");
	private static final ResourceLocation IMAGE_0 = ResourceLocation.parse("minerp:textures/screens/lrlrr_10.png");
	private static final ResourceLocation IMAGE_1 = ResourceLocation.parse("minerp:textures/screens/llrlrl_50.png");
	private static final ResourceLocation IMAGE_2 = ResourceLocation.parse("minerp:textures/screens/lrlrl_500.png");
	private static final ResourceLocation IMAGE_3 = ResourceLocation.parse("minerp:textures/screens/lrlrlr_100.png");
	private static final ResourceLocation IMAGE_4 = ResourceLocation.parse("minerp:textures/screens/lrlrlr_1.png");
	private static final ResourceLocation IMAGE_5 = ResourceLocation.parse("minerp:textures/screens/lrlrl_5.png");
	private static final ResourceLocation IMAGE_6 = ResourceLocation.parse("minerp:textures/screens/lrlrlr_3.png");
	private static final ResourceLocation IMAGE_7 = ResourceLocation.parse("minerp:textures/screens/fyvfvy.png");
	private static final ResourceLocation IMAGE_8 = ResourceLocation.parse("minerp:textures/screens/fdgcvb.png");
	private static final ResourceLocation IMAGE_9 = ResourceLocation.parse("minerp:textures/screens/dsvcbnk.png");
	private static final ResourceLocation IMAGE_10 = ResourceLocation.parse("minerp:textures/screens/dsgvbyuyuk.png");

	public WalletIntScreen(WalletIntMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.world = container.world;
		this.x = container.x;
		this.y = container.y;
		this.z = container.z;
		this.entity = container.entity;
		this.imageWidth = 176;
		this.imageHeight = 166;
	}

	@Override
	public void updateMenuState(int elementType, String name, Object elementState) {
		menuStateUpdateActive = true;
		menuStateUpdateActive = false;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		guiGraphics.blit(BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
		guiGraphics.blit(IMAGE_0, this.leftPos + 61, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_1, this.leftPos + 79, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_2, this.leftPos + 115, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_3, this.leftPos + 97, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_4, this.leftPos + 7, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_5, this.leftPos + 43, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_6, this.leftPos + 25, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_7, this.leftPos + 133, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_8, this.leftPos + 151, this.topPos + 37, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_9, this.leftPos + 7, this.topPos + 55, 0, 0, 16, 16, 16, 16);
		guiGraphics.blit(IMAGE_10, this.leftPos + 25, this.topPos + 55, 0, 0, 16, 16, 16, 16);
		RenderSystem.disableBlend();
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
		guiGraphics.drawString(this.font, Component.translatable("gui.minerp.wallet_int.label_wallet"), 8, 14, UiStyle.TEXT_DARK, false);
		long total = 0L;
		for (int i = 0; i < this.menu.getSlots().size(); i++) {
			Slot slot = this.menu.slots.get(i);
			ItemStack stack = slot.getItem();
			if (!stack.isEmpty()) {
				total += AtmHelper.getDenominationValue(stack.getItem()) * stack.getCount();
			}
		}
		Component totalText = Component.translatable("gui.minerp.wallet.total", total);
		int textW = this.font.width(totalText);
		guiGraphics.drawString(this.font, totalText, 168 - textW, 14, UiStyle.ACCENT_GREEN, false);
	}

	@Override
	public void init() {
		super.init();
	}
}