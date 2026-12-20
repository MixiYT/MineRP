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

import minerp.world.inventory.LayZoneMenu;
import minerp.procedures.LrubProcedure;
import minerp.network.LayZoneButtonMessage;
import minerp.network.LaptopSyncMessage;
import minerp.init.MinerpModScreens;

import java.util.List;

public class LayZoneScreen extends AbstractContainerScreen<LayZoneMenu> implements MinerpModScreens.ScreenAccessor {
	private final int x, y, z;
	private final Player entity;
	private int selectedSpeed = 2;
	private int selectedPostamatIdx = 0;
	private int orderPage = 0;
	private Button speedBtn;
	private Button postamatBtn;

	public LayZoneScreen(LayZoneMenu container, Inventory inventory, Component text) {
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
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFF1D4ED8);
		UiStyle.drawPanel(guiGraphics, this.leftPos + 4, this.topPos + 20, 140, 16, 0xFF1E293B, 0xFF3B82F6);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.layzone.title"), 74, 5, UiStyle.TEXT_LIGHT);
		int ping = LaptopSyncMessage.CLIENT_STATE.pingMs();
		int pCol = ping < 80 ? 0xFF4ADE80 : (ping < 180 ? 0xFFFACC15 : 0xFFF87171);
		if (minerp.network.CitySignalPacket.bars == 0) PhoneAppStyle.signal(guiGraphics,119,5);
		else guiGraphics.drawString(this.font, ping + "ms", 112, 5, pCol, false);
		UiStyle.drawCenteredText(guiGraphics, this.font, OfflineNotice.balance(LrubProcedure.execute(entity)), 74, 24, 0xFF4ADE80);

		List<String> orders = LaptopSyncMessage.CLIENT_STATE.pendingOrders();
		int totalPages = Math.max(1, (orders.size() + 1) / 2);
		orderPage = Math.min(orderPage, totalPages - 1);
		guiGraphics.drawString(this.font, Component.translatable("gui.minerp.laptop.pending_orders"), 6, 174, 0xFF94A3B8, false);
		int start = orderPage * 2;
		for (int i = 0; i < 2 && start + i < orders.size(); i++) {
			String s = orders.get(start + i);
			if (s.length() > 21)
				s = s.substring(0, 21) + "..";
			guiGraphics.drawString(this.font, s, 6, 185 + i * 10, 0xFFFBBF24, false);
		}
	}

	private String currentClusterKey() {
		var list = LaptopSyncMessage.CLIENT_STATE.postamats();
		if (list.isEmpty())
			return "";
		return list.get(selectedPostamatIdx % list.size()).key();
	}

	private void updateSelectorLabels() {
		if (speedBtn != null) {
			String key = switch (selectedSpeed) {
				case 0 -> "gui.minerp.delivery.instant_full";
				case 1 -> "gui.minerp.delivery.fast_full";
				default -> "gui.minerp.delivery.std_full";
			};
			speedBtn.setMessage(Component.translatable(key));
		}
		if (postamatBtn != null) {
			var list = LaptopSyncMessage.CLIENT_STATE.postamats();
			if (list.isEmpty()) {
				postamatBtn.setMessage(Component.translatable("gui.minerp.postamat.none_short"));
			} else {
				String label = list.get(selectedPostamatIdx % list.size()).label();
				if (label.length() > 20)
					label = label.substring(0, 20) + "..";
				postamatBtn.setMessage(Component.literal(label));
			}
		}
	}

	private void addShopButton(int yOff, String translationKey, int buttonId) {
		this.addRenderableWidget(Button.builder(Component.translatable(translationKey), e -> {
			PacketDistributor.sendToServer(new LayZoneButtonMessage(buttonId, this.x, this.y, this.z, currentClusterKey(), selectedSpeed));
		}).bounds(this.leftPos + 4, this.topPos + yOff, 140, 15).build());
	}

	@Override
	public void init() {
		super.init();
		speedBtn = Button.builder(Component.literal("Std 1-3d"), e -> {
			selectedSpeed = (selectedSpeed + 1) % 3;
			updateSelectorLabels();
		}).bounds(this.leftPos + 4, this.topPos + 39, 140, 15).build();
		this.addRenderableWidget(speedBtn);

		postamatBtn = Button.builder(Component.literal("Postamat"), e -> {
			var list = LaptopSyncMessage.CLIENT_STATE.postamats();
			if (!list.isEmpty())
				selectedPostamatIdx = (selectedPostamatIdx + 1) % list.size();
			updateSelectorLabels();
		}).bounds(this.leftPos + 4, this.topPos + 56, 140, 15).build();
		this.addRenderableWidget(postamatBtn);

		addShopButton(74, "gui.minerp.layzone.item_water", 1);
		addShopButton(90, "gui.minerp.layzone.item_bandage", 2);
		addShopButton(106, "gui.minerp.layzone.item_pizza", 3);
		addShopButton(122, "gui.minerp.layzone.item_battery", 4);
		addShopButton(138, "gui.minerp.layzone.item_card", 5);
		addShopButton(154, "gui.minerp.layzone.item_backpack", 6);

		this.addRenderableWidget(Button.builder(Component.literal("<"), e -> {
			if (orderPage > 0)
				orderPage--;
		}).bounds(this.leftPos + 108, this.topPos + 171, 16, 12).build());
		this.addRenderableWidget(Button.builder(Component.literal(">"), e -> {
			int totalPages = Math.max(1, (LaptopSyncMessage.CLIENT_STATE.pendingOrders().size() + 1) / 2);
			if (orderPage < totalPages - 1)
				orderPage++;
		}).bounds(this.leftPos + 126, this.topPos + 171, 16, 12).build());

		ImageButton home = new ImageButton(this.leftPos + 66, this.topPos + 211, 16, 16, new WidgetSprites(ResourceLocation.parse("minerp:textures/screens/dsasd.png"), ResourceLocation.parse("minerp:textures/screens/sdfsdfds.png")), e -> {
			PacketDistributor.sendToServer(new LayZoneButtonMessage(0, this.x, this.y, this.z, "", 2));
		}) {
			@Override
			public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
				guiGraphics.blit(sprites.get(isActive(), isHoveredOrFocused()), getX(), getY(), 0, 0, width, height, width, height);
			}
		};
		home.setTooltip(Tooltip.create(Component.translatable("gui.minerp.phone.home")));
		this.addRenderableWidget(home);
		updateSelectorLabels();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateSelectorLabels();
	}
}
