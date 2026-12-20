package minerp.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

record HomePlot(int x, int y, int z, int endX, int endY, int endZ) {
	static HomePlot of(BlockPos a, BlockPos b) {
		return new HomePlot(Math.min(a.getX(),b.getX()), Math.min(a.getY(),b.getY()), Math.min(a.getZ(),b.getZ()),
				Math.max(a.getX(),b.getX()), Math.max(a.getY(),b.getY()), Math.max(a.getZ(),b.getZ()));
	}

	static HomePlot read(CompoundTag h) {
		return of(BlockPos.of(h.getLong("a")), BlockPos.of(h.getLong("b")));
	}

	boolean contains(BlockPos p) {
		return p.getX()>=x && p.getX()<=endX && p.getY()>=y && p.getY()<=endY && p.getZ()>=z && p.getZ()<=endZ;
	}

	boolean covers(HomePlot p) {
		return x<=p.x && y<=p.y && z<=p.z && endX>=p.endX && endY>=p.endY && endZ>=p.endZ;
	}

	boolean intersects(HomePlot p) {
		return x<=p.endX && endX>=p.x && y<=p.endY && endY>=p.y && z<=p.endZ && endZ>=p.z;
	}

	String dimensions() { return (endX-x+1)+" × "+(endY-y+1)+" × "+(endZ-z+1); }
	long volume() { return (long)(endX-x+1)*(endY-y+1)*(endZ-z+1); }
}
