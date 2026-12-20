package minerp.data;

public class ExchangeTest {
	public static void main(String[] args) {
		for (int asset = 0; asset < Exchange.SYMBOLS.size(); asset++) {
			int buy = Exchange.price(asset, 100);
			int sell = Exchange.price(asset, 105);
			var order = Exchange.trade(asset, 1, buy, 100, 2000, 0);
			assert order != null && order.units() == 1 && order.balance() == 2000 - buy;
			var sold = Exchange.trade(asset, -1, sell, 105, order.balance(), order.units());
			assert sold != null && sold.units() == 0 && sold.balance() == 2000 - buy + sell;
			assert Exchange.trade(asset, 1, buy, 100, buy - 1, 0) == null;
			assert Exchange.trade(asset, -1, sell, 105, 2000, 0) == null;
			assert Exchange.trade(asset, 1, buy - 1, 100, 2000, 0) == null;
			assert Exchange.trade(asset, 0, buy, 100, 2000, 0) == null;
			for (long t = 0; t < 10000; t++) assert Exchange.price(asset, t) > 0;
		}
		assert Exchange.trade(-1, 1, 0, 0, 100, 0) == null;
		System.out.println("Exchange checks passed");
	}
}
