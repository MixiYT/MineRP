package minerp.data;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import minerp.init.MinerpModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

@EventBusSubscriber
public final class PowerLamps {
	// Distinguish an unpowered lamp from one switched off by the tenant.
	public static final BooleanProperty OUTAGE=BooleanProperty.create("outage");
	private static final Map<ServerLevel,ArrayList<BlockPos>> pending=new WeakHashMap<>();

	private static boolean lamp(BlockState state) {
		return state.is(MinerpModBlocks.COPPERLAMP.get()) || state.is(MinerpModBlocks.ALUMINIUMLAMP.get());
	}

	public static void set(ServerLevel world,BlockPos pos,BlockState state,boolean on) {
		PowerGrid.remember(world,pos);
		boolean outage=on && !PowerGrid.poweredStable(world,pos);
		var next=state.setValue(LIT,on && !outage).setValue(OUTAGE,outage);
		if(next!=state) world.setBlock(pos,next,2);
	}

	static void refresh(ServerLevel world,BlockPos pos) {
		if(!world.hasChunkAt(pos)) return;
		var state=world.getBlockState(pos);
		if(lamp(state)) set(world,pos,state,state.getValue(LIT) || state.getValue(OUTAGE));
	}


	// Index devices only in sections that contain them. Wait until the chunk is fully loaded to change blocks.
	@SubscribeEvent
	public static void load(ChunkEvent.Load event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(!(event.getLevel() instanceof ServerLevel world) || !(event.getChunk() instanceof LevelChunk chunk)) return;
		var sections=chunk.getSections();
		for(int i=0;i<sections.length;i++) {
			var section=sections[i];
			if(section.hasOnlyAir() || !section.maybeHas(PowerGrid::device)) continue;
			int base=chunk.getMinBuildHeight()+i*16;
			for(int y=0;y<16;y++) for(int z=0;z<16;z++) for(int x=0;x<16;x++)
				if(PowerGrid.device(section.getBlockState(x,y,z))) {
					var pos=chunk.getPos().getBlockAt(x,base+y,z);
					PowerGrid.remember(world,pos);
					if(lamp(section.getBlockState(x,y,z))) pending.computeIfAbsent(world,k->new ArrayList<>()).add(pos);
				}
		}
	}

	@SubscribeEvent
	public static void tick(LevelTickEvent.Post event) {
		if(minerp.MinerpMod.MILITARY) return;
		if(event.getLevel() instanceof ServerLevel world) {
			var positions=pending.remove(world);
			if(positions!=null) for(var pos:positions) refresh(world,pos);
		}
	}
}
