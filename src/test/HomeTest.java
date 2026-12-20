package minerp.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

public class HomeTest {
	private static CompoundTag plot(int id,String kind,BlockPos a,BlockPos b) {
		var h=new CompoundTag();
		h.putInt("id",id);
		h.putString("kind",kind);
		h.putString("dim","minecraft:overworld");
		h.putLong("a",a.asLong());
		h.putLong("b",b.asLong());
		return h;
	}
	private static void reject(CitizenRegistry db,CompoundTag flat) {
		try {
			Homes.checkBounds(db,flat,1);
			throw new AssertionError("Invalid bounds accepted");
		} catch(IllegalArgumentException expected) {}
	}
	public static void main(String[] args) {
		var db=new CitizenRegistry(new CompoundTag());
		var house=plot(1,"building",new BlockPos(12,10,12),BlockPos.ZERO);
		var flat=plot(2,"flat",new BlockPos(1,1,1),new BlockPos(5,4,8));
		Homes.all(db).add(house);
		Homes.checkBounds(db,flat,1);
		Homes.all(db).add(flat);
		Homes.checkBounds(db,plot(3,"flat",new BlockPos(6,1,1),new BlockPos(10,4,8)),1);
		Homes.checkBounds(db,plot(4,"flat",new BlockPos(1,5,1),new BlockPos(5,8,8)),1);
		reject(db,plot(5,"flat",new BlockPos(5,1,1),new BlockPos(10,4,8)));
		reject(db,plot(6,"flat",new BlockPos(8,1,1),new BlockPos(13,4,8)));
		assert Homes.at(db,"minecraft:overworld",new BlockPos(1,2,1))==flat;
		assert Homes.at(db,"minecraft:overworld",new BlockPos(6,2,1))==house;
		assert Homes.at(db,"minecraft:the_nether",new BlockPos(1,2,1))==null;
		var id=UUID.randomUUID();
		flat.putString("tenant",id.toString());
		flat.putInt("rent",600);
		flat.putLong("due",100);
		Homes.bill(flat,99,100,100);
		assert flat.getLong("debt")==0;
		Homes.bill(flat,1000,100,100);
		assert flat.getLong("debt")==1400 && flat.getLong("rentDue")==1200;
		var person=db.issue(id,"Test","Иван Петров","01.01.1990");
		db.roles.putString("officer","police");
		person.putInt("level",2);
		person.putLong("until",123);
		assert !HomeDoors.official(db,flat,"officer");
		person.putInt("level",3);
		assert HomeDoors.official(db,flat,"officer");
		assert !HomeDoors.official(db,flat,"visitor");
		db.advance(123);
		assert !HomeDoors.official(db,flat,"officer");
		System.out.println("Home checks passed");
	}
}
