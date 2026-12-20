package minerp.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

final class SiteField extends EditBox {
	private final int accent;

	SiteField(Font font, int x, int y, int width, int height, Component label, int accent) {
		super(font, x, y, width, height, label);
		this.accent = accent;
		setBordered(false);
		setTextShadow(false);
	}

	@Override
	public int getInnerWidth() {
		return getWidth() - 8;
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float ticks) {
		UiStyle.drawPanel(g, getX(), getY(), width, height, 0xFFF6F9FC, isFocused() ? accent : 0xFFCCD7DE);
		setTextColor(getValue().isEmpty() ? 0xFF53677B : 0xFF172F40);
		g.pose().pushPose();
		g.pose().translate(4, (height - 8) / 2, 0);
		super.renderWidget(g, mouseX, mouseY, ticks);
		g.pose().popPose();
	}

	@Override
	public void onClick(double x, double y) {
		super.onClick(x - 4, y);
	}
}
