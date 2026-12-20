package minerp.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import minerp.data.Exchange;
import minerp.network.LaptopActionMessage;
import minerp.network.MinerpModVariables;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

final class DesktopApps {
	private static final int[] COLORS = {0xFFFAF4E6, 0xFF162338, 0xFFFF657A, 0xFFFFAC43,
			0xFFF9E57A, 0xFF54DEAF, 0xFF4EAEFD, 0xFFAC8AFF};
	private static final int MINT = 0xFF6FE6C1;
	private static final int TEXT = 0xFFF0F5FF;
	private static final int MUTED = 0xFFABBED7;
	private final int[] pixels = new int[256];
	private final List<Integer> cards = new ArrayList<>();
	private final boolean[] matched = new boolean[16];
	private int color = 1, asset, first, second, delay, moves, lights;
	private boolean loaded;

	DesktopApps() {
		resetPairs();
		resetLights();
	}

	static Component label(String name) {
		return Component.translatable("gui.minerp.os." + name);
	}

	void select(int index) {
		asset = index;
	}

	void trade(Player player, int delta) {
		long period = player.level().getGameTime() / Exchange.PERIOD;
		PacketDistributor.sendToServer(new LaptopActionMessage(21, asset + ":" + delta + ":" + Exchange.price(asset, period)));
	}

	void market(GuiGraphics g, Font f, Player player) {
		var vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		long period = player.level().getGameTime() / Exchange.PERIOD;
		int price = Exchange.price(asset, period);
		int diff = price - Exchange.price(asset, period - 1);
		g.drawString(f, label(asset < 2 ? "crypto" : "stock"), 104, 26, MUTED, false);
		g.drawString(f, Exchange.SYMBOLS.get(asset) + "   " + price + " LR", 104, 40, TEXT, false);
		g.drawString(f, (diff >= 0 ? "+" : "") + diff + " LR", 247, 40, diff >= 0 ? MINT : COLORS[2], false);
		UiStyle.drawPanel(g, 104, 54, 203, 54, 0xFF081523, 0xFF263B53);
		int min = price, max = price;
		for (int i = 1; i < 32; i++) {
			int p = Exchange.price(asset, period - i);
			min = Math.min(min, p);
			max = Math.max(max, p);
		}
		int last = 0;
		for (int i = 0; i < 32; i++) {
			int p = Exchange.price(asset, period - 31 + i);
			int x = 110 + i * 6;
			int y = 101 - (p - min) * 41 / Math.max(1, max - min);
			if (i > 0) g.fill(x - 1, Math.min(last, y), x, Math.max(last, y) + 1, MINT);
			g.fill(x, y, x + 5, y + 2, MINT);
			g.fill(x, y + 2, x + 5, 105, 0x333EC8B2);
			last = y;
		}
		g.drawString(f, Component.translatable("gui.minerp.os.held", vars.portfolio[asset]), 104, 115, TEXT, false);
		g.drawString(f, OfflineNotice.balance((long) vars.LRub + " LR"), 104, 128, MINT, false);
		g.drawString(f, label("portfolio"), 10, 128, MUTED, false);
		long total = 0;
		for (int i = 0; i < vars.portfolio.length; i++)
			total += (long) vars.portfolio[i] * Exchange.price(i, period);
		g.drawString(f, total + " LR", 10, 142, TEXT, false);
		g.fill(6, 26 + asset * 24, 8, 44 + asset * 24, MINT);
	}

	void paint(GuiGraphics g, Font f, Player player) {
		if (!loaded) {
			String art = player.getData(MinerpModVariables.PLAYER_VARIABLES).art;
			if (art.matches("[0-7]{256}"))
				for (int i = 0; i < 256; i++) pixels[i] = art.charAt(i) - '0';
			loaded = true;
		}
		for (int i = 0; i < pixels.length; i++) {
			int x = 16 + i % 16 * 9, y = 23 + i / 16 * 9;
			g.fill(x, y, x + 9, y + 9, COLORS[pixels[i]]);
		}
		for (int i = 0; i < COLORS.length; i++)
			UiStyle.drawPanel(g, 179 + i % 4 * 31, 32 + i / 4 * 27, 26, 22, COLORS[i], i == color ? MINT : 0xFF34445C);
		g.drawString(f, label("erase"), 180, 90, MUTED, false);
	}

	boolean stroke(int x, int y, int button) {
		if (x >= 16 && x < 160 && y >= 23 && y < 167) {
			pixels[(y - 23) / 9 * 16 + (x - 16) / 9] = button == 1 ? 0 : color;
			return true;
		}
		return false;
	}

	boolean paintClick(int x, int y, int button) {
		if (x >= 179 && x < 303 && y >= 32 && y < 86) {
			color = (x - 179) / 31 + (y - 32) / 27 * 4;
			return true;
		}
		return stroke(x, y, button);
	}

	void save() {
		StringBuilder data = new StringBuilder(256);
		for (int value : pixels) data.append(value);
		PacketDistributor.sendToServer(new LaptopActionMessage(22, data.toString()));
	}

	void clear() {
		java.util.Arrays.fill(pixels, 0);
	}

	void resetPairs() {
		cards.clear();
		for (int i = 0; i < 16; i++) cards.add(i % 8);
		Collections.shuffle(cards);
		java.util.Arrays.fill(matched, false);
		first = second = -1;
		delay = moves = 0;
	}

	void tick() {
		if (delay > 0 && --delay == 0) first = second = -1;
	}

	private int cross(int i) {
		int mask = 1 << i;
		if (i >= 4) mask |= 1 << (i - 4);
		if (i < 12) mask |= 1 << (i + 4);
		if (i % 4 > 0) mask |= 1 << (i - 1);
		if (i % 4 < 3) mask |= 1 << (i + 1);
		return mask;
	}

	void resetLights() {
		lights = 0;
		do {
			for (int i = 0; i < 16; i++) if (Math.random() < 0.5) lights ^= cross(i);
		} while (lights == 0);
	}

	boolean play(int x, int y, boolean pairs) {
		if (x < 16 || x >= 156 || y < 25 || y >= 165 || (x - 16) % 35 >= 32 || (y - 25) % 35 >= 32) return false;
		int i = (x - 16) / 35 + (y - 25) / 35 * 4;
		if (!pairs) {
			if (lights != 0) lights ^= cross(i);
		} else if (delay == 0 && !matched[i] && first != i) {
			if (first < 0) first = i;
			else {
				moves++;
				if (cards.get(first).equals(cards.get(i))) {
					matched[first] = matched[i] = true;
					first = -1;
				} else {
					second = i;
					delay = 15;
				}
			}
		}
		return true;
	}

	void game(GuiGraphics g, Font f, boolean pairs) {
		boolean won = pairs || lights == 0;
		for (int i = 0; i < 16; i++) {
			int x = 16 + i % 4 * 35, y = 25 + i / 4 * 35;
			boolean shown = pairs ? matched[i] || first == i || second == i : (lights & (1 << i)) != 0;
			if (pairs && !matched[i]) won = false;
			int bg = shown ? (pairs ? COLORS[cards.get(i)] : COLORS[4]) : 0xFF2C415E;
			UiStyle.drawPanel(g, x, y, 32, 32, bg, 0xFF6381A0);
			if (pairs) UiStyle.drawCenteredText(g, f, shown ? "" + (cards.get(i) + 1) : "?", x + 16, y + 12,
					shown && cards.get(i) != 1 ? 0xFF101A29 : TEXT);
		}
		g.drawWordWrap(f, label(won ? "won" : pairs ? "pairs_hint" : "lights_hint"), 172, 36, 132, TEXT);
		if (pairs) g.drawString(f, Component.translatable("gui.minerp.os.moves", moves), 172, 104, MINT, false);
	}
}
