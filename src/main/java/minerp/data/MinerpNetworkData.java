package minerp.data;

import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.ContainerHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.NonNullList;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;

import minerp.network.MinerpModVariables;

import java.util.UUID;
import java.util.Map;
import java.util.List;
import java.util.Iterator;
import java.util.HashMap;
import java.util.ArrayList;

@EventBusSubscriber
public class MinerpNetworkData extends SavedData {
	private static final String DATA_NAME = "minerp_network_data";
	public static final int POSTAMAT_SLOTS = 27;

	public static class PostamatCluster {
		public final String key;
		public int blockX, blockY, blockZ;
		public String customName;
		public final Map<UUID, NonNullList<ItemStack>> ownerLockers = new HashMap<>();

		public PostamatCluster(String key, int blockX, int blockY, int blockZ, String customName) {
			this.key = key;
			this.blockX = blockX;
			this.blockY = blockY;
			this.blockZ = blockZ;
			this.customName = customName;
		}

		public NonNullList<ItemStack> getLocker(UUID owner) {
			return ownerLockers.computeIfAbsent(owner, id -> NonNullList.withSize(POSTAMAT_SLOTS, ItemStack.EMPTY));
		}

		public String displayLabel() {
			String name = (customName == null || customName.isBlank()) ? "Postamat" : customName;
			return name + " [" + blockX + ", " + blockY + ", " + blockZ + "]";
		}
	}

	public record PendingOrder(ItemStack stack, long deliverAtTick, String speedLabel, String clusterKey, long offerAt) {
		public PendingOrder(ItemStack stack,long due,String speed,String key) { this(stack,due,speed,key,due); }
	}

	public record ChatMessage(String sender, String text) {
	}

	public static class TgramChannel {
		public final String id;
		public String title;
		public final boolean isGroup;
		public final List<String> members = new ArrayList<>();
		public final List<ChatMessage> messages = new ArrayList<>();

		public TgramChannel(String id, String title, boolean isGroup) {
			this.id = id;
			this.title = title;
			this.isGroup = isGroup;
		}
	}

	private final Map<String, PostamatCluster> clusters = new HashMap<>();
	private final Map<UUID, List<PendingOrder>> pendingOrders = new HashMap<>();
	private final Map<String, TgramChannel> tgramChannels = new HashMap<>();
	CompoundTag delivery = new CompoundTag();
	final Map<String,PostamatCluster> warehouses = new HashMap<>();

	static String dimension(Level level) {
		var id=level.dimension().location();
		return id.getNamespace().equals("minecraft") ? id.getPath() : id.toString();
	}

	public static String warehouseKey(Level level,BlockPos pos) {
		return dimension(level)+":warehouse@"+pos.asLong();
	}

	public void warehouse(Level level,BlockPos pos,boolean placed) {
		String key=warehouseKey(level,pos);
		if(placed) warehouses.put(key,new PostamatCluster(key,pos.getX(),pos.getY(),pos.getZ(),"Склад"));
		else warehouses.remove(key);
		setDirty();
	}

	private boolean resolvedDimensions;

	// Old keys only contained the path. Never guess when several worlds share it.
	void resolveDimensions(List<String> dimensions) {
		resolvedDimensions=true;
		Map<String,String> aliases=new HashMap<>();
		for(String key:new ArrayList<>(clusters.keySet())) {
			String path=Delivery.dim(key);
			if(path.contains(":")) continue;
			var matches=dimensions.stream().filter(id->id.endsWith(":"+path)).toList();
			if(matches.size()!=1 || matches.getFirst().startsWith("minecraft:")) continue;
			String full=matches.getFirst()+key.substring(path.length());
			if(clusters.containsKey(full)) continue;
			var old=clusters.remove(key);
			var point=new PostamatCluster(full,old.blockX,old.blockY,old.blockZ,old.customName);
			point.ownerLockers.putAll(old.ownerLockers);
			clusters.put(full,point);
			aliases.put(key,full);
		}
		if(aliases.isEmpty()) return;
		for(var orders:pendingOrders.values()) orders.replaceAll(o->new PendingOrder(o.stack(),o.deliverAtTick(),
				o.speedLabel(),aliases.getOrDefault(o.clusterKey(),o.clusterKey()),o.offerAt()));
		for(var entry:Delivery.jobs(this)) {
			var job=(CompoundTag)entry;
			for(String field:List.of("from","to")) {
				String updated=aliases.get(job.getString(field));
				if(updated!=null) job.putString(field,updated);
			}
		}
		setDirty();
	}

	private int tickCounter = 0;

	public static MinerpNetworkData get(MinecraftServer server) {
		ServerLevel overworld = server.getLevel(Level.OVERWORLD);
		if (overworld == null)
			return new MinerpNetworkData();
		var data=overworld.getDataStorage().computeIfAbsent(new Factory<>(MinerpNetworkData::new, MinerpNetworkData::load), DATA_NAME);
		if(!data.resolvedDimensions) data.resolveDimensions(server.levelKeys().stream().map(k->k.location().toString()).toList());
		return data;
	}

	public static String clusterKey(Level level, BlockPos pos) {
		ChunkPos cp = new ChunkPos(pos);
		return dimension(level) + ":" + cp.x + "," + cp.z;
	}

	public PostamatCluster registerCluster(Level level, BlockPos pos) {
		String key = clusterKey(level, pos);
		PostamatCluster cluster = clusters.get(key);
		if (cluster == null) {
			cluster = new PostamatCluster(key, pos.getX(), pos.getY(), pos.getZ(), "Postamat");
			clusters.put(key, cluster);
			setDirty();
		} else {
			cluster.blockX = pos.getX();
			cluster.blockY = pos.getY();
			cluster.blockZ = pos.getZ();
		}
		return cluster;
	}

	public void renameCluster(Level level, BlockPos pos, String newName) {
		PostamatCluster cluster = registerCluster(level, pos);
		String cleaned = newName == null ? "" : newName.trim();
		if (cleaned.length() > 24)
			cleaned = cleaned.substring(0, 24);
		cluster.customName = cleaned.isEmpty() ? "Postamat" : cleaned;
		setDirty();
	}

	public PostamatCluster getCluster(String key) {
		return clusters.get(key);
	}

	public List<PostamatCluster> getAllClusters() {
		return new ArrayList<>(clusters.values());
	}

	public NonNullList<ItemStack> getLocker(Level level, BlockPos pos, UUID ownerUuid) {
		return registerCluster(level, pos).getLocker(ownerUuid);
	}

	public List<PendingOrder> getPendingOrders(UUID playerUuid) {
		return pendingOrders.getOrDefault(playerUuid, List.of());
	}

	public List<TgramChannel> getChannelsForPlayer(String playerName) {
		ensureGlobalChannel();
		String lower = playerName.toLowerCase();
		List<TgramChannel> result = new ArrayList<>();
		for (TgramChannel ch : tgramChannels.values()) {
			if (ch.id.equals("global") || ch.members.contains(lower)) {
				result.add(ch);
			}
		}
		return result;
	}

	private void ensureGlobalChannel() {
		tgramChannels.computeIfAbsent("global", k -> new TgramChannel("global", "Global", true));
	}

	public void addTgramMessage(String channelId, String sender, String text) {
		if (text == null || text.trim().isEmpty())
			return;
		ensureGlobalChannel();
		TgramChannel ch = tgramChannels.get(channelId);
		if (ch == null)
			ch = tgramChannels.get("global");
		ch.messages.add(new ChatMessage(sender, text.trim()));
		if (ch.messages.size() > 60) {
			ch.messages.remove(0);
		}
		setDirty();
	}

	public String openOrCreateDm(String playerA, String playerB) {
		String a = playerA.trim().toLowerCase();
		String b = playerB.trim().toLowerCase();
		if (a.isEmpty() || b.isEmpty() || a.equals(b))
			return "global";
		String first = a.compareTo(b) <= 0 ? a : b;
		String second = a.compareTo(b) <= 0 ? b : a;
		String id = "dm:" + first + ":" + second;
		tgramChannels.computeIfAbsent(id, k -> {
			TgramChannel ch = new TgramChannel(id, "@" + playerA.trim() + " & " + playerB.trim(), false);
			ch.members.add(first);
			ch.members.add(second);
			setDirty();
			return ch;
		});
		return id;
	}

	public String createGroup(String creator, String groupName, String membersCsv) {
		String cleanName = groupName == null ? "" : groupName.trim();
		if (cleanName.isEmpty())
			cleanName = "Group";
		if (cleanName.length() > 18)
			cleanName = cleanName.substring(0, 18);
		String id = "grp:" + System.currentTimeMillis() % 1000000L;
		TgramChannel ch = new TgramChannel(id, "#" + cleanName, true);
		ch.members.add(creator.trim().toLowerCase());
		if (membersCsv != null && !membersCsv.isBlank()) {
			for (String m : membersCsv.split(",")) {
				String cleanM = m.trim().toLowerCase();
				if (!cleanM.isEmpty() && !ch.members.contains(cleanM)) {
					ch.members.add(cleanM);
				}
			}
		}
		tgramChannels.put(id, ch);
		setDirty();
		return id;
	}

	public void addMemberToGroup(String channelId, String memberName) {
		TgramChannel ch = tgramChannels.get(channelId);
		if (ch != null && ch.isGroup && !ch.id.equals("global")) {
			String m = memberName.trim().toLowerCase();
			if (!m.isEmpty() && !ch.members.contains(m)) {
				ch.members.add(m);
				setDirty();
			}
		}
	}

	public boolean placeOrder(ServerLevel overworld, ServerPlayer player, ItemStack stack, long delayTicks, String speedLabel, String clusterKey) {
		PostamatCluster target = clusters.get(clusterKey);

		if (target == null) {
			player.displayClientMessage(Component.translatable("gui.minerp.postamat.none_placed"), true);
			return false;
		}
		if (delayTicks <= 0L) {
			deliverToCluster(target, player.server, player.getUUID(), stack);
		} else {
			long start=overworld.getGameTime();
			var order=new PendingOrder(stack.copy(),start+delayTicks,speedLabel,target.key,offerTime(start,delayTicks,speedLabel));
			if(!dispatch(player.server,player.getUUID(),order,start))
				pendingOrders.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(order);
			setDirty();
		}
		return true;
	}

	static long offerTime(long start,long duration,String speed) {
		return "Fast".equals(speed) ? start : start+(duration+1)/2;
	}

	boolean dispatch(MinecraftServer server,UUID buyer,PendingOrder order,long tick) {
		var dest=clusters.get(order.clusterKey());
		if(dest==null || tick<order.offerAt()) return false;
		if(tick>=order.deliverAtTick()) {
			return deliverToCluster(dest,server,buyer,order.stack());
		}
		var from=Delivery.pickup(warehouses.values(),dest);
		if(from==null) return false;
		Delivery.offer(this,from,dest,buyer,order,server);
		return true;
	}

	public List<PendingOrder> pendingView(UUID buyer,HolderLookup.Provider lookup) {
		var result=new ArrayList<>(getPendingOrders(buyer));
		for(var entry:Delivery.jobs(this)) {
			var job=(CompoundTag)entry;
			if(!job.contains("layDue") || !job.contains("cargo") || !buyer.equals(job.getUUID("recipient"))) continue;
			var stack=ItemStack.parseOptional(lookup,job.getList("cargo",Tag.TAG_COMPOUND).getCompound(0));
			result.add(new PendingOrder(stack,job.getLong("layDue"),job.getBoolean("urgent")?"Fast":"Standard",job.getString("to")));
		}
		return result;
	}

	private boolean deliverToCluster(PostamatCluster cluster, MinecraftServer server, UUID ownerUuid, ItemStack stack) {
		NonNullList<ItemStack> locker = cluster.getLocker(ownerUuid);
		ItemStack remaining = insertIntoLocker(locker, stack.copy());
		setDirty();
		ServerPlayer online = server.getPlayerList().getPlayer(ownerUuid);
		if (online == null && !remaining.isEmpty()) {
			stack.setCount(remaining.getCount());
			return false;
		}
		if (online != null) {
			if (!remaining.isEmpty()) {
				online.getInventory().placeItemBackInInventory(remaining);
			}
			online.displayClientMessage(Component.translatable("gui.minerp.postamat.arrived_at", cluster.displayLabel()), true);
		}
		return true;
	}

	static ItemStack insertIntoLocker(NonNullList<ItemStack> locker, ItemStack stack) {
		for (int i = 0; i < locker.size() && !stack.isEmpty(); i++) {
			ItemStack slotStack = locker.get(i);
			if (!slotStack.isEmpty() && ItemStack.isSameItemSameComponents(slotStack, stack)) {
				int space = slotStack.getMaxStackSize() - slotStack.getCount();
				if (space > 0) {
					int add = Math.min(space, stack.getCount());
					slotStack.grow(add);
					stack.shrink(add);
				}
			}
		}
		for (int i = 0; i < locker.size() && !stack.isEmpty(); i++) {
			if (locker.get(i).isEmpty()) {
				locker.set(i, stack.copy());
				stack.setCount(0);
			}
		}
		return stack;
	}

	@SubscribeEvent
	public static void onServerTick(ServerTickEvent.Post event) {
		MinecraftServer server = event.getServer();
		MinerpNetworkData data = get(server);
		data.tickCounter++;
		if (data.tickCounter < 20)
			return;
		data.tickCounter = 0;
		if(!minerp.MinerpMod.MILITARY) Delivery.tick(server, data);
		if (!minerp.MinerpMod.MILITARY && server.getTickCount() % 100 == 0)
			for (var online : server.getPlayerList().getPlayers())
				if (online.containerMenu == online.inventoryMenu) Delivery.clean(online);

		ServerLevel overworld = server.getLevel(Level.OVERWORLD);
		if (overworld == null)
			return;
		long now = overworld.getGameTime();

		// 1. Tick VPN expirations & random drops for online players
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
			if (vars.VpnEnabled) {
				if(vars.VpnTier==3 && !ServerRacks.connected(CitizenRegistry.get(server),player.getStringUUID(),now)) {
					vars.VpnEnabled=false;
					vars.VpnTier=0;
					vars.markSyncDirty();
					player.displayClientMessage(Component.literal("VPN отключён · проверьте аренду и питание сервера"),true);
				} else if (vars.VpnTier == 1 && vars.VpnNextDropTick > 0L && now >= vars.VpnNextDropTick) {
					vars.VpnEnabled = false;
					vars.markSyncDirty();
					player.displayClientMessage(Component.translatable("gui.minerp.vpn.free_dropped"), true);
				} else if (vars.VpnTier == 2 && vars.VpnExpiresAtTick > 0L && now >= vars.VpnExpiresAtTick) {
					vars.VpnEnabled = false;
					vars.VpnTier = 0;
					vars.markSyncDirty();
					player.displayClientMessage(Component.translatable("gui.minerp.vpn.paid_expired"), true);
				}
			}
		}

		if(minerp.MinerpMod.MILITARY) return;
		// 2. Tick pending LayZon deliveries
		boolean changed = false;
		for (Map.Entry<UUID, List<PendingOrder>> entry : data.pendingOrders.entrySet()) {
			UUID uuid = entry.getKey();
			List<PendingOrder> orders = entry.getValue();
			Iterator<PendingOrder> it = orders.iterator();
			while (it.hasNext()) {
				PendingOrder order = it.next();
				if (data.dispatch(server,uuid,order,now)) {
					it.remove();
					changed = true;
				}
			}
		}
		if (changed) {
			data.setDirty();
		}
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.put("Delivery", delivery.copy());
		ListTag stores=new ListTag();
		for(var point:warehouses.values()) {
			var record=new CompoundTag();
			record.putString("key",point.key);
			record.putLong("pos",BlockPos.asLong(point.blockX,point.blockY,point.blockZ));
			stores.add(record);
		}
		tag.put("Warehouses",stores);
		ListTag clustersTag = new ListTag();
		for (PostamatCluster cluster : clusters.values()) {
			CompoundTag cTag = new CompoundTag();
			cTag.putString("Key", cluster.key);
			cTag.putInt("X", cluster.blockX);
			cTag.putInt("Y", cluster.blockY);
			cTag.putInt("Z", cluster.blockZ);
			cTag.putString("Name", cluster.customName == null ? "Postamat" : cluster.customName);
			ListTag ownersTag = new ListTag();
			for (Map.Entry<UUID, NonNullList<ItemStack>> oe : cluster.ownerLockers.entrySet()) {
				CompoundTag oTag = new CompoundTag();
				oTag.putUUID("Owner", oe.getKey());
				ContainerHelper.saveAllItems(oTag, oe.getValue(), registries);
				ownersTag.add(oTag);
			}
			cTag.put("Owners", ownersTag);
			clustersTag.add(cTag);
		}
		tag.put("Clusters", clustersTag);

		ListTag ordersTag = new ListTag();
		for (Map.Entry<UUID, List<PendingOrder>> entry : pendingOrders.entrySet()) {
			if (entry.getValue().isEmpty())
				continue;
			CompoundTag playerTag = new CompoundTag();
			playerTag.putUUID("Owner", entry.getKey());
			ListTag list = new ListTag();
			for (PendingOrder order : entry.getValue()) {
				CompoundTag oTag = new CompoundTag();
				oTag.put("Item", order.stack().save(registries));
				oTag.putLong("OfferAt",order.offerAt());
				oTag.putLong("DeliverAt", order.deliverAtTick());
				oTag.putString("Speed", order.speedLabel());
				oTag.putString("ClusterKey", order.clusterKey());
				list.add(oTag);
			}
			playerTag.put("Orders", list);
			ordersTag.add(playerTag);
		}
		tag.put("PendingOrders", ordersTag);

		ListTag chTag = new ListTag();
		for (TgramChannel ch : tgramChannels.values()) {
			CompoundTag ct = new CompoundTag();
			ct.putString("Id", ch.id);
			ct.putString("Title", ch.title);
			ct.putBoolean("IsGroup", ch.isGroup);
			ListTag memTag = new ListTag();
			for (String m : ch.members) {
				CompoundTag mt = new CompoundTag();
				mt.putString("N", m);
				memTag.add(mt);
			}
			ct.put("Members", memTag);
			ListTag msgTag = new ListTag();
			for (ChatMessage msg : ch.messages) {
				CompoundTag mTag = new CompoundTag();
				mTag.putString("Sender", msg.sender());
				mTag.putString("Text", msg.text());
				msgTag.add(mTag);
			}
			ct.put("Messages", msgTag);
			chTag.add(ct);
		}
		tag.put("TgramChannels", chTag);
		return tag;
	}

	public static MinerpNetworkData load(CompoundTag tag, HolderLookup.Provider registries) {
		MinerpNetworkData data = new MinerpNetworkData();
		data.delivery = tag.getCompound("Delivery");
		for(var entry:tag.getList("Warehouses",Tag.TAG_COMPOUND)) {
			var record=(CompoundTag)entry;
			var pos=BlockPos.of(record.getLong("pos"));
			String key=record.getString("key");
			data.warehouses.put(key,new PostamatCluster(key,pos.getX(),pos.getY(),pos.getZ(),"Склад"));
		}
		ListTag clustersTag = tag.getList("Clusters", Tag.TAG_COMPOUND);
		for (int i = 0; i < clustersTag.size(); i++) {
			CompoundTag cTag = clustersTag.getCompound(i);
			PostamatCluster cluster = new PostamatCluster(
					cTag.getString("Key"),
					cTag.getInt("X"),
					cTag.getInt("Y"),
					cTag.getInt("Z"),
					cTag.getString("Name")
			);
			ListTag ownersTag = cTag.getList("Owners", Tag.TAG_COMPOUND);
			for (int j = 0; j < ownersTag.size(); j++) {
				CompoundTag oTag = ownersTag.getCompound(j);
				if (oTag.hasUUID("Owner")) {
					NonNullList<ItemStack> items = NonNullList.withSize(POSTAMAT_SLOTS, ItemStack.EMPTY);
					ContainerHelper.loadAllItems(oTag, items, registries);
					cluster.ownerLockers.put(oTag.getUUID("Owner"), items);
				}
			}
			data.clusters.put(cluster.key, cluster);
		}

		ListTag ordersTag = tag.getList("PendingOrders", Tag.TAG_COMPOUND);
		for (int i = 0; i < ordersTag.size(); i++) {
			CompoundTag playerTag = ordersTag.getCompound(i);
			if (playerTag.hasUUID("Owner")) {
				UUID owner = playerTag.getUUID("Owner");
				List<PendingOrder> list = new ArrayList<>();
				ListTag oList = playerTag.getList("Orders", Tag.TAG_COMPOUND);
				for (int j = 0; j < oList.size(); j++) {
					CompoundTag oTag = oList.getCompound(j);
					ItemStack stack = ItemStack.parseOptional(registries, oTag.getCompound("Item"));
					if (!stack.isEmpty()) {
						list.add(new PendingOrder(stack, oTag.getLong("DeliverAt"), oTag.getString("Speed"), oTag.getString("ClusterKey"),
							oTag.contains("OfferAt")?oTag.getLong("OfferAt"):oTag.getLong("DeliverAt")));
					}
				}
				data.pendingOrders.put(owner, list);
			}
		}

		ListTag chTag = tag.getList("TgramChannels", Tag.TAG_COMPOUND);
		for (int i = 0; i < chTag.size(); i++) {
			CompoundTag ct = chTag.getCompound(i);
			TgramChannel ch = new TgramChannel(ct.getString("Id"), ct.getString("Title"), ct.getBoolean("IsGroup"));
			ListTag memTag = ct.getList("Members", Tag.TAG_COMPOUND);
			for (int j = 0; j < memTag.size(); j++) {
				ch.members.add(memTag.getCompound(j).getString("N"));
			}
			ListTag msgTag = ct.getList("Messages", Tag.TAG_COMPOUND);
			for (int j = 0; j < msgTag.size(); j++) {
				CompoundTag mt = msgTag.getCompound(j);
				ch.messages.add(new ChatMessage(mt.getString("Sender"), mt.getString("Text")));
			}
			data.tgramChannels.put(ch.id, ch);
		}
		return data;
	}
}
