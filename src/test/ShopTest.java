package minerp.data;

import net.minecraft.nbt.CompoundTag;

public class ShopTest {
	public static void main(String[] args) {
		var db=new CitizenRegistry(new CompoundTag());
		var shop=new CompoundTag();
		db.root.put("shop",shop);
		var receipt=new CompoundTag();
		receipt.putString("buyer","A");
		ShopLedger.hold(shop,receipt,db.now(),501,3);
		assert shop.getLong("held")==501;
		assert shop.getLong("balance")==0 && db.root.getLong("treasury")==0;
		assert !ShopLedger.refundable(receipt,"B",db.now());
		db.advance(899999);
		assert ShopLedger.refundable(receipt,"A",db.now());
		assert !ShopLedger.release(db.root,shop,receipt,db.now(),false);
		assert ShopLedger.release(db.root,shop,receipt,db.now(),true);
		assert !ShopLedger.release(db.root,shop,receipt,db.now(),true);
		assert shop.getLong("held")==0;
		assert db.root.getLong("treasury")==0;
		var npc=new CompoundTag();
		npc.putString("buyer","B");
		ShopLedger.hold(shop,npc,db.now(),501,13);
		ShopLedger.hold(shop,receipt,db.now(),501,3);
		db=new CitizenRegistry(db.save(new CompoundTag(),null).copy());
		db.advance(900000);
		shop=db.root.getCompound("shop");
		assert shop.getLong("held")==1002;
		assert !ShopLedger.refundable(npc,"B",db.now());
		assert !ShopLedger.release(db.root,shop,npc,db.now(),true);
		assert ShopLedger.release(db.root,shop,npc,db.now(),false);
		assert !ShopLedger.release(db.root,shop,npc,db.now(),false);
		assert db.root.getLong("treasury")==65;
		assert ShopLedger.release(db.root,shop,receipt,db.now(),false);
		assert db.root.getLong("treasury")==80;
		assert shop.getLong("balance")==922 && shop.getLong("held")==0;
	}
}
