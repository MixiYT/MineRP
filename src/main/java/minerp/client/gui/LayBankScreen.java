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
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.LayBankMenu;
import minerp.procedures.LrubProcedure;
import minerp.network.LayBankButtonMessage;
import minerp.network.LaptopActionMessage;
import minerp.init.MinerpModScreens;

public class LayBankScreen extends AbstractContainerScreen<LayBankMenu> implements MinerpModScreens.ScreenAccessor {
	private final int x, y, z;
	private final Player entity;
	private EditBox target_input;
	private EditBox amount_input;

	public LayBankScreen(LayBankMenu container, Inventory inventory, Component text) {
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

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		UiStyle.drawPanel(guiGraphics, this.leftPos - 6, this.topPos - 6, this.imageWidth + 12, this.imageHeight + 12, 0xFF090D16, 0xFF334155);
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 206, 0xFF0F172A);
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFF065F46);
		UiStyle.drawPanel(guiGraphics, this.leftPos + 8, this.topPos + 26, 132, 36, 0xFF1E293B, 0xFF10B981);
	}

	@Override
	public boolean keyPressed(int key, int b, int c) {
		if (getFocused() instanceof EditBox input && input.visible && input.isFocused()
				&& minecraft.options.keyInventory.matches(key, b))
			return true;
		if (key == 256) {
			this.minecraft.player.closeContainer();
			return true;
		}
		if ((amount_input != null && amount_input.isFocused()) || (target_input != null && target_input.isFocused())) {
			return super.keyPressed(key, b, c) || true;
		}
		return super.keyPressed(key, b, c);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.laymarket.label_lay_bank"), 74, 5, UiStyle.TEXT_LIGHT);
		int ping = minerp.network.LaptopSyncMessage.CLIENT_STATE.pingMs();
		int pCol = ping < 80 ? 0xFF4ADE80 : (ping < 180 ? 0xFFFACC15 : 0xFFF87171);
		if (minerp.network.CitySignalPacket.bars == 0) PhoneAppStyle.signal(guiGraphics,119,5);
		else guiGraphics.drawString(this.font, ping + "ms", 112, 5, pCol, false);
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.bankomats.balance_label"), 74, 32, 0xFF94A3B8);
		UiStyle.drawCenteredText(guiGraphics, this.font, OfflineNotice.balance(LrubProcedure.execute(entity)), 74, 46, 0xFF4ADE80);
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.laptop.bank_transfer"), 74, 74, UiStyle.TEXT_LIGHT);
	}

	@Override
	public void init() {
		super.init();
		target_input = new EditBox(this.font, this.leftPos + 8, this.topPos + 88, 132, 18, Component.translatable("gui.minerp.tgram.nick_short"));
		target_input.setHint(Component.translatable("gui.minerp.tgram.nick_short"));
		target_input.setMaxLength(24);
		this.addRenderableWidget(target_input);

		amount_input = new EditBox(this.font, this.leftPos + 8, this.topPos + 112, 132, 18, Component.translatable("gui.minerp.bankomats.amount_hint"));
		amount_input.setHint(Component.translatable("gui.minerp.bankomats.amount_hint"));
		amount_input.setMaxLength(9);
		amount_input.setFilter(s -> s.matches("\\d*"));
		this.addRenderableWidget(amount_input);

		this.addRenderableWidget(Button.builder(Component.translatable("gui.minerp.laptop.send_transfer"), e -> {
			String target = target_input.getValue().trim();
			String amt = amount_input.getValue().trim();
			if (!target.isEmpty() && !amt.isEmpty()) {
				if (!OfflineNotice.connected()) return;
				PacketDistributor.sendToServer(new LaptopActionMessage(4, target + ":" + amt));
				amount_input.setValue("");
			}
		}).bounds(this.leftPos + 8, this.topPos + 136, 132, 20).build());

		addRenderableWidget(Button.builder(Component.literal("Штрафы"), e -> CivicScreen.ask("bank|0|")).bounds(leftPos+8, topPos+162, 132, 20).build());
		ImageButton home = new ImageButton(this.leftPos + 66, this.topPos + 211, 16, 16, new WidgetSprites(ResourceLocation.parse("minerp:textures/screens/dsasd.png"), ResourceLocation.parse("minerp:textures/screens/sdfsdfds.png")), e -> {
			PacketDistributor.sendToServer(new LayBankButtonMessage(8, this.x, this.y, this.z));
		}) {
			@Override
			public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
				guiGraphics.blit(sprites.get(isActive(), isHoveredOrFocused()), getX(), getY(), 0, 0, width, height, width, height);
			}
		};
		home.setTooltip(Tooltip.create(Component.translatable("gui.minerp.phone.home")));
		this.addRenderableWidget(home);
	}
}
