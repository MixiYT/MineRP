package minerp.data;

import minerp.AtmHelper;
import minerp.network.MinerpModVariables;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import static minerp.data.ShopData.require;

// Stage the entire transaction, including change, before touching the real inventory.
final class ShopInventory {
	private final ServerPlayer player;
	private final List<ItemStack> slots = new ArrayList<>();
	private long bankDelta;

	ShopInventory(ServerPlayer player) {
		this.player=player;
		for (var s:player.getInventory().items) slots.add(s.copy());
	}

	void add(ItemStack stack,int count) {
		for (int pass=0; pass<2; pass++) {
			for (int i=0;i<slots.size() && count>0;i++) {
				var s=slots.get(i);
				if (pass==0 ? !ItemStack.isSameItemSameComponents(s,stack) : !s.isEmpty()) continue;
				int n=Math.min(count,Math.min(64,stack.getMaxStackSize())-s.getCount());
				if (n<=0) continue;
				slots.set(i,stack.copyWithCount(s.getCount()+n));
				count-=n;
			}
		}
		require(count==0,"Освободите место для покупки и сдачи");
	}

	void remove(ItemStack stack,int count) {
		for (var s:slots) if (ItemStack.isSameItemSameComponents(s,stack)) {
			int n=Math.min(count,s.getCount());
			s.shrink(n);
			count-=n;
			if (count==0) return;
		}
		require(false,"Нужны все товары из чека без изменений");
	}

	void payment(long delta,boolean card) {
		if (card) {
			require(delta>0 || AtmHelper.hasBankCard(player),"Нужна банковская карта");
			double balance=player.getData(MinerpModVariables.PLAYER_VARIABLES).LRub;
			require(Double.isFinite(balance) && balance+delta>=0 && Math.abs(balance+delta)<9e15,"Проверьте баланс LayBank");
			bankDelta=delta;
			return;
		}
		// Prefer exact denominations, then break the smallest larger bill.
		while (delta<0) {
			ItemStack best=ItemStack.EMPTY;
			long choice=0;
			for (var s:slots) {
				if (s.isEmpty()) continue;
				long value=AtmHelper.getDenominationValue(s.getItem());
				if (value<=0) continue;
				if (choice==0 || (choice > -delta ? value<choice : value<=-delta && value>choice)) {
					choice=value;
					best=s;
				}
			}
			require(choice>0,"Недостаточно наличных");
			int n=(int)Math.min(best.getCount(),Math.max(1,-delta/choice));
			best.shrink(n);
			delta+=choice*n;
		}
		for (var s:AtmHelper.shopChange(delta)) add(s,s.getCount());
	}

	void commit() {
		var inv=player.getInventory();
		for (int i=0;i<slots.size();i++)
			if (!ItemStack.matches(inv.getItem(i),slots.get(i))) inv.setItem(i,slots.get(i));
		inv.setChanged();
		if (bankDelta!=0) {
			var v=player.getData(MinerpModVariables.PLAYER_VARIABLES);
			v.LRub+=bankDelta;
			v.markSyncDirty();
		}
	}
}
