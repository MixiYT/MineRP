package minerp.data;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RackConfig {
	private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
	static final ModConfigSpec.BooleanValue RANDOM = B.define("realisticMining", false);
	static final ModConfigSpec.DoubleValue ORE = B.defineInRange("oreBitPerPowerHour", .18, .001, 100.);
	static final ModConfigSpec.DoubleValue HOST = B.defineInRange("hostingLrPerNpcMonth", 100., .01, 10000.);
	static final ModConfigSpec.DoubleValue RATE = B.defineInRange("baseLrPerKwh", 15., .01, 10000.);
	static final ModConfigSpec.DoubleValue STEP = B.defineInRange("additionalLrPerKw", 5., .01, 10000.);
	public static final ModConfigSpec SPEC = B.build();
}
