package minerp.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import minerp.AtmHelper;
import minerp.client.gui.NotebukScreenScreen.BrowserPage;
import minerp.network.LaptopActionMessage;
import minerp.network.LaptopSyncMessage;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import static minerp.network.LaptopActionMessage.LAYZON_CATALOG;

final class LaptopSites {
	private static final int PAPER = 0xFFFFFFFF, INK = 0xFF192637, SUB = 0xFF495C71, BLUE = 0xFF0759EA,
			PINK = 0xFFF20C70, GREEN = 0xFF087445, TINT = 0xFFE5EFFF, LINK = 0xFF2451A5;
	private enum Shop { CATALOG, CHECKOUT, ORDERS }
	private record Control(AbstractWidget widget, BrowserPage page, BooleanSupplier visible) {}
	private final List<Control> controls = new ArrayList<>();
	private final Font font;
	private final String user;
	private int left, top;
	private BrowserPage page;
	private Shop shop = Shop.CATALOG;
	private int product, tier = 2, orderOffset, topic, line, maxLine, mapOffset, contactOffset;
	private String lockerKey = "";
	private SiteButton locker, order, transfer, contacts;
	private EditBox target, amount;
	private boolean confirming;

	LaptopSites(Font font, String user) {
		this.font = font;
		this.user = user;
	}

	private static Component tr(String key, Object... args) {
		return Component.translatable("gui.minerp.site." + key, args);
	}

	private static LaptopSyncMessage state() {
		return LaptopSyncMessage.CLIENT_STATE;
	}

	private SiteButton button(BrowserPage page, BooleanSupplier visible, Component title, int x, int y, int w, int h,
			int bg, int ink, int accent, Runnable click) {
		var button = new SiteButton(font, title, left + x, top + y, w, h, bg, ink, accent, () -> {
			click.run();
			update(this.page);
		});
		controls.add(new Control(button, page, visible));
		return button;
	}

	void init(int left, int top, Consumer<AbstractWidget> register) {
		this.left = left;
		this.top = top;
		controls.clear();
		initShop();
		initBank();
		initWiki();
		for (Control control : controls) register.accept(control.widget());
	}

	boolean back() {
		if (page == BrowserPage.LAYZON && shop != Shop.CATALOG) {
			shop = Shop.CATALOG;
		} else if (page == BrowserPage.BANK && confirming) {
			confirming = false;
		} else return false;
		update(page);
		return true;
	}

	private void initShop() {
		var site = BrowserPage.LAYZON;
		button(site, () -> true, tr("catalog"), 76, 54, 55, 14, PAPER, BLUE, BLUE,
				() -> shop = Shop.CATALOG).selected(() -> shop == Shop.CATALOG);
		button(site, () -> true, tr("orders"), 134, 54, 57, 14, PAPER, BLUE, BLUE, () -> {
			shop = Shop.ORDERS;
			PacketDistributor.sendToServer(new LaptopActionMessage(2, ""));
		}).selected(() -> shop == Shop.ORDERS);
		for (int i = 0; i < LAYZON_CATALOG.size(); i++) {
			int index = i;
			var entry = LAYZON_CATALOG.get(i);
			var stack = entry.item().get().getDefaultInstance();
			var card = new SiteButton(font, tr("product" + index), left + 9 + i % 4 * 76, top + 73 + i / 4 * 48,
					74, 46, PAPER, INK, BLUE, () -> {
						product = index;
						shop = Shop.CHECKOUT;
						update(site);
					}) {
				@Override
				public void renderWidget(GuiGraphics g, int mx, int my, float ticks) {
					int x = getX(), y = getY();
					g.fill(x, y, x + 74, y + 46, PAPER);
					g.fill(x + 2, y + 2, x + 72, y + 22, isHoveredOrFocused() ? 0xFFDCEAFF : 0xFFF1F6FC);
					g.renderItem(stack, x + 29, y + 4);
					g.drawString(font, entry.price() + " LR", x + 4, y + 24, BLUE, false);
					g.drawString(font, fit(font, getMessage().getString(), 67), x + 4, y + 35, INK, false);
					if (isHoveredOrFocused()) g.renderOutline(x, y, 74, 46, BLUE);
				}
			};
			card.setTooltip(Tooltip.create(stack.getHoverName().copy().append(" • " + entry.price() + " LR")));
			controls.add(new Control(card, site, () -> shop == Shop.CATALOG));
		}
		BooleanSupplier checkout = () -> shop == Shop.CHECKOUT;
		locker = button(site, checkout, Component.empty(), 12, 118, 144, 18, TINT, BLUE, BLUE, this::nextLocker);
		for (int i = 0; i < 3; i++) {
			int speed = i;
			button(site, checkout, tr("speed" + i, LaptopActionMessage.deliveryFee(i)), 166, 87 + i * 18, 142, 16, TINT, BLUE, BLUE,
					() -> tier = speed).selected(() -> tier == speed);
		}
		order = button(site, checkout, Component.empty(), 166, 144, 142, 20, PINK, PAPER, 0xFFB31555, () -> {
			if (!canOrder()) return;
			if (!OfflineNotice.connected()) return;
			PacketDistributor.sendToServer(new LaptopActionMessage(3, product + ":" + tier + ":" + lockerKey));
			shop = Shop.ORDERS;
			orderOffset = 0;
		});
		button(site, () -> shop == Shop.ORDERS && orderOffset > 0, Component.literal("<"), 259, 75, 22, 14,
				TINT, BLUE, BLUE, () -> orderOffset -= 4);
		button(site, () -> shop == Shop.ORDERS && orderOffset + 4 < state().pendingOrders().size(),
				Component.literal(">"), 285, 75, 22, 14, TINT, BLUE, BLUE, () -> orderOffset += 4);
	}

	private long total() {
		return LAYZON_CATALOG.get(product).price() + LaptopActionMessage.deliveryFee(tier);
	}

	private boolean canOrder() {
		return !state().vpnEnabled() && state().balance() >= total()
				&& state().postamats().stream().anyMatch(post -> post.key().equals(lockerKey));
	}

	private void nextLocker() {
		var posts = state().postamats();
		for (int i = 0; i < posts.size(); i++) {
			if (posts.get(i).key().equals(lockerKey)) {
				lockerKey = posts.get((i + 1) % posts.size()).key();
				return;
			}
		}
	}

	private EditBox field(String key, int y, int length) {
		Component hint = tr(key);
		EditBox box = new SiteField(font, left + 154, top + y, 149, 16, hint, GREEN);
		box.setMaxLength(length);
		box.setHint(hint);
		box.setResponder(value -> confirming = false);
		controls.add(new Control(box, BrowserPage.BANK, () -> !confirming));
		return box;
	}

	private void initBank() {
		button(BrowserPage.BANK, () -> true, Component.literal("Штрафы"), 91, 52, 62, 16, GREEN, PAPER, GREEN, () -> CivicScreen.ask("bank|0|"));
		String oldName = target == null ? "" : target.getValue();
		String oldAmount = amount == null ? "" : amount.getValue();
		target = field("recipient", 89, 24);
		amount = field("amount", 110, 9);
		amount.setFilter(value -> value.matches("[0-9]*"));
		target.setValue(oldName);
		amount.setValue(oldAmount);
		contacts = button(BrowserPage.BANK, () -> !confirming, tr("choose"), 12, 143, 125, 19, 0xFFDAF5E5, GREEN, GREEN, () -> {
			var names = otherPlayers();
			if (!names.isEmpty()) target.setValue(names.get(contactOffset++ % names.size()));
		});
		transfer = button(BrowserPage.BANK, () -> true, tr("review"), 154, 143, 149, 19, GREEN, PAPER, 0xFF00A56A, () -> {
			if (!validTransfer()) return;
			if (!confirming) {
				confirming = true;
				return;
			}
			if (!OfflineNotice.connected()) return;
			PacketDistributor.sendToServer(new LaptopActionMessage(4, target.getValue().trim() + ":" + amount.getValue()));
			amount.setValue("");
			confirming = false;
		});
		button(BrowserPage.BANK, () -> confirming, tr("edit"), 12, 143, 125, 19, 0xFFDAF5E5, GREEN, GREEN, () -> confirming = false);
	}

	private List<String> otherPlayers() {
		return state().onlineNames().stream().filter(n -> !n.equalsIgnoreCase(user)).toList();
	}

	private boolean validTransfer() {
		long sum = AtmHelper.parsePositiveAmount(amount.getValue());
		return !state().vpnEnabled() && sum > 0 && sum <= state().balance()
				&& otherPlayers().stream().anyMatch(n -> n.equalsIgnoreCase(target.getValue().trim()));
	}

	private void initWiki() {
		for (int i = 0; i < 8; i++) {
			int index = i;
			var title = Component.translatable("gui.minerp.wiki.tab_" + i);
			button(BrowserPage.WIKI, () -> true, title, 7, 71 + i * 12, 84, 12, 0xFFF1F3F6, LINK, LINK, () -> {
				topic = index;
				line = 0;
			}).selected(() -> topic == index);
		}
		button(BrowserPage.WIKI, () -> line > 0, Component.literal("▲"), 300, 75, 13, 14, TINT, LINK, LINK, () -> line = Math.max(0, line - 4));
		button(BrowserPage.WIKI, () -> line < maxLine, Component.literal("▼"), 300, 151, 13, 14, TINT, LINK, LINK, () -> line += 4);
	}

	boolean editing() {
		return page == BrowserPage.BANK && !confirming && (target.isFocused() || amount.isFocused());
	}

	void update(BrowserPage current) {
		if (current != BrowserPage.BANK) confirming = false;
		page = current;
		if (page == BrowserPage.BANK) {
			contacts.active = !otherPlayers().isEmpty();
			transfer.active = validTransfer();
			transfer.setMessage(tr(confirming ? "send" : "review"));
		}
		if (page == BrowserPage.LAYZON) {
			var posts = state().postamats();
			var post = posts.stream().filter(p -> p.key().equals(lockerKey)).findFirst().orElse(posts.isEmpty() ? null : posts.getFirst());
			lockerKey = post == null ? "" : post.key();
			Component label = post == null ? Component.translatable("gui.minerp.postamat.none_short") : Component.literal(post.label());
			if (!locker.getMessage().equals(label)) {
				locker.setMessage(label);
				locker.setTooltip(Tooltip.create(label));
			}
			locker.active = !posts.isEmpty();
			order.active = canOrder();
			order.setMessage(tr("buy", total()));
			orderOffset = Math.min(orderOffset, Math.max(0, (state().pendingOrders().size() - 1) / 4 * 4));
		}
		for (Control control : controls) {
			var widget = control.widget();
			widget.visible = control.page() == page && control.visible().getAsBoolean();
			if (!widget.visible && widget.isFocused()) widget.setFocused(false);
		}
	}

	boolean scroll(int step) {
		if (page == BrowserPage.WIKI) line = Math.clamp(line + step * 2, 0, maxLine);
		else if (page == BrowserPage.MAPS) mapOffset = Math.clamp(mapOffset + step, 0, Math.max(0, state().visiblePlayers().size() - 5));
		else if (page == BrowserPage.LAYZON && shop == Shop.ORDERS) orderOffset = Math.max(0, orderOffset + step * 4);
		else return false;
		update(page);
		return true;
	}

	void background(GuiGraphics g, BrowserPage current, boolean busy) {
		g.fill(3, 51, 317, 171, PAPER);
		if (busy) {
			g.fill(3, 51, 317, 171, 0xFF152338);
			return;
		}
		switch (current) {
			case LAYZON -> {
				g.fill(3, 51, 317, 171, 0xFFE9EFF8);
				g.fill(3, 51, 317, 70, PAPER);
				if (shop == Shop.CHECKOUT) {
					g.fill(8, 73, 160, 167, PAPER);
					g.fill(162, 73, 312, 167, PAPER);
				}
			}
			case BANK -> {
				g.fill(3, 51, 317, 171, 0xFFEEF6F1);
				g.fill(3, 51, 317, 69, PAPER);
				g.fillGradient(11, 75, 139, 137, 0xFF0DA568, 0xFF00563F);
				g.fill(146, 73, 311, 167, PAPER);
				g.fill(14, 58, 24, 64, GREEN);
				g.fill(17, 55, 24, 60, 0xFF26B975);
				g.fill(20, 54, 25, 57, 0xFFB7DD39);
			}
			case WIKI -> {
				g.fill(3, 51, 94, 171, 0xFFF1F3F6);
				g.fill(94, 51, 95, 171, 0xFFCED3DC);
				g.fill(101, 69, 311, 70, 0xFFA8B0BD);
			}
			case MAPS -> {
				g.fill(3, 51, 317, 171, 0xFFF1F6FC);
				g.fill(9, 56, 151, 166, 0xFFDBEAE1);
				for (int x = 16; x < 151; x += 16) g.fill(x, 56, x + 1, 166, 0xFFC6DCCF);
				for (int y = 63; y < 166; y += 16) g.fill(9, y, 151, y + 1, 0xFFC6DCCF);
				g.fill(9, 111, 151, 112, 0xFF8FB6A1);
				g.fill(80, 56, 81, 166, 0xFF8FB6A1);
			}
			case NEWS -> {
				g.fill(3, 51, 317, 171, 0xFFFFFCF6);
				g.fill(10, 70, 310, 72, INK);
				g.fill(10, 73, 310, 74, INK);
				g.fill(195, 79, 196, 165, 0xFFD8D4CC);
			}
			default -> {}
		}
	}

	private void text(GuiGraphics g, String value, int x, int y, int width, int color) {
		g.drawString(font, SiteButton.fit(font, value, width), x, y, color, false);
	}

	void draw(GuiGraphics g, Player player, String balance, long day, String time) {
		if (page == null) return;
		switch (page) {
			case BANK -> drawBank(g, balance);
			case LAYZON -> drawShop(g, balance);
			case WIKI -> drawWiki(g);
			case MAPS -> drawMap(g, player);
			case NEWS -> drawNews(g, player, day, time, balance);
			default -> {}
		}
	}

	private void drawShop(GuiGraphics g, String balance) {
		g.drawString(font, Component.literal("LAY").withStyle(net.minecraft.ChatFormatting.BOLD), 12, 57, BLUE, false);
		g.drawString(font, Component.literal("ZON").withStyle(net.minecraft.ChatFormatting.BOLD), 33, 57, PINK, false);
		text(g, balance, 306 - Math.min(108, font.width(balance)), 57, 108, INK);
		if (shop == Shop.CHECKOUT) {
			var entry = LAYZON_CATALOG.get(product);
			var stack = entry.item().get().getDefaultInstance();
			g.renderItem(stack, 13, 80);
			text(g, stack.getHoverName().getString(), 34, 79, 120, INK);
			g.drawString(font, entry.price() + " LR", 34, 91, BLUE, false);
			g.drawString(font, tr("pickup"), 13, 107, SUB, false);
			g.drawString(font, tr("delivery"), 167, 77, INK, false);
			Component hint = state().postamats().isEmpty() ? tr("missing") : state().balance() < total()
					? tr("poor") : tr("fee", LaptopActionMessage.deliveryFee(tier));
			g.drawWordWrap(font, hint, 13, 143, 142, canOrder() ? SUB : 0xFFAE2155);
		} else if (shop == Shop.ORDERS) {
			List<String> orders = state().pendingOrders();
			g.drawString(font, tr("pending", orders.size()), 12, 78, INK, false);
			if (orders.isEmpty()) UiStyle.drawCenteredText(g, font, tr("empty"), 160, 121, SUB);
			for (int i = 0; i < 4 && orderOffset + i < orders.size(); i++) {
				int y = 93 + 18 * i;
				g.fill(10, y, 310, y + 16, PAPER);
				g.fill(10, y, 13, y + 16, BLUE);
				text(g, orders.get(orderOffset + i), 18, y + 4, 288, INK);
			}
		}
	}

	private void drawBank(GuiGraphics g, String balance) {
		g.drawString(font, Component.literal("LayBank").withStyle(net.minecraft.ChatFormatting.BOLD), 29, 56, GREEN, false);
		String name = user;
		text(g, name, 306 - Math.min(140, font.width(name)), 56, 140, SUB);
		g.drawString(font, tr("account"), 18, 83, PAPER, false);
		text(g, balance, 18, 101, 114, PAPER);
		g.fill(18, 118, 33, 128, 0xFFF4D38D);
		g.fill(18, 122, 33, 123, 0xFFAC8B51);
		g.fill(25, 118, 26, 128, 0xFFAC8B51);
		g.drawString(font, "Lay", 110, 120, PAPER, false);
		g.drawString(font, tr(confirming ? "check" : "transfer"), 154, 77, INK, false);
		if (confirming) {
			text(g, target.getValue().trim(), 154, 95, 146, SUB);
			g.drawString(font, amount.getValue() + " LR", 154, 112, GREEN, false);
		}
		if (AtmHelper.parsePositiveAmount(amount.getValue()) > state().balance())
			g.drawString(font, tr("poor"), 154, 131, 0xFFB02B30, false);
		else if (!target.getValue().isBlank() && otherPlayers().stream().noneMatch(n -> n.equalsIgnoreCase(target.getValue().trim())))
			g.drawString(font, tr("offline"), 154, 131, 0xFFB02B30, false);
	}

	private void drawWiki(GuiGraphics g) {
		g.drawString(font, Component.literal("MineWiki").withStyle(net.minecraft.ChatFormatting.BOLD), 11, 58, INK, false);
		String article = Component.translatable("gui.minerp.wiki.t" + topic + "_body").getString();
		int split = article.indexOf(": ");
		String heading = split < 0 ? Component.translatable("gui.minerp.wiki.tab_" + topic).getString() : article.substring(0, split);
		text(g, heading, 102, 58, 207, INK);
		var lines = font.split(Component.literal(split < 0 ? article : article.substring(split + 2)), 193);
		maxLine = Math.max(0, lines.size() - 9);
		line = Math.min(line, maxLine);
		for (int i = 0; i < 9 && line + i < lines.size(); i++)
			g.drawString(font, lines.get(line + i), 102, 76 + i * 10, INK, false);
		if (maxLine > 0) {
			g.fill(305, 92, 308, 148, 0xFFE0E6EE);
			int length = Math.max(6, 56 * 9 / lines.size());
			int y = 92 + (56 - length) * line / maxLine;
			g.fill(305, y, 308, y + length, LINK);
		}
	}

	private void drawMap(GuiGraphics g, Player player) {
		var players = state().visiblePlayers();
		mapOffset = Math.min(mapOffset, Math.max(0, players.size() - 5));
		for (var p : players) {
			int x = Math.clamp(80 + (p.x() - player.getBlockX()) / 8, 13, 146);
			int y = Math.clamp(111 + (p.z() - player.getBlockZ()) / 8, 60, 161);
			g.fill(x - 2, y - 2, x + 3, y + 3, GREEN);
		}
		g.fill(76, 107, 85, 116, PAPER);
		g.fill(77, 108, 84, 115, BLUE);
		g.drawString(font, "N", 78, 59, SUB, false);
		g.drawString(font, "LayMaps", 158, 57, BLUE, false);
		g.drawString(font, (players.isEmpty() ? 0 : mapOffset + 1) + "-" + Math.min(mapOffset + 5, players.size()) + "/" + players.size(), 255, 57, SUB, false);
		if (players.isEmpty()) g.drawWordWrap(font, Component.translatable("gui.minerp.laptop.maps_none"), 158, 82, 148, SUB);
		for (int i = 0; i < 5 && i + mapOffset < players.size(); i++) {
			var p = players.get(i + mapOffset);
			int y = 70 + i * 19;
			text(g, p.name(), 158, y, 150, INK);
			text(g, "X " + p.x() + "   Z " + p.z(), 158, y + 9, 150, SUB);
		}
	}

	private void drawNews(GuiGraphics g, Player player, long day, String time, String balance) {
		String key = player.level().isThundering() ? "thunder" : player.level().isRaining() ? "rain" : "clear";
		g.drawString(font, Component.literal("MineRP").withStyle(net.minecraft.ChatFormatting.BOLD), 11, 58, INK, false);
		g.drawString(font, "NEWS", 57, 58, 0xFFB62031, false);
		g.drawString(font, time, 277, 58, INK, false);
		g.drawString(font, Component.translatable("gui.minerp.news.day", day), 11, 81, INK, false);
		g.drawString(font, Component.translatable("gui.minerp.news.weather_" + key), 11, 95, 0xFFB62031, false);
		text(g, player.level().dimension().location().getPath(), 11, 109, 177, SUB);
		text(g, player.getBlockX() + " / " + player.getBlockY() + " / " + player.getBlockZ(), 11, 120, 177, INK);
		text(g, tr("logistics", state().postamats().size(), state().pendingOrders().size()).getString(), 11, 137, 177, SUB);
		text(g, balance + "  •  VPN " + (state().vpnEnabled() ? "ON" : "OFF"), 11, 152, 177, GREEN);
		text(g, tr("online", state().onlineNames().size()).getString(), 203, 81, 105, 0xFFB62031);
		var names = font.split(Component.literal(String.join(", ", state().onlineNames())), 106);
		for (int i = 0; i < Math.min(7, names.size()); i++)
			g.drawString(font, names.get(i), 203, 95 + i * 10, INK, false);
	}
}
