package minerp.data;

import java.util.*;
import minerp.block.ShopBlock;
import minerp.network.CivicPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import static minerp.data.CitizenRegistry.list;

public final class ShopData {
	private final Map<UUID,Session> active=new HashMap<>();
	private final Map<String,Map<Integer,Integer>> carts=new HashMap<>();
	private long nonce;

	private static final class Session {
		final BlockPos pos;
		final CompoundTag terminal,shop;
		final Map<Integer,Integer> cart;
		long token,request,deadline,quoted,seen;
		boolean card;

		Session(BlockPos pos,CompoundTag terminal,CompoundTag shop,Map<Integer,Integer> cart) {
			this.pos=pos.immutable();
			this.terminal=terminal;
			this.shop=shop;
			this.cart=cart;
		}
		boolean kind(String name) { return terminal.getString("kind").equals("shop_"+name); }
		boolean staff(ServerPlayer p) { return p.getStringUUID().equals(terminal.getString("staff")); }
		boolean owner(ServerPlayer p) { return p.getStringUUID().equals(terminal.getString("owner")); }
		int tax() { return terminal.getBoolean("npc")?ShopConfig.NPC.get():ShopConfig.TAX.get(); }
		boolean near(ServerPlayer p,CitizenRegistry db) {
			return p!=null && p.isAlive() && !p.isSpectator() && p.canInteractWithBlock(pos,1)
				&& child(db.root,"shopBlocks").get(key(p.serverLevel(),pos))==terminal
				&& p.level().getBlockState(pos).getBlock() instanceof ShopBlock;
		}
	}

	private static CompoundTag child(CompoundTag parent,String key) {
		if (!parent.contains(key)) parent.put(key,new CompoundTag());
		return parent.getCompound(key);
	}
	private static String key(ServerLevel level,BlockPos pos) {
		return level.dimension().location()+"/"+pos.asLong();
	}
	static void require(boolean valid,String message) {
		if (!valid) throw new IllegalArgumentException(message);
	}
	public static void place(ServerPlayer p,BlockPos pos,String kind) {
		if(minerp.MinerpMod.MILITARY) return;
		var db=CitizenRegistry.get(p.server);
		var t=new CompoundTag();
		t.putString("owner",p.getStringUUID());
		t.putString("kind",kind);
		t.putInt("sample",-1);
		child(db.root,"shopBlocks").put(key(p.serverLevel(),pos),t);
		child(child(db.root,"shops"),p.getStringUUID()).putString("name",p.getScoreboardName());
		db.setDirty();
	}
	public static void remove(ServerLevel level,BlockPos pos) {
		if(minerp.MinerpMod.MILITARY) return;
		var db=CitizenRegistry.get(level.getServer());
		child(db.root,"shopBlocks").remove(key(level,pos));
		db.setDirty();
	}
	public static void open(ServerPlayer p,BlockPos pos) {
		if(minerp.MinerpMod.MILITARY) return;
		var db=CitizenRegistry.get(p.server);
		var t=child(db.root,"shopBlocks").getCompound(key(p.serverLevel(),pos));
		if (t.isEmpty()) return;
		var owner=t.getString("owner");
		var shop=child(child(db.root,"shops"),owner);
		var cart=db.sessions.carts.computeIfAbsent(p.getStringUUID()+"/"+owner,k->new LinkedHashMap<>());
		var s=new Session(pos,t,shop,cart);
		if (!s.near(p,db)) return;
		if (s.kind("stock") && !s.owner(p) && !p.hasPermissions(2)) {
			p.displayClientMessage(Component.literal("Склад доступен владельцу"),true);
			return;
		}
		db.sessions.active.put(p.getUUID(),s);
		show(db,p,s,"",true);
	}

	static void tick(CitizenRegistry db,MinecraftServer server) {
		var shops=db.root.getCompound("shops");
		for (String owner:shops.getAllKeys()) {
			var shop=shops.getCompound(owner);
			var receipts=list(shop,"receipts");
			for (int i=receipts.size()-1;i>=0;i--) {
				var r=receipts.getCompound(i);
				if (ShopLedger.release(db.root,shop,r,db.now(),false)) {
					if(r.hasUUID("seller")) {
						long wage=Math.min(r.getLong("tax"),Math.max(1,r.getLong("amount")/100));
						db.root.putLong("treasury",db.root.getLong("treasury")-wage);
						Professions.completed(db,r.getUUID("seller").toString(),wage);
						var seller=server.getPlayerList().getPlayer(r.getUUID("seller"));
						if(seller!=null) Professions.pay(seller);
					}
					db.setDirty();
				}
			}
		}
		var players=server.getPlayerList();
		db.sessions.active.entrySet().removeIf(e->!e.getValue().near(players.getPlayer(e.getKey()),db));
		for (var e:db.sessions.active.entrySet()) {
			var s=e.getValue();
			if (s.request!=0 && db.now()>=s.deadline) {
				s.request=0;
				show(db,players.getPlayer(e.getKey()),s,"Время ожидания истекло",false);
			}
		}
		db.sessions.carts.keySet().removeIf(k->players.getPlayer(UUID.fromString(k.substring(0,36)))==null);
	}

	private static CompoundTag product(CompoundTag shop,int id) {
		for (var entry:list(shop,"products")) if (((CompoundTag)entry).getInt("id")==id) return (CompoundTag)entry;
		throw new IllegalArgumentException("Товар больше не доступен");
	}
	private static ItemStack item(ServerPlayer p,CompoundTag row) {
		var stack=ItemStack.parseOptional(p.registryAccess(),row.getCompound("item"));
		require(!stack.isEmpty(),"Предмет недоступен");
		return stack;
	}
	private static long total(Session s) {
		long sum=0;
		for (var e:s.cart.entrySet()) sum+=(long)e.getValue()*product(s.shop,e.getKey()).getInt("price");
		return sum;
	}
	private static int number(String[] a,int i) {
		require(a.length>i,"Введите число");
		try { return Integer.parseInt(a[i]); }
		catch (NumberFormatException ex) { throw new IllegalArgumentException("Введите целое число"); }
	}
	private static int price(String[] a,int i) {
		int n=number(a,i);
		require(n>0 && n<=1_000_000,"Цена от 1 до 1 000 000 Lr");
		return n;
	}

	public static void handle(ServerPlayer p,String text) {
		var db=CitizenRegistry.get(p.server);
		var s=db.sessions.active.get(p.getUUID());
		if (s==null || !s.near(p,db)) return;
		var a=text.split(" ",4);
		if (a.length<2) return;
		if (a[1].equals("close")) {
			db.sessions.active.remove(p.getUUID());
			return;
		}
		if (!a[0].equals(Long.toString(s.token))) return;
		String message;
		try { message=action(db,p,s,a); }
		catch (IllegalArgumentException ex) { message=ex.getMessage(); }
		show(db,p,s,message,false);
	}

	private static String action(CitizenRegistry db,ServerPlayer p,Session s,String[] a) {
		var shop=s.shop;
		var t=s.terminal;
		String op=a[1];
		if((s.kind("self") || s.kind("register")) && !PowerGrid.powered(p.serverLevel(),s.pos)) return "Касса без питания";
		if (op.equals("refresh")) return "";
		if (op.equals("clear")) {
			s.request=0;
			s.cart.clear();
			return "Корзина очищена";
		}
		require(s.request==0,"Дождитесь продавца или очистите корзину");
		if (op.equals("add") || op.equals("sub")) {
			int id=number(a,2);
			require(!s.kind("stock") && (!s.kind("shelf") || t.getInt("sample")==id || op.equals("sub")),"Выберите товар на полке");
			int n=s.cart.getOrDefault(id,0)+(op.equals("add")?1:-1);
			if (n<=0) s.cart.remove(id);
			else {
				if (op.equals("add")) require(n<=64 && n<=product(shop,id).getInt("stock"),"Недостаточно товара или достигнут лимит 64");
				s.cart.put(id,n);
			}
			return "";
		}
		boolean checkout=s.kind("register") || s.kind("self");
		if (checkout && op.equals("refund")) return refund(db,p,s,a);
		if (checkout && (op.equals("cash") || op.equals("card"))) {
			long sum=total(s);
			require(sum>0 && sum==s.seen && s.quoted==shop.getLong("revision"),"Проверьте цены и корзину");
			s.card=op.equals("card");
			if (s.kind("self") || t.getBoolean("npc")) return buy(db,p,s);
			require(t.hasUUID("employee"),"Касса закрыта");
			var seller=p.server.getPlayerList().getPlayer(t.getUUID("employee"));
			require(seller!=p && s.near(seller,db),"Продавец должен подойти к кассе");
			s.request=++db.sessions.nonce;
			s.deadline=db.now()+60_000;
			seller.sendSystemMessage(Component.literal("На кассе ждёт "+p.getScoreboardName()+" · "+sum+" Lr. Откройте кассу или обновите список."));
			return "Ожидайте подтверждения продавца";
		}
		if (s.staff(p) && (op.equals("approve") || op.equals("deny"))) {
			for (var e:db.sessions.active.entrySet()) {
				var b=e.getValue();
				if (b.terminal!=t || b.request==0 || b.request!=number(a,2)) continue;
				var buyer=p.server.getPlayerList().getPlayer(e.getKey());
				b.request=0;
				require(b.near(buyer,db) && b.deadline>db.now(),"Покупатель ушёл");
				String msg="Продавец отклонил покупку";
				if (op.equals("approve")) {
					try { msg=buy(db,buyer,b); }
					catch (IllegalArgumentException ex) { msg=ex.getMessage(); }
				}
				show(db,buyer,b,msg,false);
				return msg;
			}
			throw new IllegalArgumentException("Заявка устарела");
		}
		require(s.owner(p),"Только владелец");
		db.setDirty();
		if (s.kind("register")) {
			require(Set.of("hire","npc","fire").contains(op),"Неизвестное действие");
			if (op.equals("hire")) {
				var employee=a.length>2?p.server.getPlayerList().getPlayerByName(a[2]):null;
				require(employee!=null,"Игрок должен быть онлайн");
				require(db.citizens.contains(employee.getStringUUID()),"Сотруднику нужен паспорт");
				require(Professions.allowed(db,employee.getStringUUID(),"seller"),"У сотрудника уже две профессии");
				t.putUUID("employee",employee.getUUID());
				t.putString("staff",employee.getStringUUID());
				t.putString("seller",employee.getScoreboardName());
			} else {
				t.remove("employee");
				t.remove("staff");
				t.putString("seller",op.equals("npc")?"NPC":"");
			}
			t.putBoolean("npc",op.equals("npc"));
			for (var b:db.sessions.active.values()) if (b.terminal==t) b.request=0;
			return "Настройки кассы сохранены";
		}
		if (s.kind("shelf") && op.equals("sample")) {
			int id=number(a,2);
			var sample=id==-1?ItemStack.EMPTY:item(p,product(shop,id));
			t.putInt("sample",id);
			ShopBlock.display(p.serverLevel(),s.pos,sample);
			return id==-1?"Образец снят":"Образец выставлен";
		}
		require(s.kind("stock"),"Нужен склад");
		if (op.equals("withdraw")) {
			long amount=shop.getLong("balance");
			require(amount>0,"Нет доступных средств");
			var inv=new ShopInventory(p);
			inv.payment(amount,true);
			shop.putLong("balance",0);
			inv.commit();
			ShopLedger.log(shop,"Вывод в LayBank · "+amount+" Lr");
			return "Зачислено "+amount+" Lr";
		}
		if (op.equals("deposit")) {
			int cost=price(a,2);
			var hand=p.getMainHandItem();
			require(!hand.isEmpty(),"Возьмите товар в основную руку");
			var encoded=hand.copyWithCount(1).save(p.registryAccess());
			require(encoded.sizeInBytes()<8192,"Слишком много данных у предмета");
			var products=list(shop,"products");
			CompoundTag row=null;
			for (var entry:products) if (encoded.equals(((CompoundTag)entry).get("item"))) row=(CompoundTag)entry;
			if (row==null) {
				require(products.size()<54,"На складе 54 позиции");
				row=new CompoundTag();
				int id=Math.max(products.size(),shop.getInt("nextProduct"));
				row.putInt("id",id);
				shop.putInt("nextProduct",id+1);
				row.put("item",encoded);
				products.add(row);
			}
			int n=row.getInt("stock")+hand.getCount();
			require(n<=1_000_000,"Склад заполнен");
			row.putInt("stock",n);
			row.putInt("price",cost);
			hand.setCount(0);
			p.getInventory().setChanged();
		} else if (op.equals("price")) {
			product(shop,number(a,2)).putInt("price",price(a,3));
		} else if (op.equals("delist")) {
			int id=number(a,2);
			var row=product(shop,id);
			require(row.getInt("stock")==0,"Сначала заберите товар");
			for (var receipt:list(shop,"receipts"))
				for (var line:list((CompoundTag)receipt,"items"))
					require(((CompoundTag)line).getInt("id")!=id,"Дождитесь окончания срока возврата");
			var blocks=child(db.root,"shopBlocks");
			for (String key:blocks.getAllKeys()) {
				var shelf=blocks.getCompound(key);
				require(!p.getStringUUID().equals(shelf.getString("owner")) || shelf.getInt("sample")!=id,"Сначала смените образец на полке");
			}
			db.sessions.carts.forEach((key,cart)->{
				if (key.endsWith("/"+p.getStringUUID())) cart.remove(id);
			});
			list(shop,"products").remove(row);
		} else if (op.equals("take")) {
			var row=product(shop,number(a,2));
			var stack=item(p,row);
			int n=Math.min(stack.getMaxStackSize(),row.getInt("stock"));
			require(n>0,"Нет в наличии");
			var inv=new ShopInventory(p);
			inv.add(stack,n);
			row.putInt("stock",row.getInt("stock")-n);
			inv.commit();
		} else throw new IllegalArgumentException("Неизвестное действие");
		shop.putLong("revision",shop.getLong("revision")+1);
		return "Склад обновлён";
	}

	private static String lines(ServerPlayer p,Session s) {
		var parts=new StringJoiner(", ");
		for (var e:s.cart.entrySet())
			parts.add(item(p,product(s.shop,e.getKey())).getHoverName().getString()+" ×"+e.getValue());
		String text=parts.toString();
		return text.substring(0,Math.min(text.length(),240));
	}

	private static String buy(CitizenRegistry db,ServerPlayer p,Session s) {
		var shop=s.shop;
		long amount=total(s);
		require(amount==s.seen && s.quoted==shop.getLong("revision"),"Цены изменились");
		require(amount>0 && amount<=1_000_000_000,"Уменьшите сумму покупки");
		require(list(shop,"receipts").size()<512,"Дождитесь расчёта по предыдущим чекам");
		var inv=new ShopInventory(p);
		inv.payment(-amount,s.card);
		var receipt=new CompoundTag();
		var low=new ArrayList<String>();
		for (var e:s.cart.entrySet()) {
			int id=e.getKey(), n=e.getValue();
			var row=product(shop,id);
			int stock=row.getInt("stock");
			require(n>0 && stock>=n,"Товар закончился");
			var stack=item(p,row);
			inv.add(stack,n);
			if (stock-n<=ShopConfig.LOW.get() && (stock>ShopConfig.LOW.get() || stock==n))
				low.add(stack.getHoverName().getString()+" ×"+(stock-n));
			var line=new CompoundTag();
			line.putInt("id",id);
			line.putInt("qty",n);
			list(receipt,"items").add(line);
		}
		long id=shop.getLong("serial")+1;
		receipt.putLong("id",id);
		receipt.putString("buyer",p.getStringUUID());
		if(s.kind("register") && s.terminal.hasUUID("employee") && !s.terminal.getBoolean("npc"))
			receipt.putUUID("seller",s.terminal.getUUID("employee"));
		receipt.putString("lines",lines(p,s));
		receipt.putBoolean("card",s.card);
		ShopLedger.hold(shop,receipt,db.now(),amount,s.tax());
		shop.putLong("serial",id);
		for (var e:s.cart.entrySet()) {
			var row=product(shop,e.getKey());
			row.putInt("stock",row.getInt("stock")-e.getValue());
		}
		inv.commit();
		s.cart.clear();
		db.setDirty();
		ShopLedger.log(shop,"Чек №"+id+" · "+p.getScoreboardName()+" · "+amount+" Lr");
		if (!low.isEmpty()) {
			var owner=p.server.getPlayerList().getPlayer(UUID.fromString(s.terminal.getString("owner")));
			String alert="Остаток: "+String.join(", ",low);
			ShopLedger.log(shop,alert);
			if (owner!=null) owner.sendSystemMessage(Component.literal(alert));
		}
		return "Чек №"+id+" · Оплачено "+amount+" Lr";
	}

	private static String refund(CitizenRegistry db,ServerPlayer p,Session s,String[] a) {
		require(a.length==3,"Выберите чек");
		for (var entry:list(s.shop,"receipts")) {
			var r=(CompoundTag)entry;
			if (!Long.toString(r.getLong("id")).equals(a[2]) || !ShopLedger.refundable(r,p.getStringUUID(),db.now())) continue;
			var inv=new ShopInventory(p);
			var items=list(r,"items");
			for (var line:items) {
				var l=(CompoundTag)line;
				inv.remove(item(p,product(s.shop,l.getInt("id"))),l.getInt("qty"));
			}
			inv.payment(r.getLong("amount"),r.getBoolean("card"));
			require(ShopLedger.release(db.root,s.shop,r,db.now(),true),"Чек погашен");
			for (var line:items) {
				var l=(CompoundTag)line;
				var row=product(s.shop,l.getInt("id"));
				row.putInt("stock",row.getInt("stock")+l.getInt("qty"));
			}
			inv.commit();
			db.setDirty();
			return "Возвращено "+r.getLong("amount")+" Lr";
		}
		throw new IllegalArgumentException("Чек недоступен или срок истёк");
	}

	private static void show(CitizenRegistry db,ServerPlayer p,Session s,String message,boolean initial) {
		var d=new CompoundTag();
		var t=s.terminal;
		var shop=s.shop;
		d.putBoolean("initial",initial);
		d.putLong("token",s.token=++db.sessions.nonce);
		d.putBoolean("owner",s.owner(p));
		d.putBoolean("staff",s.staff(p));
		d.putBoolean("waiting",s.request!=0);
		d.putString("message",message);
		d.putString("name",shop.getString("name"));
		d.putString("kind",t.getString("kind"));
		d.putString("seller",t.getString("seller"));
		d.putInt("sample",t.getInt("sample"));
		d.putInt("tax",s.tax());
		if (s.request==0) {
			s.quoted=shop.getLong("revision");
			s.seen=total(s);
		}
		d.putLong("total",s.seen);
		if (p.hasPermissions(2)) {
			d.putBoolean("admin",true);
			d.putLong("treasury",db.root.getLong("treasury"));
		}
		if (s.owner(p) || p.hasPermissions(2) && s.kind("stock")) {
			d.putLong("balance",shop.getLong("balance"));
			d.putLong("held",shop.getLong("held"));
			d.put("history",list(shop,"history").copy());
		}
		for (var entry:list(shop,"products")) {
			var row=((CompoundTag)entry).copy();
			int id=row.getInt("id");
			if (s.kind("shelf") && !s.owner(p) && t.getInt("sample")!=id && !s.cart.containsKey(id)) continue;
			row.putInt("qty",s.cart.getOrDefault(id,0));
			list(d,"products").add(row);
		}
		for (var entry:list(shop,"receipts")) {
			var r=(CompoundTag)entry;
			if (!ShopLedger.refundable(r,p.getStringUUID(),db.now())) continue;
			var line=new CompoundTag();
			long id=r.getLong("id");
			line.putLong("id",id);
			line.putString("text","№"+id+" · "+r.getLong("amount")+" Lr · "+((r.getLong("expires")-db.now()+59999)/60000)+" мин");
			line.putString("lines",r.getString("lines"));
			list(d,"receipts").add(0,line);
		}
		if (s.staff(p)) for (var e:db.sessions.active.entrySet()) {
			var b=e.getValue();
			var buyer=p.server.getPlayerList().getPlayer(e.getKey());
			if (buyer==null || b.terminal!=t || b.request==0) continue;
			var line=new CompoundTag();
			line.putLong("id",b.request);
			line.putString("text",buyer.getScoreboardName()+" · "+b.seen+" Lr");
			line.putString("lines",lines(p,b));
			list(d,"pending").add(line);
		}
		CivicPacket.show(p,"shop",d);
	}
}
