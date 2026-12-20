package minerp.world.inventory;

import net.neoforged.neoforge.items.ItemStackHandler;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

import minerp.init.MinerpModMenus;

import java.util.Map;
import java.util.HashMap;
import java.util.Collections;

public class NotebukScreenMenu extends AbstractContainerMenu implements MinerpModMenus.MenuAccessor {
	public final Map<String, Object> menuState = new HashMap<>() {
		@Override
		public Object put(String key, Object value) {
			if (!this.containsKey(key) && this.size() >= 1)
				return null;
			return super.put(key, value);
		}
	};
	public final net.minecraft.world.inventory.DataSlot battery=net.minecraft.world.inventory.DataSlot.standalone();
	public final Level world;
	public final Player entity;
	public int x, y, z;
	public boolean desktop;
	private ContainerLevelAccess access = ContainerLevelAccess.NULL;
	private final Map<Integer, Slot> customSlots = new HashMap<>();

	public NotebukScreenMenu(int id, Inventory inv, FriendlyByteBuf extraData) {
		super(MinerpModMenus.NOTEBUK_SCREEN.get(), id);
		this.entity = inv.player;
		battery.set(100);
		addDataSlot(battery);
		this.world = inv.player.level();
		BlockPos pos = null;
		if (extraData != null) {
			pos = extraData.readBlockPos();
			desktop=extraData.isReadable() && extraData.readBoolean();
			this.x = pos.getX();
			this.y = pos.getY();
			this.z = pos.getZ();
			access = ContainerLevelAccess.create(world, pos);
		}
	}

	@Override
	public boolean stillValid(Player player) {
		if(desktop) return player==entity && player.level()==world && access.evaluate((level,pos)->
				level.getBlockState(pos).is(minerp.init.MinerpModBlocks.DESKTOP_PC.get()) && player.canInteractWithBlock(pos,4.0)
						&& (!(level instanceof net.minecraft.server.level.ServerLevel server) || minerp.data.PowerGrid.poweredStable(server,pos)),false);
		return player == entity && access.evaluate((level, pos) ->
				level.getBlockState(pos).is(minerp.init.MinerpModBlocks.NOTE_BOUK.get())
						&& level.getBlockState(pos).getValue(minerp.block.NoteBoukBlock.OPEN)
						&& player.canInteractWithBlock(pos, 4.0)
						&& (!(level instanceof net.minecraft.server.level.ServerLevel server)
								|| level.getBlockEntity(pos) instanceof minerp.block.entity.LaptopBattery battery
									&& battery.charge>0), false);
	}

	@Override
	public ItemStack quickMoveStack(Player playerIn, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public Map<Integer, Slot> getSlots() {
		return Collections.unmodifiableMap(customSlots);
	}

	@Override
	public Map<String, Object> getMenuState() {
		return menuState;
	}
}