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

import minerp.world.inventory.PhoneVpnMenu;
import minerp.network.PhoneVpnButtonMessage;
import minerp.network.MinerpModVariables;
import minerp.init.MinerpModScreens;

public class PhoneVpnScreen extends AbstractContainerScreen<PhoneVpnMenu> implements MinerpModScreens.ScreenAccessor {
	private static String response="";
	private static long until;
	static void notice(String message) { response=message; until=net.minecraft.Util.getMillis()+5000; }
	static String feedback() { return net.minecraft.Util.getMillis()<until?response:""; }
	private final int x, y, z;
	private final Player entity;

	public PhoneVpnScreen(PhoneVpnMenu container, Inventory inventory, Component text) {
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
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 206, 0xFF0B1120);
		guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFF065F46);
		UiStyle.drawPanel(guiGraphics, this.leftPos + 8, this.topPos + 24, 132, 42, 0xFF111827, 0xFF10B981);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.vpn.app_title"), 74, 5, UiStyle.TEXT_LIGHT);
		MinerpModVariables.PlayerVariables vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
		Component status = !vars.VpnEnabled
				? Component.translatable("gui.minerp.vpn.status_off")
				: vars.VpnTier==3 ? Component.literal("Сервер игрока") : (vars.VpnTier == 2 ? Component.translatable("gui.minerp.vpn.status_paid_short") : Component.translatable("gui.minerp.vpn.status_free_short"));
		int line=177;
		for(var part:font.split(Component.literal(feedback()),136)) {
			guiGraphics.drawString(font,part,6,line,0xffa5ebda,false);
			line+=9;
		}
		int color = vars.VpnEnabled ? 0xFF4ADE80 : 0xFFF87171;
		UiStyle.drawCenteredText(guiGraphics, this.font, status, 74, 40, color);
	}

	@Override
	public void init() {
		super.init();
		addRenderableWidget(Button.builder(Component.literal("Аренда · "+minerp.data.ServerRacks.RENT_PRICE+" Lr/мес"),e->
			PacketDistributor.sendToServer(new PhoneVpnButtonMessage(4,x,y,z))).bounds(leftPos+8,topPos+154,132,20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.minerp.vpn.btn_free"), e -> {
			PacketDistributor.sendToServer(new PhoneVpnButtonMessage(1, this.x, this.y, this.z));
		}).bounds(this.leftPos + 8, this.topPos + 76, 132, 20).build());

		this.addRenderableWidget(Button.builder(Component.translatable("gui.minerp.vpn.btn_paid"), e -> {
			PacketDistributor.sendToServer(new PhoneVpnButtonMessage(2, this.x, this.y, this.z));
		}).bounds(this.leftPos + 8, this.topPos + 102, 132, 20).build());

		this.addRenderableWidget(Button.builder(Component.translatable("gui.minerp.vpn.btn_off"), e -> {
			PacketDistributor.sendToServer(new PhoneVpnButtonMessage(3, this.x, this.y, this.z));
		}).bounds(this.leftPos + 8, this.topPos + 128, 132, 20).build());

		ImageButton home = new ImageButton(this.leftPos + 66, this.topPos + 211, 16, 16, new WidgetSprites(ResourceLocation.parse("minerp:textures/screens/dsasd.png"), ResourceLocation.parse("minerp:textures/screens/sdfsdfds.png")), e -> {
			PacketDistributor.sendToServer(new PhoneVpnButtonMessage(0, this.x, this.y, this.z));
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
