package minerp.block;

import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;

public class AluminumOreBlock extends Block {
	public AluminumOreBlock() {
		super(BlockBehaviour.Properties.of().strength(1.5f, 2.8717458875f).requiresCorrectToolForDrops().instrument(NoteBlockInstrument.BASEDRUM));
	}
}