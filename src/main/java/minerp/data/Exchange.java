package minerp.data;

import java.util.List;

public final class Exchange {
	public static final List<String> SYMBOLS = List.of("MixCoin", "OreBit", "LayBank", "LayZon");
	private static final int[] BASE = {450, 95, 750, 250};
	public static final int PERIOD = 1200;

	private Exchange() {
	}

	public static int price(int asset, long period) {
		double phase = period + asset * 37.0;
		double wave = Math.sin(phase * 0.21) + 0.45 * Math.sin(phase * 0.81) + 0.25 * Math.sin(phase * 2.37);
		return (int) Math.round(BASE[asset] * (1 + wave * (asset < 2 ? 0.24 : 0.10)));
	}

	public record Trade(double balance, int units) {}

	public static Trade trade(int asset, int delta, int quoted, long period, double balance, int units) {
		if (asset < 0 || asset >= BASE.length || (delta != 1 && delta != -1) || units < 0
				|| !Double.isFinite(balance) || balance < 0 || quoted != price(asset, period))
			return null;
		if (delta == -1 && units == 0 || delta == 1 && units >= 1_000_000)
			return null;
		double next = balance - delta * quoted;
		return next < 0 || next == balance ? null : new Trade(next, units + delta);
	}
}
