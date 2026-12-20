package minerp.client.gui;

import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.ArrayList;

public final class UiStyle {
	public static final int TEXT_DARK = 0xFF1E293B;
	public static final int TEXT_MUTED = 0xFF475569;
	public static final int TEXT_LIGHT = 0xFFF8FAFC;
	public static final int ACCENT_GREEN = 0xFF15803D;
	public static final int ACCENT_BLUE = 0xFF1D4ED8;
	public static final int PANEL_BG = 0xCC1E293B;
	public static final int PANEL_BORDER = 0xFF475569;

	private UiStyle() {
	}

	public static void drawPanel(GuiGraphics guiGraphics, int x, int y, int width, int height, int bgColor, int borderColor) {
		guiGraphics.fill(x, y, x + width, y + height, bgColor);
		guiGraphics.fill(x, y, x + width, y + 1, borderColor);
		guiGraphics.fill(x, y + height - 1, x + width, y + height, borderColor);
		guiGraphics.fill(x, y, x + 1, y + height, borderColor);
		guiGraphics.fill(x + width - 1, y, x + width, y + height, borderColor);
	}

	public static void drawCenteredText(GuiGraphics guiGraphics, Font font, Component text, int centerX, int y, int color) {
		int w = font.width(text);
		guiGraphics.drawString(font, text, centerX - w / 2, y, color, false);
	}

	public static void drawCenteredText(GuiGraphics guiGraphics, Font font, String text, int centerX, int y, int color) {
		int w = font.width(text);
		guiGraphics.drawString(font, text, centerX - w / 2, y, color, false);
	}

	/**
	 * Draws a player's 8x8 skin head (supports Mojang, Ely.by, and any client-loaded skin).
	 * Falls back to a colored avatar badge if the player is offline.
	 */
	public static void drawPlayerAvatar(GuiGraphics guiGraphics, Font font, String playerName, int x, int y) {
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener conn = mc.getConnection();
		if (conn != null) {
			for (PlayerInfo info : conn.getOnlinePlayers()) {
				if (info.getProfile().getName().equalsIgnoreCase(playerName)) {
					PlayerFaceRenderer.draw(guiGraphics, info.getSkin(), x, y, 8);
					return;
				}
			}
		}
		int hash = playerName.hashCode();
		int bg = 0xFF000000 | (0x336699 ^ (hash & 0x555555));
		guiGraphics.fill(x, y, x + 8, y + 8, bg);
		String ch = playerName.isEmpty() ? "?" : playerName.substring(0, 1).toUpperCase();
		guiGraphics.drawString(font, ch, x + 1, y, 0xFFFFFFFF, false);
	}

	public static String shortNick(String playerName) {
		if (playerName == null || playerName.isEmpty())
			return "?";
		return playerName.length() <= 3 ? playerName : playerName.substring(0, 3);
	}

	/**
	 * Renders wrapped TGram messages from bottom up inside [x, y, width, height] with skin avatars and short nicknames.
	 */
	public static void drawWrappedTgramMessages(GuiGraphics guiGraphics, Font font, List<String> rawMessages, int x, int y, int width, int height) {
		record VisualLine(String sender, FormattedCharSequence text, boolean firstLine) {
		}
		List<VisualLine> lines = new ArrayList<>();
		for (String raw : rawMessages) {
			int sep = raw.indexOf(": ");
			String sender = sep > 0 ? raw.substring(0, sep) : "?";
			String body = sep > 0 ? raw.substring(sep + 2) : raw;
			String prefix = shortNick(sender) + ": ";
			List<FormattedCharSequence> wrapped = font.split(Component.literal(prefix + body), Math.max(40, width - 12));
			for (int i = 0; i < wrapped.size(); i++) {
				lines.add(new VisualLine(sender, wrapped.get(i), i == 0));
			}
		}

		int maxLines = Math.max(1, height / 10);
		int start = Math.max(0, lines.size() - maxLines);
		int curY = y;
		for (int i = start; i < lines.size(); i++) {
			VisualLine vl = lines.get(i);
			if (vl.firstLine()) {
				drawPlayerAvatar(guiGraphics, font, vl.sender(), x, curY);
			}
			guiGraphics.drawString(font, vl.text(), x + 11, curY, 0xFFE2E8F0, false);
			curY += 10;
		}
	}
}
