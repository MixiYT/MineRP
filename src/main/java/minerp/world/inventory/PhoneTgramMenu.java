package minerp.world.inventory;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

import minerp.init.MinerpModMenus;

import java.util.Map;
import java.util.HashMap;
import java.util.Collections;

public class PhoneTgramMenu extends AbstractContainerMenu implements MinerpModMenus.MenuAccessor {
	public final Map<String, Object> menuState = new HashMap<>();
	public final Level world;
	public final Player entity;
	public int x, y, z;

	public PhoneTgramMenu(int id, Inventory inv, FriendlyByteBuf extraData) {
		super(MinerpModMenus.PHONE_TGRAM.get(), id);
		this.entity = inv.player;
		this.world = inv.player.level();
		if (extraData != null) {
			BlockPos pos = extraData.readBlockPos();
			this.x = pos.getX();
			this.y = pos.getY();
			this.z = pos.getZ();
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public Map<Integer, Slot> getSlots() {
		return Collections.emptyMap();
	}

	@Override
	public Map<String, Object> getMenuState() {
		return menuState;
	}
}
