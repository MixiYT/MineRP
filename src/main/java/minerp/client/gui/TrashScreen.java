package minerp.client.gui;

import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.TrashMenu;

import minerp.network.TrashButtonMessage;

import minerp.init.MinerpModScreens;

public class TrashScreen extends AbstractContainerScreen<TrashMenu> implements MinerpModScreens.ScreenAccessor {
	private final Level world;
	private final int x, y, z;
	private final Player entity;
	private boolean menuStateUpdateActive = false;
	private Button button_destroy,search;

	public TrashScreen(TrashMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.world = container.world;
		this.x = container.x;
		this.y = container.y;
		this.z = container.z;
		this.entity = container.entity;
		this.imageWidth = 192;
		this.imageHeight = 166;
	}

	@Override
	public void updateMenuState(int elementType, String name, Object elementState) {
		menuStateUpdateActive = true;
		menuStateUpdateActive = false;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		int left=menu.cooldown(),ticks=menu.progress();
		search.visible=left>=0;
		search.active=left==0 && ticks==0 && menu.slots.subList(0,12).stream().anyMatch(slot->!slot.hasItem());
		search.setMessage(left>0?Component.literal(left/60+":"+(left%60<10?"0":"")+left%60):
				ticks>0?Component.literal(((ticks+19)/20)+"…"):Component.translatable("gui.minerp.trash.search"));
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		if(ticks>0) guiGraphics.fill(leftPos+10,topPos+69,leftPos+10+(60-ticks)*55/60,topPos+71,0xff70e5c5);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		StorageStyle.TRASH.draw(guiGraphics, this.font, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, this.menu.slots, this.playerInventoryTitle);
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
		button_destroy = Button.builder(Component.translatable("gui.minerp.trash.button_destroy"), e -> {
			PacketDistributor.sendToServer(new TrashButtonMessage(0,x,y,z));
		}).bounds(this.leftPos + 10, this.topPos + 34, 55, 20).build();
		this.addRenderableWidget(button_destroy);
		search=addRenderableWidget(Button.builder(Component.translatable("gui.minerp.trash.search"),
				e->PacketDistributor.sendToServer(new TrashButtonMessage(1,x,y,z)))
				.bounds(leftPos+10,topPos+55,55,16).build());
	}
}
