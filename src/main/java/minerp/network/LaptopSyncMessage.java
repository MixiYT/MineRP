package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;

import minerp.init.MinerpModItems;
import minerp.data.NetworkPingHelper;
import minerp.data.MinerpNetworkData;
import minerp.data.CasinoManager;
import minerp.MinerpMod;

import java.util.List;
import java.util.ArrayList;

@EventBusSubscriber
public record LaptopSyncMessage(
		boolean vpnEnabled,
		int vpnTier,
		double balance,
		long worldDayTime,
		List<TgramChannelView> tgramChannels,
		List<String> pendingOrders,
		List<PlayerPos> visiblePlayers,
		List<PostamatEntry> postamats,
		List<String> onlineNames,
		String rouletteResult,
		int rouletteRoll,
		int rouletteSpinId,
		String rouletteMpBets,
		int bjState,
		long bjBet,
		String bjHostInfo,
		String bjGuestInfo,
		String bjStatus,
		int pingMs
) implements CustomPacketPayload {
	private record PingSample(long tick, int value) {}
	private static final java.util.Map<ServerPlayer, PingSample> PING_CACHE = new java.util.WeakHashMap<>();

	public static int cachedPing(ServerPlayer player) {
		long now = player.server.overworld().getGameTime();
		PingSample sample = PING_CACHE.get(player);
		if (sample == null || now < sample.tick() || now - sample.tick() >= 200) {
			sample = new PingSample(now, NetworkPingHelper.computePingMs(player));
			PING_CACHE.put(player, sample);
		}
		return sample.value();
	}

	public record PlayerPos(String name, int x, int z, String dim) {
	}

	public record PostamatEntry(String key, String label) {
	}

	public record TgramChannelView(String id, String title, List<String> messages) {
	}

	private static final LaptopSyncMessage EMPTY = new LaptopSyncMessage(
			false, 0, 0.0, 0L, List.of(), List.of(), List.of(), List.of(), List.of(),
			"", 0, 0, "", 0, 0L, "-", "-", "", 30
	);

	public static LaptopSyncMessage CLIENT_STATE = EMPTY;
	public static boolean hasSnapshot() { return CLIENT_STATE != EMPTY; }
	public static void clearClient() { CLIENT_STATE = EMPTY; }

	public static final Type<LaptopSyncMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "laptop_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LaptopSyncMessage> STREAM_CODEC = StreamCodec.of((buf, msg) -> {
		buf.writeBoolean(msg.vpnEnabled);
		buf.writeInt(msg.vpnTier);
		buf.writeDouble(msg.balance);
		buf.writeLong(msg.worldDayTime);

		buf.writeVarInt(msg.tgramChannels.size());
		for (TgramChannelView ch : msg.tgramChannels) {
			buf.writeUtf(ch.id);
			buf.writeUtf(ch.title);
			buf.writeVarInt(ch.messages.size());
			for (String m : ch.messages)
				buf.writeUtf(m);
		}

		buf.writeVarInt(msg.pendingOrders.size());
		for (String s : msg.pendingOrders)
			buf.writeUtf(s);

		buf.writeVarInt(msg.visiblePlayers.size());
		for (PlayerPos p : msg.visiblePlayers) {
			buf.writeUtf(p.name);
			buf.writeInt(p.x);
			buf.writeInt(p.z);
			buf.writeUtf(p.dim);
		}

		buf.writeVarInt(msg.postamats.size());
		for (PostamatEntry pe : msg.postamats) {
			buf.writeUtf(pe.key);
			buf.writeUtf(pe.label);
		}

		buf.writeVarInt(msg.onlineNames.size());
		for (String n : msg.onlineNames)
			buf.writeUtf(n);

		buf.writeUtf(msg.rouletteResult);
		buf.writeInt(msg.rouletteRoll);
		buf.writeInt(msg.rouletteSpinId);
		buf.writeUtf(msg.rouletteMpBets);
		buf.writeInt(msg.bjState);
		buf.writeLong(msg.bjBet);
		buf.writeUtf(msg.bjHostInfo);
		buf.writeUtf(msg.bjGuestInfo);
		buf.writeUtf(msg.bjStatus);
		buf.writeInt(msg.pingMs);
	}, buf -> {
		boolean vpn = buf.readBoolean();
		int tier = buf.readInt();
		double bal = buf.readDouble();
		long dayTime = buf.readLong();

		int chCount = buf.readVarInt();
		List<TgramChannelView> channels = new ArrayList<>(chCount);
		for (int i = 0; i < chCount; i++) {
			String id = buf.readUtf();
			String title = buf.readUtf();
			int mc = buf.readVarInt();
			List<String> msgs = new ArrayList<>(mc);
			for (int j = 0; j < mc; j++)
				msgs.add(buf.readUtf());
			channels.add(new TgramChannelView(id, title, msgs));
		}

		int orderCount = buf.readVarInt();
		List<String> orders = new ArrayList<>(orderCount);
		for (int i = 0; i < orderCount; i++)
			orders.add(buf.readUtf());

		int playerCount = buf.readVarInt();
		List<PlayerPos> players = new ArrayList<>(playerCount);
		for (int i = 0; i < playerCount; i++)
			players.add(new PlayerPos(buf.readUtf(), buf.readInt(), buf.readInt(), buf.readUtf()));

		int postCount = buf.readVarInt();
		List<PostamatEntry> posts = new ArrayList<>(postCount);
		for (int i = 0; i < postCount; i++)
			posts.add(new PostamatEntry(buf.readUtf(), buf.readUtf()));

		int nameCount = buf.readVarInt();
		List<String> names = new ArrayList<>(nameCount);
		for (int i = 0; i < nameCount; i++)
			names.add(buf.readUtf());

		String roul = buf.readUtf();
		int roulRoll = buf.readInt();
		int roulSpinId = buf.readInt();
		String roulMpBets = buf.readUtf();
		int bjState = buf.readInt();
		long bjBet = buf.readLong();
		String bjHost = buf.readUtf();
		String bjGuest = buf.readUtf();
		String bjStatus = buf.readUtf();
		int pingMs = buf.readInt();

		return new LaptopSyncMessage(vpn, tier, bal, dayTime, channels, orders, players, posts, names, roul, roulRoll, roulSpinId, roulMpBets, bjState, bjBet, bjHost, bjGuest, bjStatus, pingMs);
	});

	@Override
	public Type<LaptopSyncMessage> type() {
		return TYPE;
	}

	public static void handleData(final LaptopSyncMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.CLIENTBOUND) {
			context.enqueueWork(() -> CLIENT_STATE = message).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static void sendToPlayer(ServerPlayer player) {
		if (!minerp.data.CitySignal.online(player)) return;
		MinecraftServer server = player.server;
		MinerpNetworkData data = MinerpNetworkData.get(server);
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);

		List<TgramChannelView> chViews = new ArrayList<>();
		if(!MinerpMod.MILITARY) for (MinerpNetworkData.TgramChannel ch : data.getChannelsForPlayer(player.getName().getString())) {
			List<String> msgs = new ArrayList<>();
			for (MinerpNetworkData.ChatMessage m : ch.messages) {
				msgs.add(m.sender() + ": " + m.text());
			}
			chViews.add(new TgramChannelView(ch.id, ch.title, msgs));
		}

		ServerLevel overworld = server.overworld();
		long now = overworld.getGameTime();
		List<String> orders = new ArrayList<>();
		if(!MinerpMod.MILITARY) for (MinerpNetworkData.PendingOrder o : data.pendingView(player.getUUID(),server.registryAccess())) {
			long remSec = Math.max(0L, (o.deliverAtTick() - now) / 20L);
			long min = remSec / 60L;
			long sec = remSec % 60L;
			orders.add(o.stack().getHoverName().getString() + " (" + min + "m " + sec + "s)");
		}

		List<PlayerPos> players = new ArrayList<>();
		List<String> onlineNames = new ArrayList<>();
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			if (!minerp.data.CitySignal.online(other)) continue;
			onlineNames.add(other.getName().getString());
			if (hasSmartphone(other)) {
				MinerpModVariables.PlayerVariables ov = other.getData(MinerpModVariables.PLAYER_VARIABLES);
				String dim = other.level().dimension().location().getPath();
				if (ov.VpnEnabled) {
					players.add(new PlayerPos(other.getName().getString(), ov.VpnFakeX, ov.VpnFakeZ, dim));
				} else {
					players.add(new PlayerPos(other.getName().getString(), other.getBlockX(), other.getBlockZ(), dim));
				}
			}
		}

		List<PostamatEntry> posts = new ArrayList<>();
		for (MinerpNetworkData.PostamatCluster c : data.getAllClusters()) {
			posts.add(new PostamatEntry(c.key, c.displayLabel()));
		}

		PacketDistributor.sendToPlayer(player, new LaptopSyncMessage(
				vars.VpnEnabled, vars.VpnTier, vars.LRub, overworld.getDayTime(),
				chViews, orders, players, posts, onlineNames,
				CasinoManager.getLastRoulette(player.getUUID()),
				CasinoManager.getLastRouletteRoll(player.getUUID()),
				CasinoManager.getLastRouletteSpinId(player.getUUID()),
				CasinoManager.getMpRouletteBetsSummary(),
				CasinoManager.getBjState(),
				CasinoManager.getBjBet(),
				CasinoManager.getBjHostInfo(),
				CasinoManager.getBjGuestInfo(),
				CasinoManager.getBjStatus(),
				cachedPing(player)
		));
	}

	private static boolean hasSmartphone(Player player) {
		return player.getInventory().contains(s -> !s.isEmpty() && s.is(MinerpModItems.SMARTPHONE.get()));
	}

	@SubscribeEvent
	public static void refreshOpenDevices(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
		if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0)
			return;
		var menu = player.containerMenu;
		if (menu instanceof minerp.world.inventory.NotebukScreenMenu
				|| menu instanceof minerp.world.inventory.TelefonMenu
				|| menu instanceof minerp.world.inventory.PhoneTgramMenu
				|| menu instanceof minerp.world.inventory.PhoneVpnMenu
				|| menu instanceof minerp.world.inventory.LayBankMenu
				|| menu instanceof minerp.world.inventory.LayZoneMenu)
			sendToPlayer(player);
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(LaptopSyncMessage.TYPE, LaptopSyncMessage.STREAM_CODEC, LaptopSyncMessage::handleData);
	}
}
