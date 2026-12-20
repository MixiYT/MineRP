package minerp.data;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class DeliveryConfig {
	private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
	static final ModConfigSpec.IntValue BASE = BUILDER.defineInRange("baseLr",100,1,10000);
	static final ModConfigSpec.IntValue RATE = BUILDER.defineInRange("per100Blocks",50,0,1000);
	static final ModConfigSpec.IntValue MEDIUM = BUILDER.defineInRange("mediumLr",75,0,10000);
	static final ModConfigSpec.IntValue LARGE = BUILDER.defineInRange("largeLr",150,0,10000);
	static final ModConfigSpec.IntValue BONUS = BUILDER.defineInRange("rushPercent",50,0,200);
	static final ModConfigSpec.IntValue TIMEOUT = BUILDER.defineInRange("timeoutMinutes",30,5,1440);
	static final ModConfigSpec.IntValue ABSENCE = BUILDER.defineInRange("offlineMinutes",10,1,1440);
	static final ModConfigSpec.IntValue INTERVAL = BUILDER.defineInRange("npcIntervalSeconds",180,5,3600);
	public static final ModConfigSpec SPEC = BUILDER.build();
	private DeliveryConfig() {}
}
