package minerp.data;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HomeConfig {
	private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
	static final ModConfigSpec.IntValue PERIOD = BUILDER.defineInRange("periodMinutes",720,1,100800);
	static final ModConfigSpec.IntValue GRACE = BUILDER.defineInRange("graceMinutes",180,0,100800);
	static final ModConfigSpec.IntValue UTILITY = BUILDER.defineInRange("utilitiesLr",100,0,100000);
	static final ModConfigSpec.IntValue CLOSE = BUILDER.defineInRange("autoCloseSeconds",4,1,30);
	public static final ModConfigSpec SPEC = BUILDER.build();
	private HomeConfig() {}
}
