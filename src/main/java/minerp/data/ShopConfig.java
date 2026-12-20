package minerp.data;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ShopConfig {
	private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
	static final ModConfigSpec.IntValue TAX = B.defineInRange("taxPercent",3,0,100);
	static final ModConfigSpec.IntValue NPC = B.defineInRange("npcTaxPercent",3,0,100);
	static final ModConfigSpec.IntValue LOW = B.defineInRange("lowStock",5,0,1000);
	public static final ModConfigSpec SPEC = B.build();
}
