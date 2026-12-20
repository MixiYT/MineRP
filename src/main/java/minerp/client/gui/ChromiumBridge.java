package minerp.client.gui;

import net.neoforged.fml.ModList;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.gui.GuiGraphics;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.systems.RenderSystem;

import org.joml.Matrix4f;
import java.lang.reflect.Method;

/**
 * Optional reflection-based bridge to MCEF (Chromium Embedded Framework for Minecraft 1.21.1 NeoForge).
 * If MCEF is installed in mods/, renders a live Chromium browser texture with full mouse/keyboard input.
 * If MCEF is not installed, gracefully reports unavailable so the built-in WebFetcher is used.
 */
public final class ChromiumBridge {
	private static Object browser;
	private static int lastW = 0;
	private static int lastH = 0;

	private ChromiumBridge() {
	}

	public static boolean isAvailable() {
		if (!ModList.get().isLoaded("mcef"))
			return false;
		try {
			Class<?> mcef = Class.forName("com.cinemamod.mcef.MCEF");
			Method isInit = mcef.getMethod("isInitialized");
			return Boolean.TRUE.equals(isInit.invoke(null));
		} catch (Throwable t) {
			return false;
		}
	}

	public static void openOrNavigate(String url, int width, int height) {
		if (!isAvailable())
			return;
		try {
			int bw = Math.max(320, width * 2);
			int bh = Math.max(200, height * 2);
			if (browser == null) {
				Class<?> mcef = Class.forName("com.cinemamod.mcef.MCEF");
				Method create = mcef.getMethod("createBrowser", String.class, boolean.class);
				browser = create.invoke(null, url, false);
				if (browser != null) {
					browser.getClass().getMethod("resize", int.class, int.class).invoke(browser, bw, bh);
					lastW = bw;
					lastH = bh;
				}
			} else {
				browser.getClass().getMethod("loadURL", String.class).invoke(browser, url);
				if (bw != lastW || bh != lastH) {
					browser.getClass().getMethod("resize", int.class, int.class).invoke(browser, bw, bh);
					lastW = bw;
					lastH = bh;
				}
			}
		} catch (Throwable ignored) {
		}
	}

	public static boolean render(GuiGraphics guiGraphics, int x, int y, int width, int height) {
		if (browser == null)
			return false;
		try {
			Object renderer = browser.getClass().getMethod("getRenderer").invoke(browser);
			int texId = (int) renderer.getClass().getMethod("getTextureID").invoke(renderer);
			if (texId <= 0)
				return false;

			RenderSystem.disableDepthTest();
			RenderSystem.setShader(GameRenderer::getPositionTexShader);
			RenderSystem.setShaderTexture(0, texId);
			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
			Matrix4f matrix = guiGraphics.pose().last().pose();
			BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
			bb.addVertex(matrix, x, y + height, 0).setUv(0.0F, 1.0F);
			bb.addVertex(matrix, x + width, y + height, 0).setUv(1.0F, 1.0F);
			bb.addVertex(matrix, x + width, y, 0).setUv(1.0F, 0.0F);
			bb.addVertex(matrix, x, y, 0).setUv(0.0F, 0.0F);
			BufferUploader.drawWithShader(bb.buildOrThrow());
			RenderSystem.enableDepthTest();
			return true;
		} catch (Throwable t) {
			return false;
		}
	}

	public static void mouseClicked(int relX, int relY, int button) {
		if (browser == null)
			return;
		try {
			browser.getClass().getMethod("sendMousePress", int.class, int.class, int.class).invoke(browser, relX * 2, relY * 2, button);
			browser.getClass().getMethod("setFocus", boolean.class).invoke(browser, true);
		} catch (Throwable ignored) {
		}
	}

	public static void mouseReleased(int relX, int relY, int button) {
		if (browser == null)
			return;
		try {
			browser.getClass().getMethod("sendMouseRelease", int.class, int.class, int.class).invoke(browser, relX * 2, relY * 2, button);
		} catch (Throwable ignored) {
		}
	}

	public static void mouseMoved(int relX, int relY) {
		if (browser == null)
			return;
		try {
			browser.getClass().getMethod("sendMouseMove", int.class, int.class).invoke(browser, relX * 2, relY * 2);
		} catch (Throwable ignored) {
		}
	}

	public static void mouseScrolled(int relX, int relY, double delta) {
		if (browser == null)
			return;
		try {
			browser.getClass().getMethod("sendMouseWheel", int.class, int.class, double.class, int.class).invoke(browser, relX * 2, relY * 2, delta, 0);
		} catch (Throwable ignored) {
		}
	}

	public static void close() {
		if (browser != null) {
			try {
				browser.getClass().getMethod("close").invoke(browser);
			} catch (Throwable ignored) {
			}
			browser = null;
		}
	}
}
