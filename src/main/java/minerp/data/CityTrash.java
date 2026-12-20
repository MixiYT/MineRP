package minerp.data;

import java.util.List;
import minerp.block.entity.AluminumTrashCanBlockEntity;
import minerp.block.entity.CopperTrashCanBlockEntity;
import minerp.init.MinerpModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import static net.minecraft.commands.Commands.literal;

@EventBusSubscriber
public final class CityTrash {
	static final String AREA="minerpTrashArea", NEXT="minerpTrashNext";
	static final long HOUR=3_600_000L;
	static final List<String> AREAS=List.of("residential","market","industrial");
	private static final int[][] WEIGHTS={{45,75,90},{30,80,90},{10,25,70}};

	public static boolean isBin(BlockEntity block) {
		return block instanceof AluminumTrashCanBlockEntity || block instanceof CopperTrashCanBlockEntity;
	}

	@SubscribeEvent
	public static void commands(RegisterCommandsEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		var root=literal("minetrash").requires(source->source.hasPermission(2));
		for(String area:List.of("residential","market","industrial","off","info"))
			root.then(literal(area).executes(ctx->mark(ctx.getSource().getPlayerOrException(),area)));
		event.getDispatcher().register(root);
	}

	static int mark(ServerPlayer player,String area) {
		var hit=player.pick(6,0,false);
		if(hit.getType()==HitResult.Type.BLOCK && hit instanceof BlockHitResult target) {
			var block=player.level().getBlockEntity(target.getBlockPos());
			if(isBin(block)) {
				var tag=block.getPersistentData();
				if(area.equals("off")) tag.remove(AREA);
				else if(AREAS.contains(area)) tag.putString(AREA,area);
				block.setChanged();
				player.sendSystemMessage(Component.literal(tag.contains(AREA)?"Городская мусорка · "+tag.getString(AREA):"Обычная мусорка"));
				return 1;
			}
		}
		player.sendSystemMessage(Component.literal("Посмотрите на медную или алюминиевую мусорку"));
		return 0;
	}

	// Negative means private, zero means ready, positive means seconds left.
	public static int remaining(BlockEntity block,ServerPlayer player) {
		if(!isBin(block) || block.isRemoved()) return -1;
		var tag=block.getPersistentData();
		if(!AREAS.contains(tag.getString(AREA))) return -1;
		long left=tag.getLong(NEXT)-CitizenRegistry.get(player.server).now();
		return (int)Math.clamp((left+999)/1000,0,3600);
	}

	static int junk(int area,int roll) {
		int[] weights=WEIGHTS[area];
		return roll<weights[0]?0:roll<weights[1]?1:roll<weights[2]?2:3;
	}

	static Item find(int area,int roll,RandomSource random) {
		if(roll<5) return switch(random.nextInt(4)) {
			case 0 -> MinerpModItems.LR_1.get();
			case 1 -> MinerpModItems.LR_3.get();
			case 2 -> MinerpModItems.LR_5.get();
			default -> MinerpModItems.LR_10.get();
		};
		if(roll<8) return random.nextBoolean()?MinerpModItems.BATTERY.get():MinerpModItems.BANDAGE.get();
		return switch(junk(area,random.nextInt(100))) {
			case 0 -> Items.PAPER;
			case 1 -> Items.GLASS_BOTTLE;
			case 2 -> MinerpModItems.SCRAP_METAL.get();
			default -> MinerpModItems.BROKEN_ELECTRONICS.get();
		};
	}

	public static void search(BlockEntity block,ServerPlayer player) {
		if(minerp.MinerpMod.MILITARY) return;
		if(remaining(block,player)!=0 || !(block instanceof BaseContainerBlockEntity bin)) return;
		var tag=block.getPersistentData();
		int area=AREAS.indexOf(tag.getString(AREA));
		var random=player.getRandom();
		int count=1+random.nextInt(3),found=0;
		for(int i=0;i<12 && found<count;i++) {
			if(!bin.getItem(i).isEmpty()) continue;
			bin.setItem(i,new ItemStack(find(area,found==0?random.nextInt(100):99,random)));
			found++;
		}
		if(found==0) return;
		tag.putLong(NEXT,CitizenRegistry.get(player.server).now()+HOUR);
		block.setChanged();
	}
}
