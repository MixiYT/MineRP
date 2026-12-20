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
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphics;

import minerp.world.inventory.TelefonMenu;
import minerp.procedures.ZonSelectProcedure;
import minerp.procedures.LrubProcedure;
import minerp.procedures.LdonwlProcedure;
import minerp.network.TelefonButtonMessage;
import minerp.network.MinerpModVariables;
import minerp.network.LaptopActionMessage;
import minerp.init.MinerpModScreens;

import java.util.List;
import java.util.ArrayList;
import com.mojang.blaze3d.systems.RenderSystem;

public class TelefonScreen extends DeviceScreen<TelefonMenu> implements MinerpModScreens.ScreenAccessor {
	private enum PhoneMode {
		HOME, CALC, NOTES
	}

	private final int x, y, z;
	private final Player entity;
	private PhoneMode mode = PhoneMode.HOME;

	private ImageButton btnMaps, btnMarket, btnBank, btnZon, btnVpn, btnTgram, btnCalc, btnNotes, btnPassport, btnDelivery, btnHomeApp, btnHealth;
	private final List<AbstractWidget> calcWidgets = new ArrayList<>();
	private final List<AbstractWidget> notesWidgets = new ArrayList<>();
	private EditBox notesInput;

	// Calculator state
	private String calcExpr = "0";
	private double calcAcc = 0;
	private String calcOp = "";
	private boolean calcReset = true;

	private static final ResourceLocation WALLPAPER = ResourceLocation.parse("minerp:textures/screens/snimok_ekrana_2025-07-27_123300.png");

	public TelefonScreen(TelefonMenu container, Inventory inventory, Component text) {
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
		if(renderApp(guiGraphics,mouseX,mouseY,partialTicks)) return;
		super.render(guiGraphics, mouseX, mouseY, partialTicks);
		this.renderTooltip(guiGraphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
		UiStyle.drawPanel(guiGraphics, this.leftPos - 6, this.topPos - 6, this.imageWidth + 12, this.imageHeight + 12, 0xFF090D16, 0xFF334155);
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		if (mode == PhoneMode.HOME) {
			guiGraphics.blit(WALLPAPER, this.leftPos, this.topPos, 0, 0, 148, 206, 148, 206);
			UiStyle.drawPanel(guiGraphics, this.leftPos + 6, this.topPos + 178, 136, 22, 0xCC0F172A, UiStyle.PANEL_BORDER);
		} else if (mode == PhoneMode.CALC) {
			guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 206, 0xFF0F172A);
			guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFF334155);
			UiStyle.drawPanel(guiGraphics, this.leftPos + 6, this.topPos + 24, 136, 28, 0xFF1E293B, 0xFF475569);
		} else if (mode == PhoneMode.NOTES) {
			guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 206, 0xFFFEF9C3);
			guiGraphics.fill(this.leftPos, this.topPos, this.leftPos + 148, this.topPos + 18, 0xFFD97706);
		}
		RenderSystem.disableBlend();
	}

	@Override
	protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (mode == PhoneMode.HOME) {
			PhoneAppStyle.battery(guiGraphics,14,185,this.menu.battery.get());
			PhoneAppStyle.signal(guiGraphics,121,185);
			if(btnMaps!=null) appLabel(guiGraphics,btnMaps,Component.literal("Карты"));
			appLabel(guiGraphics, btnMarket, Component.literal("Market"));
			appLabel(guiGraphics, btnBank, Component.literal("LayBank"));
			appLabel(guiGraphics, btnZon, Component.literal("LayZon"));
			appLabel(guiGraphics, btnVpn, Component.literal("VPN"));
			appLabel(guiGraphics, btnTgram, Component.literal("TGram"));
			appLabel(guiGraphics, btnHomeApp, Component.literal("Жильё"));
			appLabel(guiGraphics, btnDelivery, Component.literal("Курьер"));
			appLabel(guiGraphics, btnPassport, Component.literal("Паспорт"));
			appLabel(guiGraphics, btnHealth, Component.literal("Здоровье"));
			appLabel(guiGraphics, btnCalc, Component.translatable("gui.minerp.os.calc"));
			appLabel(guiGraphics, btnNotes, Component.translatable("gui.minerp.os.notes"));
			UiStyle.drawCenteredText(guiGraphics, this.font, OfflineNotice.balance(LrubProcedure.execute(entity)), 74, 185, 0xFF4ADE80);
		} else if (mode == PhoneMode.CALC) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.calc.title"), 74, 5, UiStyle.TEXT_LIGHT);
			String disp = calcExpr.length() > 16 ? calcExpr.substring(0, 16) : calcExpr;
			int w = this.font.width(disp);
			guiGraphics.drawString(this.font, disp, 138 - w, 34, 0xFF86EFAC, false);
		} else if (mode == PhoneMode.NOTES) {
			UiStyle.drawCenteredText(guiGraphics, this.font, Component.translatable("gui.minerp.notes.title"), 74, 5, UiStyle.TEXT_LIGHT);
			String saved = entity.getData(MinerpModVariables.PLAYER_VARIABLES).NotesText;
			if (saved != null && !saved.isEmpty()) {
				var lines = this.font.split(Component.literal(saved), 132);
				for (int i = 0; i < Math.min(8, lines.size()); i++) {
					guiGraphics.drawString(this.font, lines.get(i), 8, 72 + i * 10, 0xFF78350F, false);
				}
			}
		}
	}

	@Override
	public void init() {
		super.init();
		calcWidgets.clear();
		notesWidgets.clear();

		if(minerp.MinerpMod.MILITARY) btnMaps=addAppIcon(0,0,32,"app_maps.png","app_maps.png","Карты",FieldMapScreen::open);
		btnMarket = addAppIcon(0, 0, 32, "sdfsdfsfsdfs.png", "vyfvfvf.png", "gui.minerp.telefon.button_lay_market", () -> AppStoreScreen.open(true,id -> {
			updateVisibility();
			new ImageButton[]{btnBank,btnZon,btnVpn,btnTgram,btnCalc,btnNotes,btnPassport,btnDelivery,btnHomeApp}[id-19].onPress();
		}));
		btnBank = addAppIcon(0, 0, 32, "laybank.png", "laybankvybr.png", "gui.minerp.telefon.button_lay_bank", () -> PacketDistributor.sendToServer(new TelefonButtonMessage(1, this.x, this.y, this.z)));
		btnZon = addAppIcon(0, 0, 32, "layzone.png", "layzonevybr.png", "gui.minerp.telefon.button_layzon", () -> PacketDistributor.sendToServer(new TelefonButtonMessage(2, this.x, this.y, this.z)));

		btnVpn = addAppIcon(0, 0, 32, "app_vpn.png", "app_vpn.png", "gui.minerp.vpn.app_title", () -> PacketDistributor.sendToServer(new TelefonButtonMessage(3, this.x, this.y, this.z)));
		btnTgram = addAppIcon(0, 0, 32, "app_tgram.png", "app_tgram.png", "TGram", () -> PacketDistributor.sendToServer(new TelefonButtonMessage(4, this.x, this.y, this.z)));
		btnHomeApp = addAppIcon(0, 0, 32, "minehome.png", "minehome.png", "MineHome", HomeScreen::open);
		btnDelivery = addAppIcon(0, 0, 32, "delivery.png", "delivery.png", "MineDelivery", () -> DeliveryScreen.open("free"));
		btnPassport = addAppIcon(0, 0, 32, "passport.png", "passport.png", "Паспорт", () -> CivicScreen.ask("phone"));
		btnHealth = addAppIcon(0, 0, 32, "app_health.png", "app_health.png", "MineHealth", MedicalScreen::open);
		btnCalc = addAppIcon(0, 0, 32, "app_calc.png", "app_calc.png", "gui.minerp.calc.title", () -> {
			mode = PhoneMode.CALC;
			updateVisibility();
		});
		btnNotes = addAppIcon(0, 0, 32, "app_notes.png", "app_notes.png", "gui.minerp.notes.title", () -> {
			mode = PhoneMode.NOTES;
			if (notesInput != null)
				notesInput.setValue(entity.getData(MinerpModVariables.PLAYER_VARIABLES).NotesText);
			updateVisibility();
		});

		// Built-in Calculator buttons (4x4 grid)
		String[][] keys = {
				{"7", "8", "9", "/"},
				{"4", "5", "6", "*"},
				{"1", "2", "3", "-"},
				{"C", "0", "=", "+"}
		};
		for (int r = 0; r < 4; r++) {
			for (int c = 0; c < 4; c++) {
				final String k = keys[r][c];
				Button b = Button.builder(Component.literal(k), e -> onCalcKey(k)).bounds(this.leftPos + 8 + c * 34, this.topPos + 58 + r * 28, 30, 24).build();
				calcWidgets.add(b);
				this.addRenderableWidget(b);
			}
		}
		Button x64 = Button.builder(Component.literal("x64"), e -> onCalcQuick(64)).bounds(this.leftPos + 8, this.topPos + 172, 64, 20).build();
		Button div8 = Button.builder(Component.literal("/8"), e -> onCalcQuick(0.125)).bounds(this.leftPos + 76, this.topPos + 172, 64, 20).build();
		calcWidgets.add(x64);
		calcWidgets.add(div8);
		this.addRenderableWidget(x64);
		this.addRenderableWidget(div8);

		// Built-in Notes widgets
		notesInput = new EditBox(this.font, this.leftPos + 6, this.topPos + 24, 136, 18, Component.translatable("gui.minerp.notes.hint"));
		notesInput.setHint(Component.translatable("gui.minerp.notes.hint"));
		notesInput.setMaxLength(200);
		notesWidgets.add(notesInput);
		this.addRenderableWidget(notesInput);

		Button saveNotes = Button.builder(Component.translatable("gui.minerp.postamat.rename_btn"), e -> {
			PacketDistributor.sendToServer(new LaptopActionMessage(12, notesInput.getValue()));
		}).bounds(this.leftPos + 6, this.topPos + 46, 136, 18).build();
		notesWidgets.add(saveNotes);
		this.addRenderableWidget(saveNotes);

		// Home / Close button
		ImageButton home = new ImageButton(this.leftPos + 66, this.topPos + 211, 16, 16, new WidgetSprites(ResourceLocation.parse("minerp:textures/screens/dsasd.png"), ResourceLocation.parse("minerp:textures/screens/sdfsdfds.png")), e -> {
			if (mode != PhoneMode.HOME) {
				mode = PhoneMode.HOME;
				updateVisibility();
			} else {
				this.minecraft.player.closeContainer();
			}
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

	private void appLabel(GuiGraphics g, ImageButton button, Component label) {
		if (!button.visible)
			return;
		int center = button.getX() - leftPos + button.getWidth() / 2;
		int y = button.getY() - topPos + button.getHeight() + (minerp.MinerpMod.MILITARY?2:-9);
		int half = Math.min(22, font.width(label) / 2 + 2);
		g.fill(center - half, y - 1, center + half, y + 9, 0xCC0D192A);
		if (font.width(label) > half * 2)
			UiStyle.drawCenteredText(g, font, SiteButton.fit(font, label.getString(), half * 2), center, y, UiStyle.TEXT_LIGHT);
		else
			UiStyle.drawCenteredText(g, font, label, center, y, UiStyle.TEXT_LIGHT);
	}

	private ImageButton addAppIcon(int xOff, int yOff, int size, String tex, String hoverTex, String tooltipKey, Runnable action) {
		ImageButton btn = new ImageButton(this.leftPos + xOff, this.topPos + yOff, size, size,
				new WidgetSprites(ResourceLocation.parse("minerp:textures/screens/" + tex), ResourceLocation.parse("minerp:textures/screens/" + hoverTex)),
				e -> action.run()) {
			@Override
			public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
				if (this==btnMarket) AppStoreScreen.icon(guiGraphics,-2,getX(),getY(),width);
				else if (this.visible)
					guiGraphics.blit(sprites.get(isActive(), isHoveredOrFocused()), getX(), getY(), 0, 0, width, height, width, height);
			}
		};
		btn.setTooltip(Tooltip.create(tooltipKey.startsWith("gui.") ? Component.translatable(tooltipKey) : Component.literal(tooltipKey)));
		this.addRenderableWidget(btn);
		return btn;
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
			} else if (calcExpr.length() < 12) {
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

	private void updateVisibility() {
		boolean isHome = mode == PhoneMode.HOME;
		MinerpModVariables.PlayerVariables vars = entity.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (btnMarket != null)
			btnMarket.visible = isHome;
		if (btnBank != null)
			btnBank.visible = isHome && LdonwlProcedure.execute(entity);
		if (btnZon != null)
			btnZon.visible = isHome && ZonSelectProcedure.execute(entity);
		if (btnVpn != null)
			btnVpn.visible = isHome && vars.BuyVpn;
		if (btnTgram != null)
			btnTgram.visible = isHome && vars.BuyTgram;
		if (btnHomeApp != null) btnHomeApp.visible = isHome && AppStoreScreen.has(27);
		if (btnDelivery != null) btnDelivery.visible = isHome && AppStoreScreen.has(26);
		if (btnPassport != null) btnPassport.visible = isHome && AppStoreScreen.has(25);
		if (btnHealth != null) btnHealth.visible = isHome && AppStoreScreen.has(29);
		if (btnCalc != null)
			btnCalc.visible = isHome && AppStoreScreen.has(23);
		if (btnNotes != null)
			btnNotes.visible = isHome && AppStoreScreen.has(24);
		if(minerp.MinerpMod.MILITARY) {
			btnMarket.visible=btnBank.visible=btnZon.visible=btnTgram.visible=false;
			btnMaps.visible=btnVpn.visible=isHome;
		}
		if (isHome) {
			int index = 0;
			for (ImageButton app : new ImageButton[] {btnMaps, btnMarket, btnBank, btnZon, btnVpn, btnTgram, btnPassport, btnDelivery, btnHomeApp}) {
				if (app == null || !app.visible)
					continue;
				int size = 24;
				app.setWidth(size);
				app.setHeight(size);
				app.setPosition(leftPos + 12 + (32-size)/2 + index % 3 * 46, topPos + 14 + index / 3 * (size==24?42:52));
				index++;
			}
			int dock = 0;
			for (ImageButton app : new ImageButton[] {btnCalc, btnNotes, btnHealth}) {
				if (app == null || !app.visible)
					continue;
				app.setWidth(24);
				app.setHeight(24);
				app.setPosition(leftPos + 4 + dock * 30, topPos + 150);
				dock++;
			}
		}
		for (AbstractWidget w : calcWidgets)
			w.visible = mode == PhoneMode.CALC;
		for (AbstractWidget w : notesWidgets)
			w.visible = mode == PhoneMode.NOTES;
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if(app!=null){app.tick();return;}
		updateVisibility();
	}

	@Override
	public boolean keyPressed(int key, int b, int c) {
		if(app!=null){app.keyPressed(key,b,c);return true;}
		if (getFocused() instanceof EditBox input && input.visible && input.isFocused()
				&& minecraft.options.keyInventory.matches(key, b))
			return true;
		if (key == 256) {
			this.minecraft.player.closeContainer();
			return true;
		}
		if (notesInput != null && notesInput.isFocused()) {
			return super.keyPressed(key, b, c) || true;
		}
		return super.keyPressed(key, b, c);
	}
}
