package minerp.client.gui;

import java.io.File;
import java.util.List;

import minerp.client.gui.NotebukScreenScreen.BrowserPage;
import minerp.network.LaptopSyncMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

// Include only in a dedicated test client's sources. Does not connect to a server.
@EventBusSubscriber(Dist.CLIENT)
public class SitePreview extends Screen {
	private int frame;
	private LaptopSites sites;
	private BrowserPage page;

	public SitePreview() {
		super(Component.literal("MineRP browser test"));
	}

	@SubscribeEvent
	public static void tick(ClientTickEvent.Post event) {
		var client = Minecraft.getInstance();
		if (client.screen instanceof TitleScreen && client.getOverlay() == null) client.setScreen(new SitePreview());
	}

	@Override
	protected void init() {
		LaptopSyncMessage.CLIENT_STATE = new LaptopSyncMessage(false, 0, 12450, 0, List.of(), List.of("Battery (3m 10s)"),
				List.of(), List.of(new LaptopSyncMessage.PostamatEntry("hub", "Центральный постамат")),
				List.of("MixGaming", "Sasha"), "", 0, 0, "", 0, 0, "", "", "", 20);
		sites = new LaptopSites(font, "MixGaming");
		sites.init(0, 0, this::addRenderableWidget);
	}

	private AbstractWidget widget(int x, int y) {
		return children().stream().map(w -> (AbstractWidget) w)
				.filter(w -> w.visible && x >= w.getX() && x < w.getX() + w.getWidth()
						&& y >= w.getY() && y < w.getY() + w.getHeight())
				.findFirst().orElseThrow(() -> new AssertionError("Missing control at " + x + ", " + y));
	}

	private void check(boolean ok) {
		if (!ok) throw new AssertionError("Browser check failed at frame " + frame);
	}

	@Override
	public void render(GuiGraphics g, int mx, int my, float dt) {
		frame++;
		page = frame <= 10 ? BrowserPage.LAYZON : frame <= 20 ? BrowserPage.BANK : BrowserPage.WIKI;
		sites.update(page);
		switch (frame) {
			case 6 -> {
				check(mouseClicked(23, 85, 0));
				check(widget(171, 148).getMessage().getString().contains("10 LR"));
				check(mouseClicked(199, 93, 0));
				check(widget(171, 148).getMessage().getString().contains("110 LR"));
			}
			case 11 -> {
				check(mouseClicked(33, 147, 0));
				check(((EditBox) widget(166, 96)).getValue().equals("Sasha"));
				check(mouseClicked(170, 114, 0));
				for (char c : "50000".toCharArray()) charTyped(c, 0);
				sites.update(page);
				check(!widget(171, 148).active);
				check(!mouseClicked(171, 148, 0));
				mouseClicked(226, 114, 0);
				keyPressed(259, 0, 0);
			}
			case 16 -> {
				check(widget(171, 148).active);
				check(mouseClicked(171, 148, 0));
				check(!sites.editing());
			}
			case 21 -> check(sites.scroll(1));
			case 26 -> check(mouseClicked(31, 98, 0));
		}
		g.fill(0, 0, width, height, 0xFF172335);
		sites.background(g, page, false);
		super.render(g, -1, -1, dt);
		sites.draw(g, null, "12450 LR", 1, "10:30");
		g.flush();
		if (frame % 5 == 0) {
			try (var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
				image.writeToFile(new File("preview" + frame + ".png"));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}
		if (frame >= 30) {
			System.out.println("Browser checks passed");
			minecraft.stop();
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int x, int y, float ticks) {}
}
