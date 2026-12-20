package minerp.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

abstract class DeviceScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
	Screen app;
	private float scale;
	private int left,top,frameW,frameH;

	DeviceScreen(T menu, Inventory inv, Component title){super(menu,inv,title);}
	static boolean phone(){return Minecraft.getInstance().screen instanceof TelefonScreen;}
	static Screen current(){
		var screen=Minecraft.getInstance().screen;
		return screen instanceof DeviceScreen<?> d && d.app!=null?d.app:screen;
	}
	static void open(Screen child){
		var mc=Minecraft.getInstance();
		if(mc.screen instanceof DeviceScreen<?> d){
			d.app=child;
			d.layoutApp();
		} else mc.pushGuiLayer(child);
	}
	static void close(Screen child){
		var mc=Minecraft.getInstance();
		if(mc.screen instanceof DeviceScreen<?> d && d.app==child){
			d.app=null;
			d.setFocused(null);
		} else mc.popGuiLayer();
	}
	private void layoutApp(){
		boolean phone=this instanceof TelefonScreen;
		frameW=phone?148:320;
		frameH=phone?230:196;
		int w=phone?148:app instanceof AppStoreScreen?306:312;
		int h=app instanceof EnergyScreen || app instanceof FieldMapScreen || app instanceof MedicalScreen || app instanceof RackScreen || app instanceof MineJobsScreen?170:224;
		if(phone) h=206;
		else if(app instanceof AppStoreScreen) h=170;
		scale=Math.min(1f,Math.min(frameW/(float)w,(frameH-(phone?24:22))/(float)h));
		left=(width-Math.round(w*scale))/2;
		top=(height-frameH)/2+(frameH-(phone?24:22)-Math.round(h*scale))/2;
		app.init(minecraft,w,h);
	}
	@Override public void resize(Minecraft mc,int w,int h){
		super.resize(mc,w,h);
		if(app!=null) layoutApp();
	}
	boolean renderApp(GuiGraphics g,int mx,int my,float dt){
		if(app==null) return false;
		int x=(width-frameW)/2,y=(height-frameH)/2;
		UiStyle.drawPanel(g,x-5,y-5,frameW+10,frameH+10,0xff090d16,0xff334155);
		g.fill(x,y,x+frameW,y+frameH,0xff101d2e);
		if(frameW==148){
			g.fill(0,0,width,height,0x99071327);
			UiStyle.drawPanel(g,x-6,y-6,160,242,0xff090d16,0xff334155);
			g.blit(net.minecraft.resources.ResourceLocation.parse("minerp:textures/screens/dsasd.png"),x+66,y+211,0,0,16,16,16,16);
		} else {
			UiStyle.drawPanel(g,x+2,y+2,316,170,0xff111827,0xff475569);
		}
		g.enableScissor(x,y,x+frameW,y+frameH-(frameW==148?24:22));
		g.pose().pushPose();
		g.pose().translate(left,top,0);
		g.pose().scale(scale,scale,1);
		app.render(g,(int)((mx-left)/scale),(int)((my-top)/scale),dt);
		g.pose().popPose();
		g.disableScissor();
		if(this instanceof NotebukScreenScreen desktop) desktop.drawAppControls(g,mx,my,dt);
		return true;
	}
	@Override public boolean mouseClicked(double x,double y,int b){
		if(app==null)return super.mouseClicked(x,y,b);
		int dx=(int)x-(width-frameW)/2,dy=(int)y-(height-frameH)/2;
		if(this instanceof NotebukScreenScreen desktop && desktop.clickAppControls(x,y,b)) return true;
		if(frameW==148 && dx>=0 && dx<148 && dy>=206 && dy<230){app.onClose();return true;}
		app.mouseClicked((x-left)/scale,(y-top)/scale,b);return true;
	}
	@Override public boolean mouseReleased(double x,double y,int b){
		if(app==null)return super.mouseReleased(x,y,b);
		app.mouseReleased((x-left)/scale,(y-top)/scale,b);return true;
	}
	@Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
		if(app==null)return super.mouseDragged(x,y,b,dx,dy);
		app.mouseDragged((x-left)/scale,(y-top)/scale,b,dx/scale,dy/scale);return true;
	}
	@Override public boolean mouseScrolled(double x,double y,double dx,double dy){
		if(app==null)return super.mouseScrolled(x,y,dx,dy);
		app.mouseScrolled((x-left)/scale,(y-top)/scale,dx,dy);return true;
	}
	@Override public boolean charTyped(char c,int mods){
		if(app==null)return super.charTyped(c,mods);
		app.charTyped(c,mods);return true;
	}
	@Override public boolean keyReleased(int key,int scan,int mods){
		if(app==null)return super.keyReleased(key,scan,mods);
		app.keyReleased(key,scan,mods);return true;
	}
}
