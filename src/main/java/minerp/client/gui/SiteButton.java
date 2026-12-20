package minerp.client.gui;

import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

class SiteButton extends Button {
	private final Font font;
	private final int bg, ink, accent;
	private BooleanSupplier selected = () -> false;

	SiteButton(Font font, Component text, int x, int y, int width, int height, int bg, int ink, int accent, Runnable click) {
		super(x, y, width, height, text, b -> click.run(), DEFAULT_NARRATION);
		this.font = font;
		this.bg = bg;
		this.ink = ink;
		this.accent = accent;
	}

	SiteButton selected(BooleanSupplier test) {
		selected = test;
		return this;
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float ticks) {
		boolean on = selected.getAsBoolean();
		int x = getX(), y = getY();
		g.fill(x, y, x + width, y + height, !active ? 0xFFE0E6EC : on ? accent : bg);
		if (active && isHoveredOrFocused()) {
			g.fill(x, y, x + width, y + height, 0x22588EFF);
			g.renderOutline(x, y, width, height, accent);
		}
		String text = fit(font, getMessage().getString(), width - 4);
		UiStyle.drawCenteredText(g, font, text, x + width / 2, y + (height - 8) / 2, !active ? 0xFF596776 : on ? 0xFFFFFFFF : ink);
	}

	static String fit(Font font, String text, int width) {
		return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("…")) + "…";
	}
}
