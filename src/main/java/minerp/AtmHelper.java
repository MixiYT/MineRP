package minerp;

import net.neoforged.neoforge.items.ItemHandlerHelper;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

import minerp.network.MinerpModVariables;
import minerp.init.MinerpModItems;

import java.util.List;
import java.util.function.Supplier;

public class AtmHelper {
	private record Denomination(Supplier<? extends Item> item, long value) {
	}

	private static final List<Denomination> DENOMINATIONS = List.of(
			new Denomination(MinerpModItems.LR_10000, 10000L),
			new Denomination(MinerpModItems.LR_5000, 5000L),
			new Denomination(MinerpModItems.LR_2000, 2000L),
			new Denomination(MinerpModItems.LR_1000, 1000L),
			new Denomination(MinerpModItems.LR_500, 500L),
			new Denomination(MinerpModItems.LR_100, 100L),
			new Denomination(MinerpModItems.LR_50, 50L),
			new Denomination(MinerpModItems.LR_10, 10L),
			new Denomination(MinerpModItems.LR_5, 5L),
			new Denomination(MinerpModItems.LR_3, 3L),
			new Denomination(MinerpModItems.LR_1, 1L)
	);

	public static final long PAID_VPN_PRICE = 5000L;
	public static final long PAID_VPN_DURATION_TICKS = 30L * 24000L; // 30 Minecraft days

	public static void activateFreeVpn(ServerPlayer player) {
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		long now = player.server.overworld().getGameTime();
		// Random 6 to 24 minutes (7200 to 28800 ticks)
		long dropDelay = 7200L + player.serverLevel().random.nextInt(21601);
		// Spoof location within 5 chunks (80 blocks) radius of real position
		int offX = player.serverLevel().random.nextInt(161) - 80;
		int offZ = player.serverLevel().random.nextInt(161) - 80;
		vars.VpnEnabled = true;
		vars.VpnTier = 1;
		vars.VpnNextDropTick = now + dropDelay;
		vars.VpnFakeX = player.getBlockX() + offX;
		vars.VpnFakeZ = player.getBlockZ() + offZ;
		vars.markSyncDirty();
		player.displayClientMessage(Component.translatable("gui.minerp.vpn.activated_free"), true);
	}

	private static void assignPaidFakePos(ServerPlayer player, MinerpModVariables.PlayerVariables vars) {
		var rng = player.serverLevel().random;
		var others = player.server.getPlayerList().getPlayers().stream()
				.filter(p -> !p.getUUID().equals(player.getUUID()))
				.toList();
		if (!others.isEmpty()) {
			ServerPlayer anchor = others.get(rng.nextInt(others.size()));
			int fx = anchor.getBlockX() + rng.nextInt(65) - 32;
			int fz = anchor.getBlockZ() + rng.nextInt(65) - 32;
			if (Math.abs(fx - player.getBlockX()) >= 128 || Math.abs(fz - player.getBlockZ()) >= 128) {
				vars.VpnFakeX = fx;
				vars.VpnFakeZ = fz;
				return;
			}
		}
		// Fallback: far away from real location (160..360 blocks away)
		int signX = rng.nextBoolean() ? 1 : -1;
		int signZ = rng.nextBoolean() ? 1 : -1;
		vars.VpnFakeX = player.getBlockX() + signX * (160 + rng.nextInt(200));
		vars.VpnFakeZ = player.getBlockZ() + signZ * (160 + rng.nextInt(200));
	}

	public static void activateOrBuyPaidVpn(ServerPlayer player) {
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		long now = player.server.overworld().getGameTime();
		if (vars.VpnExpiresAtTick > now) {
			vars.VpnTier=2;
			vars.VpnEnabled = true;
			assignPaidFakePos(player, vars);
			vars.markSyncDirty();
			player.displayClientMessage(Component.translatable("gui.minerp.vpn.activated_paid"), true);
			return;
		}
		if (vars.LRub < PAID_VPN_PRICE) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}
		vars.LRub -= PAID_VPN_PRICE;
		vars.VpnTier = 2;
		vars.VpnExpiresAtTick = now + PAID_VPN_DURATION_TICKS;
		vars.VpnEnabled = true;
		assignPaidFakePos(player, vars);
		vars.markSyncDirty();
		player.displayClientMessage(Component.translatable("gui.minerp.vpn.bought_paid"), true);
	}

	public static void connectRental(ServerPlayer player) {
		var vars=player.getData(MinerpModVariables.PLAYER_VARIABLES);
		vars.VpnEnabled=true;
		vars.VpnTier=3;
		assignPaidFakePos(player,vars);
		vars.markSyncDirty();
	}

	public static void disableVpn(ServerPlayer player) {
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		vars.VpnEnabled = false;
		vars.markSyncDirty();
		player.displayClientMessage(Component.translatable("gui.minerp.vpn.disabled"), true);
	}

	public static long parsePositiveAmount(Object raw) {
		if (raw == null)
			return 0L;
		String text = raw.toString().trim();
		if (text.isEmpty())
			return 0L;
		try {
			long val = Long.parseLong(text);
			return val > 0 ? val : 0L;
		} catch (NumberFormatException e) {
			return 0L;
		}
	}

	public static void depositAll(Entity entity) {
		if (!(entity instanceof Player player) || player.level().isClientSide())
			return;
		if (!hasCardOrPhone(player))
			return;

		Inventory inv = player.getInventory();
		long totalDeposited = 0L;
		for (int slot = 0; slot < inv.getContainerSize(); slot++) {
			ItemStack stack = inv.getItem(slot);
			if (stack.isEmpty())
				continue;
			long value = getDenominationValue(stack.getItem());
			if (value > 0L) {
				totalDeposited += value * stack.getCount();
				inv.setItem(slot, ItemStack.EMPTY);
			}
		}

		if (totalDeposited > 0L) {
			addBalance(player, totalDeposited);
			inv.setChanged();
		} else {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_cash"), true);
		}
	}

	public static void depositAmount(Entity entity, long amount) {
		if (!(entity instanceof Player player) || player.level().isClientSide() || amount <= 0L)
			return;
		if (!hasCardOrPhone(player))
			return;
		if (!spendCash(player, amount))
			return;

		addBalance(player, amount);
	}

	public static void withdrawAmount(Entity entity, long amount) {
		if (!(entity instanceof Player player) || player.level().isClientSide() || amount <= 0L)
			return;
		if (!hasCardOrPhone(player))
			return;

		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.LRub < amount) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}

		vars.LRub = vars.LRub - amount;
		vars.markSyncDirty();
		giveCurrency(player, amount);
	}

	/**
	 * Purchases an item using either bank balance (if PayCard is true) or cash in inventory (with change).
	 */
	public static boolean purchaseItem(Entity entity, Item reward, int count, long price) {
		if (!(entity instanceof Player player) || player.level().isClientSide() || price <= 0L)
			return false;

		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.PayCard) {
			if (vars.LRub < price) {
				player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
				return false;
			}
			vars.LRub = vars.LRub - price;
			vars.markSyncDirty();
		} else {
			if (!spendCash(player, price))
				return false;
		}

		ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(reward, count));
		return true;
	}

	/**
	 * Purchases an item directly from the player's bank balance (used by mobile apps like LayZon).
	 */
	public static boolean buyFromBank(Entity entity, Item reward, int count, long price) {
		if (!(entity instanceof Player player) || player.level().isClientSide() || price <= 0L)
			return false;

		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.LRub < price) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return false;
		}

		vars.LRub = vars.LRub - price;
		vars.markSyncDirty();
		ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(reward, count));
		return true;
	}

	/**
	 * Deducts the given LR amount from cash in the player's inventory, returning change if needed.
	 */
	public static boolean spendCash(Player player, long amount) {
		Inventory inv = player.getInventory();
		long available = getTotalCashInInventory(inv);
		if (available < amount) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_cash"), true);
			return false;
		}

		long remaining = amount;
		for (Denomination denom : DENOMINATIONS) {
			if (remaining <= 0L)
				break;
			long maxBillsNeeded = remaining / denom.value();
			if (maxBillsNeeded <= 0L)
				continue;
			long taken = removeBills(inv, denom.item().get(), maxBillsNeeded);
			remaining -= taken * denom.value();
		}

		if (remaining > 0L) {
			for (int i = DENOMINATIONS.size() - 1; i >= 0 && remaining > 0L; i--) {
				Denomination denom = DENOMINATIONS.get(i);
				while (remaining > 0L) {
					long taken = removeBills(inv, denom.item().get(), 1L);
					if (taken == 0L)
						break;
					remaining -= denom.value();
				}
			}
		}

		if (remaining < 0L) {
			giveCurrency(player, -remaining);
		}
		inv.setChanged();
		return true;
	}

	public static long getDenominationValue(Item item) {
		for (Denomination denom : DENOMINATIONS) {
			if (denom.item().get() == item)
				return denom.value();
		}
		return 0L;
	}

	public static boolean hasBankCard(Player player) {
		return hasItem(player, MinerpModItems.BANK_CARD.get()) || hasItem(player, MinerpModItems.CLASSIC_BANK_CARD.get());
	}

	private static boolean hasCardOrPhone(Player player) {
		boolean ok = hasBankCard(player) || hasItem(player, MinerpModItems.SMARTPHONE.get());
		if (!ok) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.no_card"), true);
		}
		return ok;
	}

	private static boolean hasItem(Player player, Item item) {
		return player.getInventory().contains(stack -> !stack.isEmpty() && stack.is(item));
	}

	private static long getTotalCashInInventory(Inventory inv) {
		long total = 0L;
		for (int slot = 0; slot < inv.getContainerSize(); slot++) {
			ItemStack stack = inv.getItem(slot);
			if (stack.isEmpty())
				continue;
			long value = getDenominationValue(stack.getItem());
			if (value > 0L) {
				total += value * stack.getCount();
			}
		}
		return total;
	}

	private static long removeBills(Inventory inv, Item target, long maxCount) {
		long removed = 0L;
		for (int slot = 0; slot < inv.getContainerSize() && removed < maxCount; slot++) {
			ItemStack stack = inv.getItem(slot);
			if (stack.isEmpty() || stack.getItem() != target)
				continue;
			int toTake = (int) Math.min(stack.getCount(), maxCount - removed);
			stack.shrink(toTake);
			if (stack.isEmpty()) {
				inv.setItem(slot, ItemStack.EMPTY);
			}
			removed += toTake;
		}
		return removed;
	}

	private static void addBalance(Player player, long amount) {
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		vars.LRub = vars.LRub + amount;
		vars.markSyncDirty();
	}

	public static java.util.List<ItemStack> shopChange(long amount) {
		var result = new java.util.ArrayList<ItemStack>();
		for (Denomination d : DENOMINATIONS) {
			long count = amount / d.value();
			amount %= d.value();
			while (count > 0) {
				int n = (int)Math.min(count, d.item().get().getDefaultMaxStackSize());
				result.add(new ItemStack(d.item().get(), n));
				count -= n;
			}
		}
		return result;
	}

	private static void giveCurrency(Player player, long amount) {
		long remaining = amount;
		for (Denomination denom : DENOMINATIONS) {
			if (remaining <= 0L)
				break;
			long count = remaining / denom.value();
			if (count <= 0L)
				continue;
			remaining %= denom.value();
			while (count > 0L) {
				int batch = (int) Math.min(count, 64L);
				ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(denom.item().get(), batch));
				count -= batch;
			}
		}
	}
}
