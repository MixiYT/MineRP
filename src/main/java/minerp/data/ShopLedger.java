package minerp.data;

import net.minecraft.nbt.*;
import static minerp.data.CitizenRegistry.list;

final class ShopLedger {
	static final long WINDOW = 15 * 60_000L;

	static void log(CompoundTag shop, String text) {
		var row = new CompoundTag();
		row.putString("text",text);
		var history = list(shop,"history");
		history.add(0,row);
		if (history.size()>80) history.remove(80);
	}

	static void hold(CompoundTag shop, CompoundTag receipt, long now, long amount, int rate) {
		if (amount<=0 || amount>1_000_000_000 || rate<0 || rate>100) throw new IllegalArgumentException();
		receipt.putLong("expires",now+WINDOW);
		receipt.putLong("amount",amount);
		receipt.putLong("tax",amount*rate/100);
		list(shop,"receipts").add(receipt);
		shop.putLong("held",shop.getLong("held")+amount);
	}

	static boolean refundable(CompoundTag receipt,String buyer,long now) {
		return receipt.getLong("expires")>now && receipt.getString("buyer").equals(buyer);
	}

	static boolean release(CompoundTag root, CompoundTag shop, CompoundTag receipt, long now, boolean refund) {
		if ((now<receipt.getLong("expires"))!=refund || !list(shop,"receipts").remove(receipt)) return false;
		long amount=receipt.getLong("amount"), tax=receipt.getLong("tax");
		shop.putLong("held",shop.getLong("held")-amount);
		if (!refund) {
			root.putLong("treasury",root.getLong("treasury")+tax);
			shop.putLong("balance",shop.getLong("balance")+amount-tax);
		}
		log(shop,"№"+receipt.getLong("id")+(refund?" · Возврат ":" · Продажа ")+amount+" Lr"+(refund?"":" · налог "+tax));
		return true;
	}
}
