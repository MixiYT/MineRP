package minerp.world.inventory;

import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.capabilities.Capabilities;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

import minerp.init.MinerpModMenus;

import java.util.function.Supplier;
import java.util.Map;
import java.util.HashMap;
import java.util.Collections;

public class BackpackMenu extends AbstractContainerMenu implements MinerpModMenus.MenuAccessor {
	public final Map<String, Object> menuState = new HashMap<>() {
		@Override
		public Object put(String key, Object value) {
			if (!this.containsKey(key) && this.size() >= 20)
				return null;
			return super.put(key, value);
		}
	};
	public final Level world;
	public final Player entity;
	public int x, y, z;
	private ContainerLevelAccess access = ContainerLevelAccess.NULL;
	private IItemHandler internal;
	private final Map<Integer, Slot> customSlots = new HashMap<>();
	public final boolean courier;
	private final int capacity;
	private int lockedSlot = -1;
	private boolean bound = false;
	private Supplier<Boolean> boundItemMatcher = null;
	private Entity boundEntity = null;
	private BlockEntity boundBlockEntity = null;

	public BackpackMenu(int id, Inventory inv, FriendlyByteBuf extraData) {
		this(id, inv, extraData, false);
	}

	public BackpackMenu(int id, Inventory inv, FriendlyByteBuf extraData, boolean courier) {
		super(courier ? MinerpModMenus.COURIER_BAG.get() : MinerpModMenus.BACKPACK.get(), id);
		this.courier = courier;
		this.capacity = courier ? 54 : 18;
		this.entity = inv.player;
		this.world = inv.player.level();
		this.internal = new ItemStackHandler(courier ? capacity : capacity + 1);
		BlockPos pos = null;
		if (extraData != null) {
			pos = extraData.readBlockPos();
			this.x = pos.getX();
			this.y = pos.getY();
			this.z = pos.getZ();
			access = ContainerLevelAccess.create(world, pos);
		}
		if (pos != null) {
			if (extraData.readableBytes() == 1) { // bound to item
				byte hand = extraData.readByte();
				if (hand == 0) lockedSlot = inv.selected;
				if (hand == 1) lockedSlot = 40;
				ItemStack itemstack = minerp.network.OpenAccessory.resolve(entity, hand, false);
				this.boundItemMatcher = () -> !itemstack.isEmpty() && itemstack == minerp.network.OpenAccessory.resolve(entity, hand, false);
				IItemHandler cap = itemstack.getCapability(Capabilities.ItemHandler.ITEM);
				// The client mirrors server slots, including reserved cells that reject manual insertion.
				if (!(courier && world.isClientSide()) && cap != null && cap.getSlots() == internal.getSlots()) {
					this.internal = cap;
					this.bound = true;
				}
			} else if (extraData.readableBytes() > 1) { // bound to entity
				extraData.readByte(); // drop padding
				boundEntity = world.getEntity(extraData.readVarInt());
				if (boundEntity != null) {
					IItemHandler cap = boundEntity.getCapability(Capabilities.ItemHandler.ENTITY);
					if (cap != null) {
						this.internal = cap;
						this.bound = true;
					}
				}
			} else { // might be bound to block
				boundBlockEntity = this.world.getBlockEntity(pos);
				if (boundBlockEntity instanceof BaseContainerBlockEntity baseContainerBlockEntity) {
					this.internal = new InvWrapper(baseContainerBlockEntity);
					this.bound = true;
				}
			}
		}
		// Existing small backpacks store their items at indices 1 through 18.
		int first = courier ? 0 : 1;
		int start = courier ? 18 : 32;
		int inventoryY = courier ? 139 : 81;
		for (int i = 0; i < capacity; i++) {
			int index = first + i;
			customSlots.put(index, addSlot(new SlotItemHandler(internal, index, 8 + i % 9 * 18, start + i / 9 * 18) {
				@Override public boolean mayPickup(Player player) {
					return minerp.data.Delivery.marker(getItem()).getInt("side") <= 1 && super.mayPickup(player);
				}
			}));
		}
		for (int row = 0; row < 3; row++)
			for (int col = 0; col < 9; col++)
				addSlot(new Slot(inv, col + (row + 1) * 9, 8 + col * 18, inventoryY + row * 18));
		for (int col = 0; col < 9; col++)
			addSlot(new Slot(inv, col, 8 + col * 18, inventoryY + 58));
	}

	private boolean locked(int index) {
		return index >= capacity && index < slots.size() && slots.get(index).getContainerSlot() == lockedSlot;
	}

	@Override
	public void clicked(int index, int button, ClickType type, Player player) {
		if (locked(index) || (type == ClickType.SWAP && button == lockedSlot)) return;
		super.clicked(index, button, type, player);
	}

	@Override
	public boolean stillValid(Player player) {
		if (this.bound) {
			if (this.boundItemMatcher != null)
				return this.boundItemMatcher.get();
			else if (this.boundBlockEntity != null)
				return AbstractContainerMenu.stillValid(this.access, player, this.boundBlockEntity.getBlockState().getBlock());
			else if (this.boundEntity != null)
				return this.boundEntity.isAlive();
		}
		return world.isClientSide();
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		if (locked(index)) return ItemStack.EMPTY;
		Slot slot = slots.get(index);
		if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
		ItemStack remaining = slot.getItem();
		ItemStack original = remaining.copy();
		if (index < capacity) {
			if (!moveItemStackTo(remaining, capacity, slots.size(), true)) return ItemStack.EMPTY;
		} else if (!moveItemStackTo(remaining, 0, capacity, false)) {
			int hotbar = capacity + 27;
			if (index < hotbar) {
				if (!moveItemStackTo(remaining, hotbar, slots.size(), true)) return ItemStack.EMPTY;
			} else if (!moveItemStackTo(remaining, capacity, hotbar, false)) return ItemStack.EMPTY;
		}
		slot.setByPlayer(remaining.isEmpty() ? ItemStack.EMPTY : remaining);
		slot.onTake(player, remaining);
		return original;
	}

	@Override
	protected boolean moveItemStackTo(ItemStack p_38904_, int p_38905_, int p_38906_, boolean p_38907_) {
		boolean flag = false;
		int i = p_38905_;
		if (p_38907_) {
			i = p_38906_ - 1;
		}
		if (p_38904_.isStackable()) {
			while (!p_38904_.isEmpty() && (p_38907_ ? i >= p_38905_ : i < p_38906_)) {
				Slot slot = this.slots.get(i);
				ItemStack itemstack = slot.getItem();
				if (slot.mayPlace(itemstack) && !itemstack.isEmpty() && ItemStack.isSameItemSameComponents(p_38904_, itemstack)) {
					int j = itemstack.getCount() + p_38904_.getCount();
					int k = slot.getMaxStackSize(itemstack);
					if (j <= k) {
						p_38904_.setCount(0);
						itemstack.setCount(j);
						slot.set(itemstack);
						flag = true;
					} else if (itemstack.getCount() < k) {
						p_38904_.shrink(k - itemstack.getCount());
						itemstack.setCount(k);
						slot.set(itemstack);
						flag = true;
					}
				}
				if (p_38907_) {
					i--;
				} else {
					i++;
				}
			}
		}
		if (!p_38904_.isEmpty()) {
			if (p_38907_) {
				i = p_38906_ - 1;
			} else {
				i = p_38905_;
			}
			while (p_38907_ ? i >= p_38905_ : i < p_38906_) {
				Slot slot1 = this.slots.get(i);
				ItemStack itemstack1 = slot1.getItem();
				if (itemstack1.isEmpty() && slot1.mayPlace(p_38904_)) {
					int l = slot1.getMaxStackSize(p_38904_);
					slot1.setByPlayer(p_38904_.split(Math.min(p_38904_.getCount(), l)));
					slot1.setChanged();
					flag = true;
					break;
				}
				if (p_38907_) {
					i--;
				} else {
					i++;
				}
			}
		}
		return flag;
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
