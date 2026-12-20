package minerp.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

enum StorageStyle {
	COURIER("item.minerp.courier_bag", 0xFFFFD437),
	BACKPACK("gui.minerp.backpack.label_backpack", 0xFFFFC67A),
	ALUMINIUM("gui.minerp.box.label_aluminium_box", 0xFF96DAFF),
	COPPER("gui.minerp.copper_box_screen.label_copper_box", 0xFFFFAD76),
	LOCKER("block.minerp.postamat", 0xFF70E5C5),
	TRASH("gui.minerp.trash.label_trash_can", 0xFFFF8980);

	private final Component label;
	private final int accent;

	StorageStyle(String key, int accent) {
		this.label = Component.translatable(key);
		this.accent = accent;
	}

	void draw(GuiGraphics g, Font font, int x, int y, int width, int height, Iterable<Slot> slots, Component inventory) {
		g.fill(x + 2, y + 3, x + width + 2, y + height + 3, 0x70000000);
		UiStyle.drawPanel(g, x, y, width, height, 0xFF202C3C, 0xFF0B111C);
		g.fill(x + 1, y + 1, x + width - 1, y + 2, accent);
		g.fill(x + 1, y + 2, x + width - 1, y + 15, 0xFF131D2A);

		int used = 0;
		int capacity = 0;
		int inset = (width - 160) / 2;
		for (Slot slot : slots) {
			boolean player = slot.container instanceof Inventory;
			if (!player) {
				capacity++;
				if (slot.hasItem())
					used++;
			}
			int left = x + slot.x;
			int top = y + slot.y;
			g.fill(left - 1, top - 1, left + 17, top + 17, 0xFF101927);
			g.fill(left, top, left + 16, top + 16, player ? 0xFF39495D : 0xFF526479);
			g.fill(left, top + 15, left + 16, top + 16, player ? 0xFF50627A : 0xFF71869B);
			if (player && slot.getContainerSlot() < 9)
				g.fill(left, top + 17, left + 16, top + 18, accent);
		}

		String count = used + "/" + capacity;
		int counterX = x + width - inset - font.width(count);
		g.drawString(font, count, counterX, y + 5, accent, false);
		g.drawString(font, font.plainSubstrByWidth(label.getString(), counterX - x - inset - 5), x + inset, y + 5, UiStyle.TEXT_LIGHT, false);
		g.drawString(font, inventory, x + inset, y + height - 94, 0xFFC6D4E4, false);
		if (this == TRASH) {
			g.fill(x + 9, y + 33, x + 66, y + 55, accent);
		}
	}
}

