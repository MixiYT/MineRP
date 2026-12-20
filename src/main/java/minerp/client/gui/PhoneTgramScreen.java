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

import minerp.world.inventory.PhoneTgramMenu;
import minerp.network.LaptopSyncMessage;
import minerp.network.LaptopActionMessage;
import minerp.network.LayZoneButtonMessage;
import minerp.init.MinerpModScreens;

import java.util.List;
import java.util.ArrayList;

public class PhoneTgramScreen extends AbstractContainerScreen<PhoneTgramMenu> implements MinerpModScreens.ScreenAccessor {
	private final int x, y, z;
	private final Player entity;
	private int selectedChannelIdx = 0;
	private boolean createMode = false;
	private Button channelBtn;
	private EditBox msgInput;
	private EditBox newNameInput;
	private Button sendBtn;
	private Button createDmBtn;
	private Button createGrpBtn;
	private final List<Button> emojiBtns = new ArrayList<>();

	public PhoneTgramScreen(PhoneTgramMenu container, Inventory inventory, Component text) {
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
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFF0284C7);
		UiStyle.drawPanel(guiGraphics, this.leftPos + 4, this.topPos + 38, 140, 126, 0xFF111827, 0xFF0EA5E9);
	}

	private LaptopSyncMessage.TgramChannelView currentChannel() {
		List<LaptopSyncMessage.TgramChannelView> list = LaptopSyncMessage.CLIENT_STATE.tgramChannels();
		if (list.isEmpty())
			return new LaptopSyncMessage.TgramChannelView("global", "Global", List.of());
		return list.get(selectedChannelIdx % list.size());
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.literal("TGram"), 74, 5, UiStyle.TEXT_LIGHT);
		if (!createMode) {
			UiStyle.drawWrappedTgramMessages(guiGraphics, this.font, currentChannel().messages(), 7, 42, 134, 118);
		} else {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.tgram.new_chat_short"), 74, 48, UiStyle.TEXT_LIGHT);
		}
	}

	@Override
	public void init() {
		super.init();
		emojiBtns.clear();

		channelBtn = Button.builder(Component.literal("Global"), e -> {
			var list = LaptopSyncMessage.CLIENT_STATE.tgramChannels();
			if (!list.isEmpty())
				selectedChannelIdx = (selectedChannelIdx + 1) % list.size();
			createMode = false;
			updateVisibility();
		}).bounds(this.leftPos + 4, this.topPos + 20, 114, 16).build();
		this.addRenderableWidget(channelBtn);

		this.addRenderableWidget(Button.builder(Component.literal("+"), e -> {
			createMode = !createMode;
			updateVisibility();
		}).bounds(this.leftPos + 120, this.topPos + 20, 24, 16).build());

		// Emoji quick-insert bar
		String[] emojis = {"☺", "♥", "★", "✓", "☀", "⚡"};
		for (int i = 0; i < emojis.length; i++) {
			final String em = emojis[i];
			Button eb = Button.builder(Component.literal(em), e -> {
				if (msgInput != null)
					msgInput.setValue(msgInput.getValue() + em);
			}).bounds(this.leftPos + 4 + i * 23, this.topPos + 167, 21, 14).build();
			emojiBtns.add(eb);
			this.addRenderableWidget(eb);
		}

		msgInput = new EditBox(this.font, this.leftPos + 4, this.topPos + 184, 112, 16, Component.literal("Msg"));
		msgInput.setMaxLength(100);
		this.addRenderableWidget(msgInput);

		sendBtn = Button.builder(Component.literal(">"), e -> sendMessage()).bounds(this.leftPos + 118, this.topPos + 184, 26, 16).build();
		this.addRenderableWidget(sendBtn);

		newNameInput = new EditBox(this.font, this.leftPos + 10, this.topPos + 68, 128, 16, Component.literal("Name"));
		newNameInput.setHint(Component.translatable("gui.minerp.tgram.nick_short"));
		newNameInput.setMaxLength(24);
		this.addRenderableWidget(newNameInput);

		createDmBtn = Button.builder(Component.translatable("gui.minerp.tgram.btn_dm"), e -> {
			String name = newNameInput.getValue().trim();
			if (!name.isEmpty()) {
				PacketDistributor.sendToServer(new LaptopActionMessage(9, name));
				newNameInput.setValue("");
				createMode = false;
				updateVisibility();
			}
		}).bounds(this.leftPos + 10, this.topPos + 92, 128, 18).build();
		this.addRenderableWidget(createDmBtn);

		createGrpBtn = Button.builder(Component.translatable("gui.minerp.tgram.btn_grp"), e -> {
			String name = newNameInput.getValue().trim();
			if (!name.isEmpty()) {
				PacketDistributor.sendToServer(new LaptopActionMessage(10, name + "|"));
				newNameInput.setValue("");
				createMode = false;
				updateVisibility();
			}
		}).bounds(this.leftPos + 10, this.topPos + 116, 128, 18).build();
		this.addRenderableWidget(createGrpBtn);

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

		updateVisibility();
	}

	private void sendMessage() {
		if (msgInput == null)
			return;
		String text = msgInput.getValue().trim();
		if (!text.isEmpty()) {
			if (!OfflineNotice.connected()) return;
			PacketDistributor.sendToServer(new LaptopActionMessage(1, currentChannel().id() + "|" + text));
			msgInput.setValue("");
		}
	}

	private void updateVisibility() {
		if (channelBtn != null) {
			String t = currentChannel().title();
			if (t.length() > 16)
				t = t.substring(0, 16) + "..";
			channelBtn.setMessage(Component.literal(t));
		}
		if (msgInput != null)
			msgInput.visible = !createMode;
		if (sendBtn != null)
			sendBtn.visible = !createMode;
		for (Button eb : emojiBtns)
			eb.visible = !createMode;
		if (newNameInput != null)
			newNameInput.visible = createMode;
		if (createDmBtn != null)
			createDmBtn.visible = createMode;
		if (createGrpBtn != null)
			createGrpBtn.visible = createMode;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateVisibility();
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
		if ((key == 257 || key == 335) && msgInput != null && msgInput.isFocused()) {
			sendMessage();
			return true;
		}
		if ((msgInput != null && msgInput.isFocused()) || (newNameInput != null && newNameInput.isFocused())) {
			return super.keyPressed(key, b, c) || true;
		}
		return super.keyPressed(key, b, c);
	}
}
