package minerp.data;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

public class CivicTest {
 public static void main(String[] args) {
  assert CitizenRegistry.valid("Иван Петров","29.02.2000");
  assert !CitizenRegistry.valid("Иван Петров","29.02.2001");
  assert !CitizenRegistry.valid("Иван","01.01.2000");
  var db = new CitizenRegistry(new CompoundTag());
  var id = UUID.randomUUID();
  var person = db.issue(id,"Ivan","Иван Петров","29.02.2000");
  var old = person.copy();
  assert db.verify(old) != null;
  assert !CitizenRegistry.identity(person).contains("token");
  var fine = new CompoundTag();
  fine.putInt("amount",300);
  fine.putString("id","test");
  CitizenRegistry.list(person,"history").add(fine);
  assert CitizenRegistry.pay(person,"test",100)==100;
  assert !fine.getBoolean("paid");
  assert CitizenRegistry.pay(person,"test",500)==200;
  var replacement = db.issue(id,"Ivan","","").copy();
  db.advance(60000);
  db = new CitizenRegistry(db.save(new CompoundTag(),null));
  assert db.now()==60000;
  assert db.verify(old)==null;
  assert db.verify(replacement).getString("name").equals("Иван Петров");
  assert CitizenRegistry.pay(db.verify(replacement),"test",500)==500;
  assert db.verify(new CompoundTag())==null;

  assert PulseGame.reserve(db,id.toString(),"post");
  db=new CitizenRegistry(db.save(new CompoundTag(),null));
  assert !PulseGame.reserve(db,id.toString(),"atm");
  assert !PulseGame.reserve(db,"other","post");
  db.advance(1_799_999);
  assert !PulseGame.reserve(db,"other","post");
  db.advance(1);
  assert PulseGame.reserve(db,"other","post");
  assert PulseGame.reserve(db,id.toString(),"atm");
  for(int round=1;round<=3;round++) {
   assert !PulseGame.hit(-1,round,100);
   assert !PulseGame.hit(0,round,100);
   assert PulseGame.hit(100/(round+3),round,100);
   assert !PulseGame.hit(200,round,100);
  }
  person=db.verify(replacement);
  PulseGame.incident(db,person,"alarm",false);
  assert person.getInt("level")==0;
  assert !CitizenRegistry.list(person,"history").getCompound(0).contains("amount");
  PulseGame.incident(db,person,"alarm",true);
  assert person.getInt("level")==1 && person.getLong("until")==db.now()+600000;
  var ticket=CitizenRegistry.list(person,"history").getCompound(0);
  assert CitizenRegistry.pay(person,ticket.getString("id"),500)==350;
  assert CitizenRegistry.pay(person,ticket.getString("id"),350)==350;
  person.putInt("level",3);
  person.putLong("until",db.now()+1200000);
  PulseGame.incident(db,person,"alarm",true);
  assert person.getInt("level")==3 && person.getLong("until")==db.now()+1200000;
  assert CitizenRegistry.list(db.root,"audit").size()==3;
  System.out.println("Civic checks passed");
 }
}
