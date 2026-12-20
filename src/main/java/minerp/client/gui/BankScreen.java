package minerp.client.gui;

import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.BankMenu;
import minerp.procedures.ZonBuyProcedure;
import minerp.procedures.LdownerProcedure;
import minerp.network.MinerpModVariables;
import minerp.network.BankButtonMessage;
import minerp.init.MinerpModScreens;

import java.util.List;
import java.util.ArrayList;
import com.mojang.blaze3d.systems.RenderSystem;

public class BankScreen extends AbstractContainerScreen<BankMenu> implements MinerpModScreens.ScreenAccessor {
	private record AppEntry(ResourceLocation icon, Component title, Button button) {
	}

	private final int x, y, z;
	private final Player entity;
	private Button button_bank, button_zon, button_vpn, button_tgram;
	private static final ResourceLocation ICON_BANK = ResourceLocation.parse("minerp:textures/screens/laybank.png");
	private static final ResourceLocation ICON_ZON = ResourceLocation.parse("minerp:textures/screens/layzone.png");
	private static final ResourceLocation ICON_VPN = ResourceLocation.parse("minerp:textures/screens/app_vpn.png");
	private static final ResourceLocation ICON_TGRAM = ResourceLocation.parse("minerp:textures/screens/app_tgram.png");

	public BankScreen(BankMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.x = container.x;
		this.y = container.y;
		this.z = container.z;
		this.entity = container.entity;
		this.imageWidth = 148;
		this.imageHeight = 230;
	}

	@Override
	public void updateMenuState(int elementType, String name, Object elementState) {
	}

	private List<AppEntry> getAvailableApps() {
		List<AppEntry> list = new ArrayList<>();
		MinerpModVariables.PlayerVariables vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (LdownerProcedure.execute(entity))
			list.add(new AppEntry(ICON_BANK, Component.translatable("gui.minerp.laymarket.label_lay_bank"), button_bank));
		if (ZonBuyProcedure.execute(entity))
			list.add(new AppEntry(ICON_ZON, Component.translatable("gui.minerp.laymarket.label_layzon"), button_zon));
		if (!vars.BuyVpn)
			list.add(new AppEntry(ICON_VPN, Component.translatable("gui.minerp.vpn.app_title"), button_vpn));
		if (!vars.BuyTgram)
			list.add(new AppEntry(ICON_TGRAM, Component.literal("TGram"), button_tgram));
		return list;
	}

	private void layoutDynamicList() {
		if (button_bank == null)
			return;
		button_bank.visible = false;
		button_zon.visible = false;
		button_vpn.visible = false;
		button_tgram.visible = false;
		List<AppEntry> apps = getAvailableApps();
		for (int i = 0; i < apps.size(); i++) {
			int rowY = 26 + i * 40;
			apps.get(i).button().setPosition(this.leftPos + 40, this.topPos + rowY + 12);
			apps.get(i).button().visible = true;
		}
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		UiStyle.drawPanel(guiGraphics, this.leftPos - 6, this.topPos - 6, this.imageWidth + 12, this.imageHeight + 12, 0xFF090D16, 0xFF334155);
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 206, 0xFFF8FAFC);
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFF16A34A);

		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		List<AppEntry> apps = getAvailableApps();
		for (int i = 0; i < apps.size(); i++) {
			int rowY = 26 + i * 40;
			guiGraphics.blit(apps.get(i).icon(), this.leftPos + 8, this.topPos + rowY + 4, 0, 0, 24, 24, 24, 24);
		}
		RenderSystem.disableBlend();
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.telefon.button_lay_market"), 74, 5, UiStyle.TEXT_LIGHT);
		List<AppEntry> apps = getAvailableApps();
		if (apps.isEmpty()) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.phone.laymarket_installed_short"), 74, 96, UiStyle.TEXT_MUTED);
		} else {
			for (int i = 0; i < apps.size(); i++) {
				int rowY = 26 + i * 40;
				guiGraphics.drawString(this.font, apps.get(i).title(), 40, rowY + 1, UiStyle.TEXT_DARK, false);
			}
		}
	}

	@Override
	public void init() {
		super.init();
		button_bank = Button.builder(Component.translatable("gui.minerp.laymarket.btn_install"), e -> PacketDistributor.sendToServer(new BankButtonMessage(0, this.x, this.y, this.z))).bounds(this.leftPos + 40, this.topPos + 38, 98, 18).build();
		this.addRenderableWidget(button_bank);
		button_zon = Button.builder(Component.translatable("gui.minerp.laymarket.button_250_lr"), e -> PacketDistributor.sendToServer(new BankButtonMessage(1, this.x, this.y, this.z))).bounds(this.leftPos + 40, this.topPos + 78, 98, 18).build();
		this.addRenderableWidget(button_zon);
		button_vpn = Button.builder(Component.translatable("gui.minerp.laymarket.btn_install"), e -> PacketDistributor.sendToServer(new BankButtonMessage(3, this.x, this.y, this.z))).bounds(this.leftPos + 40, this.topPos + 118, 98, 18).build();
		this.addRenderableWidget(button_vpn);
		button_tgram = Button.builder(Component.translatable("gui.minerp.laymarket.btn_install"), e -> PacketDistributor.sendToServer(new BankButtonMessage(4, this.x, this.y, this.z))).bounds(this.leftPos + 40, this.topPos + 158, 98, 18).build();
		this.addRenderableWidget(button_tgram);

		ImageButton home = new ImageButton(this.leftPos + 66, this.topPos + 211, 16, 16, new WidgetSprites(ResourceLocation.parse("minerp:textures/screens/dsasd.png"), ResourceLocation.parse("minerp:textures/screens/sdfsdfds.png")), e -> {
			PacketDistributor.sendToServer(new BankButtonMessage(2, this.x, this.y, this.z));
		}) {
			@Override
			public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
				guiGraphics.blit(sprites.get(isActive(), isHoveredOrFocused()), getX(), getY(), 0, 0, width, height, width, height);
			}
		};
		home.setTooltip(Tooltip.create(Component.translatable("gui.minerp.phone.home")));
		this.addRenderableWidget(home);

		layoutDynamicList();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		layoutDynamicList();
	}
}
