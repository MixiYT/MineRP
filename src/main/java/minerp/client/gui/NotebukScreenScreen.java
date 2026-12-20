package minerp.client.gui;

import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.Util;

import minerp.world.inventory.NotebukScreenMenu;
import minerp.network.MinerpModVariables;
import minerp.network.LaptopSyncMessage;
import minerp.network.LaptopActionMessage;
import minerp.init.MinerpModScreens;

import java.net.URI;
import java.util.List;
import java.util.ArrayList;

public class NotebukScreenScreen extends DeviceScreen<NotebukScreenMenu> implements MinerpModScreens.ScreenAccessor {
	private enum AppWindow {
		DESKTOP, BROWSER, TGRAM, VPN, TIMER, CALC, NOTES, ROULETTE, BLACKJACK, EXCHANGE, PAINT, PAIRS, LIGHTS
	}

	enum BrowserPage {
		BANK("https://bank.mrp"),
		LAYZON("https://layzon.mrp"),
		MAPS("https://maps.mrp"),
		WIKI("https://wiki.mrp"),
		NEWS("https://news.mrp"),
		WEB("https://example.com");

		final String url;

		BrowserPage(String url) {
			this.url = url;
		}
	}

	private static final ResourceLocation ICON_BROWSER = ResourceLocation.parse("minerp:textures/screens/app_browser.png");
	private static final ResourceLocation ICON_TGRAM = ResourceLocation.parse("minerp:textures/screens/app_tgram.png");
	private static final ResourceLocation ICON_VPN = ResourceLocation.parse("minerp:textures/screens/app_vpn.png");
	private static final ResourceLocation ICON_TIMER = ResourceLocation.parse("minerp:textures/screens/app_timer.png");
	private static final ResourceLocation ICON_MAPS = ResourceLocation.parse("minerp:textures/screens/app_maps.png");
	private static final ResourceLocation ICON_CALC = ResourceLocation.parse("minerp:textures/screens/app_calc.png");
	private static final ResourceLocation ICON_NOTES = ResourceLocation.parse("minerp:textures/screens/app_notes.png");
	private static final ResourceLocation ICON_ROULETTE = ResourceLocation.parse("minerp:textures/screens/app_roulette.png");
	private static final ResourceLocation ICON_BLACKJACK = ResourceLocation.parse("minerp:textures/screens/app_blackjack.png");

	private final Player entity;
	private AppWindow activeWindow = AppWindow.DESKTOP;
	private BrowserPage browserPage = BrowserPage.BANK;
	private final java.util.Deque<BrowserPage> recentPages = new java.util.ArrayDeque<>();

	private LaptopSites sites;

	// Network ping / loading state
	private int netLoadTicks = 0;
	private boolean netWillFail = false;
	private boolean netLoadFailed = false;
	private int netLoadDisplayPing = 30;
	private Button netRefreshBtn;
	private final java.util.Random netRng = new java.util.Random();

	// Real Web Viewer state
	private volatile boolean webLoading = false;
	private volatile String webCurrentUrl = "https://example.com";
	private volatile String webTitle = "example.com";
	private volatile String webBody = "";
	private int webScrollLine = 0;

	// TGram state
	private int tgramChannelIdx = 0;
	private boolean tgramCreateMode = false;
	private final List<Button> tgramChannelBtns = new ArrayList<>();
	private final List<Button> tgramEmojiBtns = new ArrayList<>();
	private EditBox tgramMsgInput;
	private EditBox tgramNewNameInput;
	private EditBox tgramMembersInput;

	// Browser state
	private EditBox addressBar;
	private Button vpnUnblockBtn;

	// Timer state
	private int timerSeconds = 60;
	private boolean timerRunning = false;
	private int tickAccum = 0;

	// Calc state
	private String calcExpr = "0";
	private double calcAcc = 0;
	private String calcOp = "";
	private boolean calcReset = true;

	// Notes & Casino state
	private EditBox notesInput;
	private EditBox rouletteBetInput;
	private EditBox bjBetInput;
	private boolean rouletteMpMode = false;
	private Button rouletteSpinTableBtn;
	private int lastSeenSpinId = -1;
	private int rouletteAnimTicks = 0;
	private float rouletteStartOffset = 0f;
	private float rouletteTargetOffset = 0f;
	private float rouletteCurrentOffset = 0f;
	private int lastTickTile = -1;

	private static final int[] ROULETTE_WHEEL = {
			0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10,
			5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26
	};

	private static boolean isRouletteRed(int n) {
		return n == 1 || n == 3 || n == 5 || n == 7 || n == 9 || n == 12 || n == 14 || n == 16 || n == 18
				|| n == 19 || n == 21 || n == 23 || n == 25 || n == 27 || n == 30 || n == 32 || n == 34 || n == 36;
	}

	private static int wheelIndexOf(int num) {
		for (int i = 0; i < ROULETTE_WHEEL.length; i++) {
			if (ROULETTE_WHEEL[i] == num)
				return i;
		}
		return 0;
	}

	// Widget groups
	private final DesktopApps apps = new DesktopApps();
	private final java.util.Map<AppWindow, List<AbstractWidget>> appControls = new java.util.EnumMap<>(AppWindow.class);
	private AppWindow minimized;
	private Button restore;
	private static final int STORE = -1;
	private final java.util.SortedMap<Integer, ImageButton> desktopWidgets = new java.util.TreeMap<>();
	private int desktopColumns = 5;
	private final List<AbstractWidget> windowChromeWidgets = new ArrayList<>();
	private final List<AbstractWidget> browserChromeWidgets = new ArrayList<>();
	private final List<AbstractWidget> browserWebWidgets = new ArrayList<>();
	private final List<AbstractWidget> tgramWidgets = new ArrayList<>();
	private final List<AbstractWidget> tgramCreateWidgets = new ArrayList<>();
	private final List<AbstractWidget> vpnWidgets = new ArrayList<>();
	private final List<AbstractWidget> timerWidgets = new ArrayList<>();
	private final List<AbstractWidget> calcWidgets = new ArrayList<>();
	private final List<AbstractWidget> notesWidgets = new ArrayList<>();
	private final List<AbstractWidget> rouletteWidgets = new ArrayList<>();
	private final List<AbstractWidget> blackjackWidgets = new ArrayList<>();

	public NotebukScreenScreen(NotebukScreenMenu container, Inventory inventory, Component text) {
		super(container, inventory, text);
		this.entity = container.entity;
		this.imageWidth = 320;
		this.imageHeight = 196;
	}

	@Override
	public void updateMenuState(int elementType, String name, Object elementState) {
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
		if(renderApp(guiGraphics,mouseX,mouseY,partialTicks)) return;
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		UiStyle.drawPanel(guiGraphics, this.leftPos - 4, this.topPos - 4, this.imageWidth + 8, this.imageHeight + 8, 0xFF090D16, 0xFF334155);
		guiGraphics.fillGradient(leftPos, topPos, leftPos + imageWidth, topPos + 174, 0xFF194263, 0xFF09192E);

		if (activeWindow != AppWindow.DESKTOP) {
			int winBg = switch (activeWindow) {
				case NOTES -> 0xFFFEF9C3;
				case ROULETTE -> 0xFF064E3B;
				case BLACKJACK -> 0xFF052E16;
				default -> 0xFF111827;
			};
			int barCol = switch (activeWindow) {
				case TGRAM -> 0xFF0284C7;
				case VPN -> 0xFF065F46;
				case TIMER -> 0xFFC2410C;
				case CALC -> 0xFF334155;
				case NOTES -> 0xFFD97706;
				case ROULETTE -> 0xFF991B1B;
				case BLACKJACK -> 0xFF78350F;
				default -> 0xFF1E293B;
			};
			UiStyle.drawPanel(guiGraphics, this.leftPos + 2, this.topPos + 2, this.imageWidth - 4, 170, winBg, 0xFF475569);
			guiGraphics.fill(this.leftPos + 3, this.topPos + 3, this.leftPos + this.imageWidth - 3, this.topPos + 17, barCol);
			if (activeWindow == AppWindow.ROULETTE) {
				renderRouletteStrip(guiGraphics, partialTicks);
			}
		}

		if (activeWindow == AppWindow.BROWSER) {
			boolean busy = netLoadTicks > 0 || netLoadFailed;
			guiGraphics.pose().pushPose();
			guiGraphics.pose().translate(leftPos, topPos, 0);
			guiGraphics.fill(3, 17, 317, 51, 0xFFE0E7F0);
			sites.background(guiGraphics, browserPage, busy);
			guiGraphics.pose().popPose();
			if (browserPage == BrowserPage.WEB && !busy) {
				guiGraphics.fill(leftPos + 3, topPos + 51, leftPos + 317, topPos + 66, 0xFF334155);
				if (ChromiumBridge.isAvailable())
					ChromiumBridge.render(guiGraphics, leftPos + 4, topPos + 67, 312, 102);
			}
		} else if (activeWindow == AppWindow.TGRAM) {
			UiStyle.drawPanel(guiGraphics, this.leftPos + 5, this.topPos + 20, 92, 148, 0xFF0F172A, 0xFF1E293B);
			UiStyle.drawPanel(guiGraphics, this.leftPos + 100, this.topPos + 20, 214, 148, 0xFF0B1320, 0xFF0284C7);
		} else if (activeWindow == AppWindow.CALC) {
			UiStyle.drawPanel(guiGraphics, this.leftPos + 72, this.topPos + 24, 176, 24, 0xFF1E293B, 0xFF475569);
		}

		UiStyle.drawPanel(guiGraphics, this.leftPos, this.topPos + 174, this.imageWidth, 22, 0xFF0B1120, 0xFF334155);
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		LaptopSyncMessage state = LaptopSyncMessage.CLIENT_STATE;
		String balStr = OfflineNotice.balance(String.format("%.0f LR", state.balance()));

		String timeStr=drawStatus(guiGraphics,state);
		if (activeWindow == AppWindow.DESKTOP)
			UiStyle.drawCenteredText(guiGraphics, font, balStr, 80, 150, 0xFF76E7B5);

		if (activeWindow == AppWindow.DESKTOP) {
			for(var entry:desktopWidgets.entrySet()){
				int id=entry.getKey();
				var btn=entry.getValue();
				if(!btn.visible) continue;
				String label=id==STORE?"Store":AppStoreScreen.names[id];
				UiStyle.drawCenteredText(guiGraphics,font,SiteButton.fit(font,label,320/desktopColumns-3),btn.getX()-leftPos+9,btn.getY()-topPos+20,UiStyle.TEXT_LIGHT);
			}
			return;
		}

		Component winTitle = switch (activeWindow) {
			case BROWSER -> Component.translatable("gui.minerp.laptop.home_title");
			case TGRAM -> Component.literal("TGram");
			case VPN -> Component.translatable("gui.minerp.laptop.vpn_title");
			case TIMER -> Component.translatable("gui.minerp.laptop.timer_title");
			case CALC -> Component.translatable("gui.minerp.calc.title");
			case NOTES -> Component.translatable("gui.minerp.notes.title");
			case ROULETTE -> Component.translatable("gui.minerp.os.roulette");
			case BLACKJACK -> Component.translatable("gui.minerp.os.blackjack");
			case PAIRS, LIGHTS, PAINT, EXCHANGE -> DesktopApps.label(activeWindow.name().toLowerCase(java.util.Locale.ROOT));
			default -> Component.empty();
		};
		guiGraphics.drawString(this.font, winTitle, 8, 6, UiStyle.TEXT_LIGHT, false);
		switch (activeWindow) {
			case EXCHANGE -> apps.market(guiGraphics, font, entity);
			case PAINT -> apps.paint(guiGraphics, font, entity);
			case PAIRS, LIGHTS -> apps.game(guiGraphics, font, activeWindow == AppWindow.PAIRS);
			default -> {}
		}

		if (isOnlineWindow(activeWindow) && (netLoadTicks > 0 || netLoadFailed)) {
			if (netLoadFailed) {
				UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.net.timeout", netLoadDisplayPing), 160, 82, 0xFFF87171);
			} else {
				UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.net.loading", netLoadDisplayPing), 160, 92, 0xFFFACC15);
			}
			return;
		}

		if (activeWindow == AppWindow.BROWSER) {
			renderBrowserLabels(guiGraphics, state, balStr, state.worldDayTime()/24000L+1, timeStr);
		} else if (activeWindow == AppWindow.TGRAM) {
			renderTgramLabels(guiGraphics, state);
		} else if (activeWindow == AppWindow.VPN) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.laptop.vpn_title"), 160, 34, UiStyle.TEXT_LIGHT);
			UiStyle.drawCenteredText(guiGraphics,font,Component.literal(PhoneVpnScreen.feedback()),160,73,0xffa5ebda);
			Component status = !state.vpnEnabled()
					? Component.translatable("gui.minerp.vpn.status_off")
					: state.vpnTier()==3 ? Component.literal("VPN · сервер игрока") : (state.vpnTier() == 2 ? Component.translatable("gui.minerp.vpn.status_paid") : Component.translatable("gui.minerp.vpn.status_free"));
			UiStyle.drawCenteredText(guiGraphics, this.font, status, 160, 58, state.vpnEnabled() ? 0xFF4ADE80 : 0xFFF87171);
		} else if (activeWindow == AppWindow.TIMER) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.laptop.timer_title"), 160, 34, UiStyle.TEXT_LIGHT);
			String formatted = String.format("%02d:%02d", timerSeconds / 60, timerSeconds % 60);
			UiStyle.drawCenteredText(guiGraphics, this.font, formatted, 160, 62, timerRunning ? 0xFF4ADE80 : 0xFFF8FAFC);
		} else if (activeWindow == AppWindow.CALC) {
			String disp = calcExpr.length() > 20 ? calcExpr.substring(0, 20) : calcExpr;
			int w = this.font.width(disp);
			guiGraphics.drawString(this.font, disp, 244 - w, 32, 0xFF86EFAC, false);
		} else if (activeWindow == AppWindow.NOTES) {
			String saved = entity.getData(MinerpModVariables.PLAYER_VARIABLES).NotesText;
			if (saved != null && !saved.isEmpty()) {
				var lines = this.font.split(Component.literal(saved), 296);
				for (int i = 0; i < Math.min(9, lines.size()); i++) {
					guiGraphics.drawString(this.font, lines.get(i), 10, 68 + i * 10, 0xFF78350F, false);
				}
			}
		} else if (activeWindow == AppWindow.ROULETTE) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.roulette.header", balStr), 160, 21, 0xFFFDE68A);
			if (rouletteMpMode) {
				String bets = state.rouletteMpBets();
				String line = bets.isEmpty() ? "-" : (bets.length() > 42 ? bets.substring(0, 42) + ".." : bets);
				guiGraphics.drawString(this.font, Component.translatable("gui.minerp.roulette.table_bets"), 12, 129, 0xFF94A3B8, false);
				guiGraphics.drawString(this.font, line, 12, 139, UiStyle.TEXT_LIGHT, false);
			}
			if (rouletteAnimTicks == 0 && !state.rouletteResult().isEmpty()) {
				UiStyle.drawCenteredText(guiGraphics, this.font, state.rouletteResult(), 160, 154, 0xFF4ADE80);
			}
		} else if (activeWindow == AppWindow.BLACKJACK) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.bj.header", balStr, state.bjBet() * 2L), 160, 22, 0xFFFDE68A);
			guiGraphics.drawString(this.font, state.bjHostInfo(), 12, 42, UiStyle.TEXT_LIGHT, false);
			guiGraphics.drawString(this.font, state.bjGuestInfo(), 12, 56, 0xFF38BDF8, false);
			if (!state.bjStatus().isEmpty()) {
				UiStyle.drawCenteredText(guiGraphics, this.font, state.bjStatus(), 160, 74, 0xFF4ADE80);
			}
		}
	}

	private void renderBrowserLabels(GuiGraphics guiGraphics, LaptopSyncMessage state, String balStr, long day, String timeStr) {
		if (state.vpnEnabled() && (browserPage == BrowserPage.BANK || browserPage == BrowserPage.LAYZON)) {
			renderVpnBlockedLabels(guiGraphics, browserPage == BrowserPage.BANK ? "LayBank" : "LayZon");
		} else if (browserPage != BrowserPage.WEB) {
			sites.draw(guiGraphics, entity, balStr, day, timeStr);
		} else {
			String hdr = SiteButton.fit(font, webTitle, 250);
			guiGraphics.drawString(this.font, hdr, 8, 55, UiStyle.TEXT_LIGHT, false);
			if (!ChromiumBridge.isAvailable()) {
				if (webLoading) {
					UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.browser.loading"), 160, 96, UiStyle.TEXT_MUTED);
				} else {
					List<FormattedCharSequence> wrapped = this.font.split(Component.literal(webBody), 286);
					int maxVis = 8;
					int maxScroll = Math.max(0, wrapped.size() - maxVis);
					webScrollLine = Math.max(0, Math.min(webScrollLine, maxScroll));
					for (int i = 0; i < maxVis && webScrollLine + i < wrapped.size(); i++) {
						guiGraphics.drawString(this.font, wrapped.get(webScrollLine + i), 8, 70 + i * 10, 0xFF0F172A, false);
					}
				}
			}
		}
	}

	private void renderTgramLabels(GuiGraphics guiGraphics, LaptopSyncMessage state) {
		guiGraphics.drawString(this.font, Component.translatable("gui.minerp.os.chats"), 10, 24, 0xFF38BDF8, false);
		var channels = state.tgramChannels();
		if (tgramCreateMode) {
			guiGraphics.drawString(this.font, Component.translatable("gui.minerp.tgram.new_chat"), 106, 26, UiStyle.TEXT_LIGHT, false);
			guiGraphics.drawString(this.font, Component.translatable("gui.minerp.tgram.members_hint"), 106, 68, 0xFF94A3B8, false);
		} else {
			String activeTitle = channels.isEmpty() ? "Global" : channels.get(tgramChannelIdx % channels.size()).title();
			guiGraphics.drawString(this.font, activeTitle, 106, 24, 0xFF38BDF8, false);
			List<String> msgs = channels.isEmpty() ? List.of() : channels.get(tgramChannelIdx % channels.size()).messages();
			UiStyle.drawWrappedTgramMessages(guiGraphics, this.font, msgs, 105, 38, 204, 92);
		}
	}

	private void renderVpnBlockedLabels(GuiGraphics guiGraphics, String siteName) {
		int textCol = 0xFF991B1B;
		int subCol = UiStyle.TEXT_DARK;
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.laptop.vpn_blocked_title", siteName), 160, 74, textCol);
		UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.laptop.vpn_blocked"), 160, 92, subCol);
	}

	@Override
	public void init() {
		super.init();
		desktopWidgets.clear();
		pinned.clear();
		appControls.clear();
		windowChromeWidgets.clear();
		browserChromeWidgets.clear();
		browserWebWidgets.clear();
		tgramWidgets.clear();
		tgramCreateWidgets.clear();
		tgramChannelBtns.clear();
		tgramEmojiBtns.clear();
		vpnWidgets.clear();
		timerWidgets.clear();
		calcWidgets.clear();
		notesWidgets.clear();
		rouletteWidgets.clear();
		blackjackWidgets.clear();

		// Desktop Icons
		addDesktopIcon(0, ICON_BROWSER, () -> openWindow(AppWindow.BROWSER));
		addDesktopIcon(1, ICON_TGRAM, () -> openWindow(AppWindow.TGRAM));
		addDesktopIcon(2, ICON_VPN, () -> openWindow(AppWindow.VPN));
		addDesktopIcon(3, ICON_TIMER, () -> openWindow(AppWindow.TIMER));
		addDesktopIcon(4, ICON_MAPS, () -> {
			if(minerp.MinerpMod.MILITARY) { FieldMapScreen.open(); return; }
			activeWindow = AppWindow.BROWSER;
			navigateBrowser(BrowserPage.MAPS);
		});
		addDesktopIcon(5, ICON_CALC, () -> openWindow(AppWindow.CALC));
		addDesktopIcon(6, ICON_NOTES, () -> {
			if (notesInput != null)
				notesInput.setValue(entity.getData(MinerpModVariables.PLAYER_VARIABLES).NotesText);
			openWindow(AppWindow.NOTES);
		});
		addDesktopIcon(7, ICON_ROULETTE, () -> openWindow(AppWindow.ROULETTE));
		addDesktopIcon(8, ICON_BLACKJACK, () -> openWindow(AppWindow.BLACKJACK));

		desktopApp(9, "app_exchange", () -> openWindow(AppWindow.EXCHANGE));
		desktopApp(10, "app_paint", () -> openWindow(AppWindow.PAINT));
		desktopApp(11, "app_pairs", () -> openWindow(AppWindow.PAIRS));
		desktopApp(12, "laybank", () -> shortcut(BrowserPage.BANK));
		desktopApp(13, "layzone", () -> shortcut(BrowserPage.LAYZON));
		desktopApp(14, "app_lights", () -> openWindow(AppWindow.LIGHTS));
		desktopApp(15,"rack",()->CivicScreen.ask("rack:open"));
		desktopApp(16,"delivery",()->DeliveryScreen.open("free"));
		desktopApp(17,"police",()->CivicScreen.ask("search|0|"));
		desktopApp(18,"minehome",HomeScreen::open);
		desktopApp(STORE,"store",()->AppStoreScreen.open(false,id->{
			updateVisibility();
			var icon=desktopWidgets.get(id);
			if(icon!=null && icon.visible) icon.onPress();
		}));
		desktopApp(minerp.data.AppLibrary.JOBS,"minejobs",MineJobsScreen::open);
		desktopApp(minerp.data.AppLibrary.HEALTH,"app_health",MedicalScreen::open);
		for (int i = 0; i < minerp.data.Exchange.SYMBOLS.size(); i++) {
			int index = i;
			control(AppWindow.EXCHANGE, Component.literal(minerp.data.Exchange.SYMBOLS.get(i)), 10, 26 + 24 * i, 84, () -> apps.select(index));
		}
		control(AppWindow.EXCHANGE, DesktopApps.label("buy"), 104, 144, 98, () -> apps.trade(entity, 1));
		control(AppWindow.EXCHANGE, DesktopApps.label("sell"), 208, 144, 98, () -> apps.trade(entity, -1));
		control(AppWindow.PAINT, DesktopApps.label("save_art"), 180, 111, 121, apps::save);
		control(AppWindow.PAINT, DesktopApps.label("clear_art"), 180, 136, 121, apps::clear);
		control(AppWindow.PAIRS, DesktopApps.label("restart"), 172, 136, 131, apps::resetPairs);
		control(AppWindow.LIGHTS, DesktopApps.label("restart"), 172, 136, 131, apps::resetLights);
		addTo(windowChromeWidgets, Button.builder(Component.literal("−"), b -> {
			minimized = activeWindow;
			openWindow(AppWindow.DESKTOP);
		}).bounds(leftPos + 281, topPos + 3, 15, 13).build());
		restore = addRenderableWidget(Button.builder(DesktopApps.label("resume"), b -> {
			AppWindow next = minimized;
			minimized = null;
			openWindow(next);
		}).bounds(leftPos + 175, topPos + 144, 130, 19).build());

		// Taskbar
		appClose=Button.builder(Component.literal("X"),e->DeviceScreen.close(app)).bounds(leftPos+300,topPos+3,15,13).build();
		startButton=this.addRenderableWidget(Button.builder(Component.translatable("gui.minerp.os.start"), e -> openWindow(AppWindow.DESKTOP)).bounds(this.leftPos + 4, this.topPos + 177, 38, 16).build());
		addTaskbarIcon(46, ICON_BROWSER, () -> openWindow(AppWindow.BROWSER));
		addTaskbarIcon(66, ICON_TGRAM, () -> openWindow(AppWindow.TGRAM));
		addTaskbarIcon(86, ICON_VPN, () -> openWindow(AppWindow.VPN));
		addTaskbarIcon(106, ICON_TIMER, () -> openWindow(AppWindow.TIMER));
		addTaskbarIcon(126, ICON_CALC, () -> openWindow(AppWindow.CALC));
		addTaskbarIcon(146, ICON_NOTES, () -> openWindow(AppWindow.NOTES));

		// Window Close [X]
		addTo(windowChromeWidgets, Button.builder(Component.literal("X"), e -> openWindow(AppWindow.DESKTOP)).bounds(this.leftPos + 300, this.topPos + 3, 15, 13).build());

		// Browser Chrome
		addTo(browserChromeWidgets, new SiteButton(font, Component.literal("←"), leftPos + 6, topPos + 20,
				16, 15, 0xFFFFFFFF, UiStyle.TEXT_DARK, UiStyle.ACCENT_BLUE, () -> {
					if (sites.back()) return;
					if (recentPages.isEmpty()) openWindow(AppWindow.DESKTOP);
					else visit(recentPages.pop());
				}));
		addTo(browserChromeWidgets, new SiteButton(font, Component.literal("↻"), leftPos + 24, topPos + 20,
				16, 15, 0xFFFFFFFF, UiStyle.TEXT_DARK, UiStyle.ACCENT_BLUE, () -> navigateBrowser(browserPage)));

		addressBar = new SiteField(font, leftPos + 42, topPos + 20, 242, 15, Component.literal("URL"), UiStyle.ACCENT_BLUE);
		addressBar.setMaxLength(128);
		addressBar.setValue(browserPage == BrowserPage.WEB ? webCurrentUrl : browserPage.url);
		addTo(browserChromeWidgets, addressBar);

		addTo(browserChromeWidgets, new SiteButton(font, Component.literal("→"), leftPos + 286, topPos + 20,
				28, 15, UiStyle.ACCENT_BLUE, UiStyle.TEXT_LIGHT, 0xFF19419B, this::navigateFromAddressBar));

		BrowserPage[] pages = BrowserPage.values();
		String[] bTabKeys = {
				"gui.minerp.browser.tab_bank",
				"gui.minerp.browser.tab_layzon",
				"gui.minerp.browser.tab_maps",
				"gui.minerp.browser.tab_wiki",
				"gui.minerp.browser.tab_news",
				"gui.minerp.browser.tab_web"
		};
		for (int i = 0; i < pages.length; i++) {
			final BrowserPage bp = pages[i];
			addTo(browserChromeWidgets, new SiteButton(font, Component.translatable(bTabKeys[i]), leftPos + 6 + i * 51, topPos + 37,
					50, 14, 0xFFF2F5FB, UiStyle.TEXT_DARK, 0xFF284979, () -> navigateBrowser(bp)).selected(() -> browserPage == bp));
		}

		if (sites == null) sites = new LaptopSites(font, entity.getName().getString());
		sites.init(leftPos, topPos, this::addRenderableWidget);

		netRefreshBtn = Button.builder(Component.translatable("gui.minerp.net.refresh"), e -> startNetworkLoad()).bounds(this.leftPos + 110, this.topPos + 102, 100, 20).build();
		this.addRenderableWidget(netRefreshBtn);

		// Browser -> Web controls (Open in OS, Scroll Up/Down)
		addTo(browserWebWidgets, Button.builder(Component.translatable("gui.minerp.browser.open_os"), e -> {
			try {
				URI uri = URI.create(WebFetcher.normalizeUrl(webCurrentUrl));
				if ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) {
					Util.getPlatform().openUri(uri);
				}
			} catch (Exception ignored) {
			}
		}).bounds(this.leftPos + 266, this.topPos + 52, 48, 13).build());
		addTo(browserWebWidgets, Button.builder(Component.literal("▲"), e -> webScrollLine = Math.max(0, webScrollLine - 3)).bounds(this.leftPos + 298, this.topPos + 70, 16, 16).build());
		addTo(browserWebWidgets, Button.builder(Component.literal("▼"), e -> webScrollLine += 3).bounds(this.leftPos + 298, this.topPos + 148, 16, 16).build());

		vpnUnblockBtn = Button.builder(Component.translatable("gui.minerp.laptop.vpn_disable_btn"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(0, ""))).bounds(this.leftPos + 96, this.topPos + 112, 128, 20).build();
		this.addRenderableWidget(vpnUnblockBtn);

		// TGram window
		for (int i = 0; i < 6; i++) {
			final int ci = i;
			Button cb = Button.builder(Component.literal(""), e -> {
				tgramChannelIdx = ci;
				tgramCreateMode = false;
				updateVisibility();
			}).bounds(this.leftPos + 8, this.topPos + 36 + i * 17, 86, 15).build();
			tgramChannelBtns.add(cb);
			this.addRenderableWidget(cb);
		}
		addTo(tgramWidgets, Button.builder(Component.translatable("gui.minerp.os.new_dm_grp"), e -> {
			tgramCreateMode = !tgramCreateMode;
			updateVisibility();
		}).bounds(this.leftPos + 8, this.topPos + 148, 86, 16).build());

		String[] emojis = {"☺", "♥", "★", "✓", "☀", "⚡", "♦"};
		for (int i = 0; i < emojis.length; i++) {
			final String em = emojis[i];
			Button eb = Button.builder(Component.literal(em), e -> {
				if (tgramMsgInput != null)
					tgramMsgInput.setValue(tgramMsgInput.getValue() + em);
			}).bounds(this.leftPos + 104 + i * 24, this.topPos + 132, 22, 13).build();
			tgramEmojiBtns.add(eb);
			this.addRenderableWidget(eb);
		}

		tgramMsgInput = new EditBox(this.font, this.leftPos + 104, this.topPos + 148, 152, 16, Component.translatable("gui.minerp.laptop.chat_hint"));
		tgramMsgInput.setHint(Component.translatable("gui.minerp.laptop.chat_hint"));
		tgramMsgInput.setMaxLength(100);
		addTo(tgramWidgets, tgramMsgInput);
		addTo(tgramWidgets, Button.builder(Component.translatable("gui.minerp.laptop.send_btn"), e -> sendTgram()).bounds(this.leftPos + 260, this.topPos + 148, 50, 16).build());

		tgramNewNameInput = new EditBox(this.font, this.leftPos + 106, this.topPos + 44, 200, 16, Component.translatable("gui.minerp.tgram.name_hint"));
		tgramNewNameInput.setHint(Component.translatable("gui.minerp.tgram.name_hint"));
		tgramNewNameInput.setMaxLength(24);
		addTo(tgramCreateWidgets, tgramNewNameInput);

		tgramMembersInput = new EditBox(this.font, this.leftPos + 106, this.topPos + 80, 200, 16, Component.translatable("gui.minerp.os.members"));
		tgramMembersInput.setMaxLength(64);
		addTo(tgramCreateWidgets, tgramMembersInput);

		addTo(tgramCreateWidgets, Button.builder(Component.translatable("gui.minerp.tgram.btn_dm"), e -> {
			String name = tgramNewNameInput.getValue().trim();
			if (!name.isEmpty()) {
				PacketDistributor.sendToServer(new LaptopActionMessage(9, name));
				tgramNewNameInput.setValue("");
				tgramCreateMode = false;
				updateVisibility();
			}
		}).bounds(this.leftPos + 106, this.topPos + 104, 96, 18).build());

		addTo(tgramCreateWidgets, Button.builder(Component.translatable("gui.minerp.tgram.btn_grp"), e -> {
			String name = tgramNewNameInput.getValue().trim();
			if (!name.isEmpty()) {
				PacketDistributor.sendToServer(new LaptopActionMessage(10, name + "|" + tgramMembersInput.getValue()));
				tgramNewNameInput.setValue("");
				tgramMembersInput.setValue("");
				tgramCreateMode = false;
				updateVisibility();
			}
		}).bounds(this.leftPos + 210, this.topPos + 104, 96, 18).build());

		// VPN window
		addTo(vpnWidgets, Button.builder(Component.literal("Сервер игрока · аренда "+minerp.data.ServerRacks.RENT_PRICE+" Lr/мес"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(23,""))).bounds(leftPos+18,topPos+87,284,20).build());
		addTo(vpnWidgets, Button.builder(Component.translatable("gui.minerp.vpn.btn_free"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(0, ""))).bounds(this.leftPos + 18, this.topPos + 116, 90, 20).build());
		addTo(vpnWidgets, Button.builder(Component.translatable("gui.minerp.vpn.btn_paid"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(8, ""))).bounds(this.leftPos + 114, this.topPos + 116, 102, 20).build());
		addTo(vpnWidgets, Button.builder(Component.translatable("gui.minerp.vpn.btn_off"), e -> {
			if (LaptopSyncMessage.CLIENT_STATE.vpnEnabled())
				PacketDistributor.sendToServer(new LaptopActionMessage(0, ""));
		}).bounds(this.leftPos + 222, this.topPos + 116, 80, 20).build());

		// Timer window
		addTo(timerWidgets, Button.builder(Component.literal("+10s"), e -> timerSeconds += 10).bounds(this.leftPos + 70, this.topPos + 96, 56, 18).build());
		addTo(timerWidgets, Button.builder(Component.literal("+1m"), e -> timerSeconds += 60).bounds(this.leftPos + 132, this.topPos + 96, 56, 18).build());
		addTo(timerWidgets, Button.builder(Component.literal("+5m"), e -> timerSeconds += 300).bounds(this.leftPos + 194, this.topPos + 96, 56, 18).build());
		addTo(timerWidgets, Button.builder(Component.translatable("gui.minerp.laptop.timer_toggle"), e -> timerRunning = !timerRunning).bounds(this.leftPos + 96, this.topPos + 122, 62, 18).build());
		addTo(timerWidgets, Button.builder(Component.translatable("gui.minerp.laptop.timer_reset"), e -> {
			timerRunning = false;
			timerSeconds = 60;
		}).bounds(this.leftPos + 162, this.topPos + 122, 62, 18).build());

		// Calc window
		String[][] keys = {{"7", "8", "9", "/"}, {"4", "5", "6", "*"}, {"1", "2", "3", "-"}, {"C", "0", "=", "+"}};
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 4; c++) {
				final String k = keys[r][c];
				addTo(calcWidgets, Button.builder(Component.literal(k), e -> onCalcKey(k)).bounds(this.leftPos + 72 + c * 45, this.topPos + 54 + r * 22, 41, 19).build());
			}
		}
		addTo(calcWidgets, Button.builder(Component.translatable("gui.minerp.calc.stacks"), e -> onCalcQuick(64)).bounds(this.leftPos + 72, this.topPos + 144, 86, 18).build());
		addTo(calcWidgets, Button.builder(Component.translatable("gui.minerp.calc.nether"), e -> onCalcQuick(0.125)).bounds(this.leftPos + 162, this.topPos + 144, 86, 18).build());

		// Notes window
		notesInput = new EditBox(this.font, this.leftPos + 10, this.topPos + 24, 240, 18, Component.translatable("gui.minerp.notes.hint"));
		notesInput.setHint(Component.translatable("gui.minerp.notes.hint"));
		notesInput.setMaxLength(200);
		addTo(notesWidgets, notesInput);
		addTo(notesWidgets, Button.builder(Component.translatable("gui.minerp.postamat.rename_btn"), e -> {
			PacketDistributor.sendToServer(new LaptopActionMessage(12, notesInput.getValue()));
		}).bounds(this.leftPos + 254, this.topPos + 24, 56, 18).build());

		// Roulette window
		addTo(rouletteWidgets, Button.builder(Component.translatable("gui.minerp.roulette.solo"), e -> {
			rouletteMpMode = false;
			updateVisibility();
		}).bounds(this.leftPos + 12, this.topPos + 61, 56, 16).build());
		addTo(rouletteWidgets, Button.builder(Component.translatable("gui.minerp.roulette.multi"), e -> {
			rouletteMpMode = true;
			updateVisibility();
		}).bounds(this.leftPos + 70, this.topPos + 61, 84, 16).build());

		rouletteBetInput = new EditBox(this.font, this.leftPos + 158, this.topPos + 61, 76, 16, Component.translatable("gui.minerp.bankomats.amount_hint"));
		rouletteBetInput.setValue("100");
		rouletteBetInput.setMaxLength(9);
		rouletteBetInput.setFilter(s -> s.matches("\\d*"));
		addTo(rouletteWidgets, rouletteBetInput);

		addTo(rouletteWidgets, Button.builder(Component.literal("100"), e -> rouletteBetInput.setValue("100")).bounds(this.leftPos + 238, this.topPos + 61, 32, 16).build());
		addTo(rouletteWidgets, Button.builder(Component.literal("500"), e -> rouletteBetInput.setValue("500")).bounds(this.leftPos + 273, this.topPos + 61, 35, 16).build());

		addTo(rouletteWidgets, Button.builder(Component.translatable("gui.minerp.roulette.red"), e -> {
			int act = rouletteMpMode ? 19 : 13;
			PacketDistributor.sendToServer(new LaptopActionMessage(act, rouletteBetInput.getValue() + ":0"));
		}).bounds(this.leftPos + 12, this.topPos + 82, 96, 20).build());
		addTo(rouletteWidgets, Button.builder(Component.translatable("gui.minerp.roulette.black"), e -> {
			int act = rouletteMpMode ? 19 : 13;
			PacketDistributor.sendToServer(new LaptopActionMessage(act, rouletteBetInput.getValue() + ":1"));
		}).bounds(this.leftPos + 112, this.topPos + 82, 96, 20).build());
		addTo(rouletteWidgets, Button.builder(Component.translatable("gui.minerp.roulette.green"), e -> {
			int act = rouletteMpMode ? 19 : 13;
			PacketDistributor.sendToServer(new LaptopActionMessage(act, rouletteBetInput.getValue() + ":2"));
		}).bounds(this.leftPos + 212, this.topPos + 82, 96, 20).build());

		rouletteSpinTableBtn = Button.builder(Component.translatable("gui.minerp.roulette.spin_table"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(20, "")))
				.bounds(this.leftPos + 100, this.topPos + 106, 120, 18).build();
		addTo(rouletteWidgets, rouletteSpinTableBtn);

		// Blackjack PvP window
		bjBetInput = new EditBox(this.font, this.leftPos + 12, this.topPos + 92, 92, 16, Component.translatable("gui.minerp.bankomats.amount_hint"));
		bjBetInput.setValue("100");
		bjBetInput.setMaxLength(9);
		bjBetInput.setFilter(s -> s.matches("\\d*"));
		addTo(blackjackWidgets, bjBetInput);

		addTo(blackjackWidgets, Button.builder(Component.translatable("gui.minerp.bj.create"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(14, bjBetInput.getValue()))).bounds(this.leftPos + 110, this.topPos + 91, 96, 18).build());
		addTo(blackjackWidgets, Button.builder(Component.translatable("gui.minerp.bj.join"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(15, ""))).bounds(this.leftPos + 212, this.topPos + 91, 96, 18).build());
		addTo(blackjackWidgets, Button.builder(Component.translatable("gui.minerp.bj.hit"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(16, ""))).bounds(this.leftPos + 12, this.topPos + 118, 94, 20).build());
		addTo(blackjackWidgets, Button.builder(Component.translatable("gui.minerp.bj.stand"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(17, ""))).bounds(this.leftPos + 113, this.topPos + 118, 94, 20).build());
		addTo(blackjackWidgets, Button.builder(Component.translatable("gui.minerp.bj.cancel"), e -> PacketDistributor.sendToServer(new LaptopActionMessage(18, ""))).bounds(this.leftPos + 214, this.topPos + 118, 94, 20).build());

		updateVisibility();
	}

	private void loadWebPage(String rawUrl) {
		String url = WebFetcher.normalizeUrl(rawUrl);
		if (url.isEmpty())
			return;
		this.webCurrentUrl = url;
		this.webLoading = true;
		this.webScrollLine = 0;
		this.webTitle = url;
		if (this.addressBar != null)
			this.addressBar.setValue(url);
		if (ChromiumBridge.isAvailable()) {
			ChromiumBridge.openOrNavigate(url, 312, 102);
			this.webLoading = false;
			return;
		}
		WebFetcher.fetchAsync(url).thenAccept(res -> {
			this.webCurrentUrl = res.url();
			this.webTitle = res.title();
			this.webBody = res.body();
			this.webLoading = false;
		});
	}

	private void onCalcKey(String k) {
		if (k.equals("C")) {
			calcExpr = "0";
			calcAcc = 0;
			calcOp = "";
			calcReset = true;
		} else if (k.equals("+") || k.equals("-") || k.equals("*") || k.equals("/")) {
			try {
				calcAcc = Double.parseDouble(calcExpr);
			} catch (Exception ignored) {
			}
			calcOp = k;
			calcReset = true;
		} else if (k.equals("=")) {
			try {
				double cur = Double.parseDouble(calcExpr);
				double res = switch (calcOp) {
					case "+" -> calcAcc + cur;
					case "-" -> calcAcc - cur;
					case "*" -> calcAcc * cur;
					case "/" -> cur == 0 ? 0 : calcAcc / cur;
					default -> cur;
				};
				calcExpr = (res == (long) res) ? String.valueOf((long) res) : String.format("%.2f", res);
				calcOp = "";
				calcReset = true;
			} catch (Exception ignored) {
			}
		} else {
			if (calcReset || calcExpr.equals("0")) {
				calcExpr = k;
				calcReset = false;
			} else if (calcExpr.length() < 14) {
				calcExpr += k;
			}
		}
	}

	private void onCalcQuick(double mult) {
		try {
			double v = Double.parseDouble(calcExpr) * mult;
			calcExpr = (v == (long) v) ? String.valueOf((long) v) : String.format("%.2f", v);
			calcReset = true;
		} catch (Exception ignored) {
		}
	}

	private void shortcut(BrowserPage page) {
		activeWindow = AppWindow.BROWSER;
		navigateBrowser(page);
	}

	private void desktopApp(int id, String texture, Runnable click) {
		addDesktopIcon(id, ResourceLocation.parse("minerp:textures/screens/" + texture + ".png"), click);
	}

	private void control(AppWindow app, Component text, int x, int y, int width, Runnable action) {
		addTo(appControls.computeIfAbsent(app, key -> new ArrayList<>()),
				Button.builder(text, b -> action.run()).bounds(leftPos + x, topPos + y, width, 19).build());
	}


	private void addDesktopIcon(int id, ResourceLocation icon, Runnable onClick) {
		
		ImageButton btn=new ImageButton(leftPos,topPos,18,18,new WidgetSprites(icon,icon),e->onClick.run()){
			@Override public void renderWidget(GuiGraphics g,int mx,int my,float dt){
				if(isHoveredOrFocused()) g.fill(getX()-4,getY()-2,getX()+22,getY()+20,0x55ffffff);
				AppStoreScreen.icon(g,id,getX(),getY(),18);
			}
		};
		desktopWidgets.put(id,addRenderableWidget(btn));
	}

	private final List<ImageButton> pinned=new ArrayList<>();
	private String drawStatus(GuiGraphics guiGraphics,LaptopSyncMessage state) {
		long day = state.worldDayTime() / 24000L + 1L;
		long ticksInDay = (state.worldDayTime() + 6000L) % 24000L;
		int hour = (int) (ticksInDay / 1000L);
		int min = (int) ((ticksInDay % 1000L) * 60L / 1000L);
		String timeStr = String.format("%02d:%02d", hour, min);
		String clock = "D" + day + " " + timeStr;
		guiGraphics.drawString(this.font, clock, 314 - font.width(clock), 181, 0xFFCBD5E1, false);
		if(!this.menu.desktop) PhoneAppStyle.battery(guiGraphics,239,181,this.menu.battery.get());
		PhoneAppStyle.signal(guiGraphics,166,181);
		int ping = state.pingMs();
		int pingCol = ping < 80 ? 0xFF4ADE80 : (ping < 180 ? 0xFFFACC15 : 0xFFF87171);
		if (minerp.network.CitySignalPacket.bars==0) {
			guiGraphics.drawString(this.font, minerp.network.CitySignalPacket.jammed?"Помехи":"Нет сети",182,181,0xFFFBA06A,false);
		} else {
			guiGraphics.drawString(this.font, ping + "ms", 206, 181, pingCol, false);
			guiGraphics.drawString(this.font, state.vpnEnabled() ? "VPN" : "NET", 182, 181, state.vpnEnabled() ? 0xFF4ADE80 : 0xFF94A3B8, false);
		}
		return timeStr;
	}

	private Button startButton, appClose;

	void drawAppControls(GuiGraphics g,int mx,int my,float dt) {
		UiStyle.drawPanel(g,leftPos,topPos+174,imageWidth,22,0xff0b1120,0xff334155);
		g.pose().pushPose();
		g.pose().translate(leftPos,topPos,0);
		drawStatus(g,LaptopSyncMessage.CLIENT_STATE);
		g.pose().popPose();
		startButton.render(g,mx,my,dt);
		for(var icon:pinned) icon.render(g,mx,my,dt);
		appClose.render(g,mx,my,dt);
	}

	boolean clickAppControls(double x,double y,int button) {
		if(appClose.mouseClicked(x,y,button)) return true;
		if(y<topPos+174) return false;
		if(button==0) {
			if(startButton.isMouseOver(x,y)) DeviceScreen.close(app);
			else for(var icon:pinned) if(icon.isMouseOver(x,y)){
				DeviceScreen.close(app);
				icon.onPress();
				break;
			}
		}
		return true;
	}

	private void addTaskbarIcon(int xOff, ResourceLocation icon, Runnable onClick) {
		ImageButton btn = new ImageButton(this.leftPos + xOff, this.topPos + 177, 16, 16, new WidgetSprites(icon, icon), e -> onClick.run()) {
			@Override
			public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
				guiGraphics.blit(sprites.get(isActive(), isHoveredOrFocused()), getX(), getY(), 0, 0, width, height, width, height);
			}
		};
		pinned.add(btn);
		this.addRenderableWidget(btn);
	}

	private <T extends AbstractWidget> void addTo(List<AbstractWidget> group, T widget) {
		group.add(widget);
		this.addRenderableWidget(widget);
	}

	private boolean isOnlineWindow(AppWindow w) {
		return w == AppWindow.BROWSER || w == AppWindow.TGRAM || w == AppWindow.ROULETTE || w == AppWindow.BLACKJACK;
	}

	private void startNetworkLoad() {
		LaptopSyncMessage state = LaptopSyncMessage.CLIENT_STATE;
		int ping = Math.max(8, state.pingMs());
		netLoadDisplayPing = ping;
		netLoadFailed = false;
		netWillFail = false;

		if (state.vpnEnabled() && state.vpnTier() == 1) {
			// Free VPN: 200-300ms normally, occasional 1-5s lag spikes or connection timeout
			float r = netRng.nextFloat();
			if (r < 0.14f) {
				netLoadTicks = 25 + netRng.nextInt(30);
				netWillFail = true;
			} else if (r < 0.34f) {
				int lagMs = 1000 + netRng.nextInt(4001);
				netLoadDisplayPing = lagMs;
				netLoadTicks = Math.max(10, lagMs / 50);
			} else {
				netLoadTicks = Math.max(3, ping / 50);
			}
		} else if (state.vpnEnabled() && state.vpnTier() >= 2) {
			// Paid Pro VPN: stable intermediate latency
			netLoadTicks = Math.max(2, ping / 50);
		} else {
			// No VPN: fast, almost unnoticeable
			netLoadTicks = Math.max(1, ping / 50);
		}
		updateVisibility();
	}

	private void openWindow(AppWindow w) {
		if(minerp.MinerpMod.MILITARY && w!=AppWindow.DESKTOP && w!=AppWindow.VPN) return;
		setFocused(null);
		if (minimized == w) minimized = null;
		this.activeWindow = w;
		if (w != AppWindow.DESKTOP) {
			PacketDistributor.sendToServer(new LaptopActionMessage(2, ""));
		}
		if (isOnlineWindow(w)) {
			startNetworkLoad();
		} else {
			netLoadTicks = 0;
			netWillFail = false;
			netLoadFailed = false;
			updateVisibility();
		}
	}

	private void navigateBrowser(BrowserPage page) {
		if (page != browserPage) {
			if (recentPages.size() == 32) recentPages.removeLast();
			recentPages.push(browserPage);
		}
		visit(page);
	}

	private void visit(BrowserPage page) {
		setFocused(null);
		this.browserPage = page;
		if (page == BrowserPage.WEB) {
			loadWebPage(webCurrentUrl);
		} else {
			if (this.addressBar != null)
				this.addressBar.setValue(page.url);
			PacketDistributor.sendToServer(new LaptopActionMessage(2, ""));
		}
		startNetworkLoad();
	}

	private void navigateFromAddressBar() {
		String raw = addressBar.getValue().trim();
		String lower = raw.toLowerCase();
		if (lower.equals("layzon") || lower.contains("layzon.mrp"))
			navigateBrowser(BrowserPage.LAYZON);
		else if (lower.equals("bank") || lower.equals("laybank") || lower.contains("bank.mrp"))
			navigateBrowser(BrowserPage.BANK);
		else if (lower.equals("maps") || lower.contains("maps.mrp"))
			navigateBrowser(BrowserPage.MAPS);
		else if (lower.equals("wiki") || lower.contains("wiki.mrp"))
			navigateBrowser(BrowserPage.WIKI);
		else if (lower.equals("news") || lower.contains("news.mrp"))
			navigateBrowser(BrowserPage.NEWS);
		else {
			if (raw.isBlank()) return;
			webCurrentUrl = raw;
			navigateBrowser(BrowserPage.WEB);
		}
	}

	private void sendTgram() {
		if (tgramMsgInput == null)
			return;
		String msg = tgramMsgInput.getValue().trim();
		if (msg.isEmpty())
			return;
		var channels = LaptopSyncMessage.CLIENT_STATE.tgramChannels();
		String chId = channels.isEmpty() ? "global" : channels.get(tgramChannelIdx % channels.size()).id();
		if (!OfflineNotice.connected()) return;
		PacketDistributor.sendToServer(new LaptopActionMessage(1, chId + "|" + msg));
		tgramMsgInput.setValue("");
	}

	private void updateVisibility() {
		boolean vpn = LaptopSyncMessage.CLIENT_STATE.vpnEnabled();
		boolean netBusy = isOnlineWindow(activeWindow) && (netLoadTicks > 0 || netLoadFailed);
		int count=0;
		for(var entry:desktopWidgets.entrySet()){
			int id=entry.getKey();
			var button=entry.getValue();
			button.visible=activeWindow==AppWindow.DESKTOP && (id==STORE ? !minerp.MinerpMod.MILITARY : AppStoreScreen.has(id));
			if(button.visible) count++;
		}
		desktopColumns=count>20?6:5;
		int slot=0;
		for(var button:desktopWidgets.values()) if(button.visible) {
			int center=(2*(slot%desktopColumns)+1)*160/desktopColumns;
			button.setPosition(leftPos+center-9,topPos+5+35*(slot/desktopColumns));
			slot++;
		}
		for(int n=0,k=0;n<pinned.size();n++){
			var btn=pinned.get(n);
			btn.visible=AppStoreScreen.has(new int[]{0,1,2,3,5,6}[n]);
			if(btn.visible) btn.setX(leftPos+46+20*k++);
		}
		appControls.forEach((app, controls) -> setGroupVisible(controls, activeWindow == app));
		if (restore != null) restore.visible = activeWindow == AppWindow.DESKTOP && minimized != null;
		setGroupVisible(windowChromeWidgets, activeWindow != AppWindow.DESKTOP);
		setGroupVisible(browserChromeWidgets, activeWindow == AppWindow.BROWSER);
		setGroupVisible(browserWebWidgets, !netBusy && activeWindow == AppWindow.BROWSER && browserPage == BrowserPage.WEB);
		setGroupVisible(tgramWidgets, !netBusy && activeWindow == AppWindow.TGRAM);
		setGroupVisible(tgramCreateWidgets, !netBusy && activeWindow == AppWindow.TGRAM && tgramCreateMode);
		if (tgramMsgInput != null)
			tgramMsgInput.visible = !netBusy && activeWindow == AppWindow.TGRAM && !tgramCreateMode;
		for (Button eb : tgramEmojiBtns)
			eb.visible = !netBusy && activeWindow == AppWindow.TGRAM && !tgramCreateMode;
		setGroupVisible(vpnWidgets, activeWindow == AppWindow.VPN);
		setGroupVisible(timerWidgets, activeWindow == AppWindow.TIMER);
		setGroupVisible(calcWidgets, activeWindow == AppWindow.CALC);
		setGroupVisible(notesWidgets, activeWindow == AppWindow.NOTES);
		setGroupVisible(rouletteWidgets, !netBusy && activeWindow == AppWindow.ROULETTE);
		if (rouletteSpinTableBtn != null) {
			rouletteSpinTableBtn.visible = !netBusy && activeWindow == AppWindow.ROULETTE && rouletteMpMode;
		}
		setGroupVisible(blackjackWidgets, !netBusy && activeWindow == AppWindow.BLACKJACK);

		if (netRefreshBtn != null) {
			netRefreshBtn.visible = isOnlineWindow(activeWindow) && netLoadFailed;
		}
		if (vpnUnblockBtn != null) {
			vpnUnblockBtn.visible = !netBusy && activeWindow == AppWindow.BROWSER && vpn && (browserPage == BrowserPage.LAYZON || browserPage == BrowserPage.BANK);
		}
		boolean blocked = vpn && (browserPage == BrowserPage.LAYZON || browserPage == BrowserPage.BANK);
		if (sites != null) sites.update(!netBusy && !blocked && activeWindow == AppWindow.BROWSER ? browserPage : null);

		var channels = LaptopSyncMessage.CLIENT_STATE.tgramChannels();
		for (int i = 0; i < tgramChannelBtns.size(); i++) {
			Button cb = tgramChannelBtns.get(i);
			if (activeWindow == AppWindow.TGRAM && i < channels.size()) {
				cb.visible = true;
				String t = channels.get(i).title();
				if (t.length() > 13)
					t = t.substring(0, 13) + "..";
				cb.setMessage(Component.literal(t));
			} else {
				cb.visible = false;
			}
		}
	}

	private static void setGroupVisible(List<AbstractWidget> list, boolean visible) {
		for (AbstractWidget w : list)
			w.visible = visible;
	}

	@Override
	public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
		if(app!=null)return super.mouseDragged(x,y,button,dx,dy);
		if (activeWindow == AppWindow.PAINT && apps.stroke((int) x - leftPos, (int) y - topPos, button)) return true;
		return super.mouseDragged(x, y, button, dx, dy);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if(app!=null)return super.mouseClicked(mouseX,mouseY,button);
		int x = (int) mouseX - leftPos, y = (int) mouseY - topPos;
		if (activeWindow == AppWindow.PAINT && apps.paintClick(x, y, button)) return true;
		if ((activeWindow == AppWindow.PAIRS || activeWindow == AppWindow.LIGHTS) && button == 0
				&& apps.play(x, y, activeWindow == AppWindow.PAIRS)) return true;
		if (activeWindow == AppWindow.BROWSER && browserPage == BrowserPage.WEB && ChromiumBridge.isAvailable()) {
			int rx = (int) mouseX - (this.leftPos + 4);
			int ry = (int) mouseY - (this.topPos + 67);
			if (rx >= 0 && rx < 312 && ry >= 0 && ry < 102) {
				ChromiumBridge.mouseClicked(rx, ry, button);
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if(app!=null)return super.mouseReleased(mouseX,mouseY,button);
		if (activeWindow == AppWindow.BROWSER && browserPage == BrowserPage.WEB && ChromiumBridge.isAvailable()) {
			int rx = (int) mouseX - (this.leftPos + 4);
			int ry = (int) mouseY - (this.topPos + 67);
			if (rx >= 0 && rx < 312 && ry >= 0 && ry < 102) {
				ChromiumBridge.mouseReleased(rx, ry, button);
				return true;
			}
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		if (activeWindow == AppWindow.BROWSER && browserPage == BrowserPage.WEB && ChromiumBridge.isAvailable()) {
			int rx = (int) mouseX - (this.leftPos + 4);
			int ry = (int) mouseY - (this.topPos + 67);
			if (rx >= 0 && rx < 312 && ry >= 0 && ry < 102) {
				ChromiumBridge.mouseMoved(rx, ry);
			}
		}
		super.mouseMoved(mouseX, mouseY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if(app!=null)return super.mouseScrolled(mouseX,mouseY,scrollX,scrollY);
		if (activeWindow == AppWindow.BROWSER && mouseX >= leftPos + 3 && mouseX < leftPos + 317
				&& mouseY >= topPos + 51 && mouseY < topPos + 171 && scrollY != 0 && sites.scroll(scrollY < 0 ? 1 : -1))
			return true;
		if (activeWindow == AppWindow.BROWSER && browserPage == BrowserPage.WEB) {
			if (ChromiumBridge.isAvailable()) {
				ChromiumBridge.mouseScrolled((int) mouseX - (this.leftPos + 4), (int) mouseY - (this.topPos + 67), scrollY);
				return true;
			}
			webScrollLine = Math.max(0, webScrollLine + (scrollY < 0 ? 2 : -2));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void onClose() {
		ChromiumBridge.close();
		super.onClose();
	}

	private void renderRouletteStrip(GuiGraphics guiGraphics, float partialTicks) {
		int sx = this.leftPos + 12;
		int sy = this.topPos + 33;
		int sw = 296;
		int sh = 24;
		UiStyle.drawPanel(guiGraphics, sx - 1, sy - 1, sw + 2, sh + 2, 0xFF0F172A, 0xFFF59E0B);

		float displayOffset = rouletteCurrentOffset;
		if (rouletteAnimTicks > 0) {
			float ticksLeft = Math.max(0f, rouletteAnimTicks - partialTicks);
			float t = 1.0f - (ticksLeft / 60.0f);
			float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
			displayOffset = rouletteStartOffset + (rouletteTargetOffset - rouletteStartOffset) * ease;
		}

		int tileW = 24;
		int centerX = sx + sw / 2;
		int centerIdx = (int) Math.floor(displayOffset);
		float frac = displayOffset - centerIdx;

		guiGraphics.enableScissor(sx, sy, sx + sw, sy + sh);
		for (int rel = -7; rel <= 7; rel++) {
			int wheelIdx = Math.floorMod(centerIdx + rel, ROULETTE_WHEEL.length);
			int num = ROULETTE_WHEEL[wheelIdx];
			int tileX = Math.round(centerX + (rel - frac) * tileW - tileW / 2.0f);
			int bg = num == 0 ? 0xFF15803D : (isRouletteRed(num) ? 0xFFB91C1C : 0xFF1E293B);
			guiGraphics.fill(tileX + 1, sy + 2, tileX + tileW - 1, sy + sh - 2, bg);
			String numStr = String.valueOf(num);
			int tw = this.font.width(numStr);
			guiGraphics.drawString(this.font, numStr, tileX + (tileW - tw) / 2, sy + 8, 0xFFFFFFFF, false);
		}
		guiGraphics.disableScissor();

		// Golden center pointer
		guiGraphics.fill(centerX - 1, sy - 2, centerX + 1, sy + sh + 2, 0xFFFACC15);
		guiGraphics.fill(centerX - 4, sy - 2, centerX + 4, sy + 1, 0xFFFACC15);
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if(app!=null){app.tick();return;}
		apps.tick();
		if (netLoadTicks > 0) {
			netLoadTicks--;
			if (netLoadTicks == 0 && netWillFail) {
				netLoadFailed = true;
				netWillFail = false;
			}
		}
		updateVisibility();
		LaptopSyncMessage state = LaptopSyncMessage.CLIENT_STATE;
		if (state.rouletteSpinId() != lastSeenSpinId) {
			if (lastSeenSpinId >= 0 && activeWindow == AppWindow.ROULETTE) {
				int targetIdx = wheelIndexOf(state.rouletteRoll());
				rouletteStartOffset = rouletteCurrentOffset % ROULETTE_WHEEL.length;
				if (rouletteStartOffset < 0)
					rouletteStartOffset += ROULETTE_WHEEL.length;
				rouletteTargetOffset = ROULETTE_WHEEL.length * 2.0f + targetIdx;
				rouletteAnimTicks = 60;
				lastTickTile = -1;
			} else {
				rouletteCurrentOffset = wheelIndexOf(state.rouletteRoll());
			}
			lastSeenSpinId = state.rouletteSpinId();
		}
		if (rouletteAnimTicks > 0) {
			rouletteAnimTicks--;
			float t = 1.0f - (rouletteAnimTicks / 60.0f);
			float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
			rouletteCurrentOffset = rouletteStartOffset + (rouletteTargetOffset - rouletteStartOffset) * ease;
			int curTile = Math.floorMod(Math.round(rouletteCurrentOffset), ROULETTE_WHEEL.length);
			if (curTile != lastTickTile) {
				lastTickTile = curTile;
				if (this.minecraft != null && this.minecraft.player != null) {
					this.minecraft.player.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.4f, 1.3f);
				}
			}
			if (rouletteAnimTicks == 0 && this.minecraft != null && this.minecraft.player != null) {
				this.minecraft.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8f, 1.1f);
			}
		}
		if (timerRunning) {
			tickAccum++;
			if (tickAccum >= 20) {
				tickAccum = 0;
				if (timerSeconds > 0)
					timerSeconds--;
				if (timerSeconds == 0) {
					timerRunning = false;
					if (this.minecraft != null && this.minecraft.player != null) {
						this.minecraft.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 1.2f);
					}
				}
			}
		}
	}

	@Override
	public boolean keyPressed(int key, int b, int c) {
		if(app!=null){app.keyPressed(key,b,c);return true;}
		if (key == 256) {
			onClose();
			return true;
		}
		if (minecraft.options.keyInventory.matches(key, b)) return true;
		if (key == 257 || key == 335) {
			if (addressBar != null && addressBar.visible && addressBar.isFocused()) {
				navigateFromAddressBar();
				return true;
			}
			if (tgramMsgInput != null && tgramMsgInput.isFocused()) {
				sendTgram();
				return true;
			}
		}
		if ((addressBar != null && addressBar.visible && addressBar.isFocused())
				|| (tgramMsgInput != null && tgramMsgInput.isFocused())
				|| (tgramNewNameInput != null && tgramNewNameInput.isFocused())
				|| (tgramMembersInput != null && tgramMembersInput.isFocused())
				|| sites.editing()
				|| (notesInput != null && notesInput.isFocused())
				|| (rouletteBetInput != null && rouletteBetInput.isFocused())
				|| (bjBetInput != null && bjBetInput.isFocused())) {
			return super.keyPressed(key, b, c) || true;
		}
		return super.keyPressed(key, b, c);
	}
}
