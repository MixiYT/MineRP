package minerp.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;

import minerp.init.MinerpModItems;
import minerp.data.MinerpNetworkData;
import minerp.data.CasinoManager;
import minerp.AtmHelper;
import minerp.data.Exchange;
import minerp.world.inventory.NotebukScreenMenu;
import minerp.MinerpMod;

import java.util.List;
import java.util.function.Supplier;

@EventBusSubscriber
public record LaptopActionMessage(int action, String payload) implements CustomPacketPayload {
	public record ShopEntry(Supplier<? extends Item> item, long price, String langKey) {
	}

	public static final List<ShopEntry> LAYZON_CATALOG = List.of(
			new ShopEntry(MinerpModItems.BOTTLE_WATER, 10L, "gui.minerp.layzone.item_water"),
			new ShopEntry(MinerpModItems.BANDAGE, 50L, "gui.minerp.layzone.item_bandage"),
			new ShopEntry(MinerpModItems.PIZZA_PEPPERONI, 120L, "gui.minerp.layzone.item_pizza"),
			new ShopEntry(MinerpModItems.BATTERY, 200L, "gui.minerp.layzone.item_battery"),
			new ShopEntry(MinerpModItems.CLASSIC_BANK_CARD, 500L, "gui.minerp.layzone.item_card"),
			new ShopEntry(MinerpModItems.SMALL_BACKPACK, 800L, "gui.minerp.layzone.item_backpack"),
			new ShopEntry(MinerpModItems.DIA_PEARL, 1200L, "item.minerp.dia_pearl"),
			new ShopEntry(MinerpModItems.IRIDIUM_INGOT, 3500L, "item.minerp.iridium_ingot")
	);

	public static final Type<LaptopActionMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "laptop_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LaptopActionMessage> STREAM_CODEC = StreamCodec.of(
			(buf, msg) -> {
				buf.writeInt(msg.action);
				buf.writeUtf(msg.payload);
			},
			buf -> new LaptopActionMessage(buf.readInt(), buf.readUtf())
	);

	@Override
	public Type<LaptopActionMessage> type() {
		return TYPE;
	}

	public static void handleData(final LaptopActionMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> {
				if (context.player() instanceof ServerPlayer player) {
					handleAction(player, message.action, message.payload);
				}
			}).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	public static long deliveryFee(int tier) {
		return switch (tier) {
			case 0 -> 100L;
			case 1 -> 35L;
			default -> 0L;
		};
	}

	public static void placeLayZonOrder(ServerPlayer player, int itemIdx, int speedTier, String clusterKey) {
		if (!minerp.data.AppAccess.require(player)) return;
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.VpnEnabled) {
			player.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
			return;
		}
		if (itemIdx < 0 || itemIdx >= LAYZON_CATALOG.size() || speedTier < 0 || speedTier > 2)
			return;

		ShopEntry entry = LAYZON_CATALOG.get(itemIdx);
		long fee = deliveryFee(speedTier);
		long total = entry.price() + fee;
		if (vars.LRub < total) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}

		long delayTicks = switch (speedTier) {
			case 0 -> 0L;
			case 1 -> 7200L;
			default -> 24000L + player.serverLevel().random.nextInt(48001);
		};
		String speedLabel = switch (speedTier) {
			case 0 -> "Instant";
			case 1 -> "Fast";
			default -> "Standard";
		};

		MinerpNetworkData data = MinerpNetworkData.get(player.server);
		if (!data.placeOrder(player.server.overworld(), player, new ItemStack(entry.item().get(), 1), delayTicks, speedLabel, clusterKey))
			return;

		vars.LRub -= total;
		vars.markSyncDirty();
		if (delayTicks > 0L) {
			player.displayClientMessage(Component.translatable("gui.minerp.laptop.order_placed"), true);
		}
	}

	static void handleAction(ServerPlayer player, int action, String payload) {
		if(minerp.MinerpMod.MILITARY && action!=0 && action!=2 && action!=8 && action!=23) return;
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		MinerpNetworkData data = MinerpNetworkData.get(player.server);

		if (!minerp.data.AppAccess.allow(player,action,vars.VpnEnabled)) return;
		switch (action) {
			case 23 -> minerp.data.ServerRacks.rent(player);
			case 21, 22 -> {
				if (!(player.containerMenu instanceof NotebukScreenMenu laptop) || !laptop.stillValid(player)) return;
				if (action == 22) {
					if (!payload.matches("[0-7]{256}")) return;
					vars.art = payload;
					vars.markSyncDirty();
					player.displayClientMessage(Component.translatable("gui.minerp.os.saved"), true);
					return;
				}
				if (payload.length() > 24) return;
				String[] fields = payload.split(":", -1);
				if (fields.length != 3) return;
				try {
					int asset = Integer.parseInt(fields[0]);
					int delta = Integer.parseInt(fields[1]);
					int quote = Integer.parseInt(fields[2]);
					if (asset < 0 || asset >= vars.portfolio.length) return;
					var trade = Exchange.trade(asset, delta, quote, player.level().getGameTime() / Exchange.PERIOD, vars.LRub, vars.portfolio[asset]);
					if (trade == null) {
						player.displayClientMessage(Component.translatable("gui.minerp.os.rejected"), true);
						return;
					}
					vars.LRub = trade.balance();
					vars.portfolio[asset] = trade.units();
					vars.markSyncDirty();
					LaptopSyncMessage.sendToPlayer(player);
				} catch (NumberFormatException ignored) {
					return;
				}
			}
			case 0 -> { // Toggle Free VPN / Off
				if (vars.VpnEnabled)
					AtmHelper.disableVpn(player);
				else
					AtmHelper.activateFreeVpn(player);
				LaptopSyncMessage.sendToPlayer(player);
			}
			case 8 -> { // Activate or Buy Paid VPN
				AtmHelper.activateOrBuyPaidVpn(player);
				LaptopSyncMessage.sendToPlayer(player);
			}
			case 1 -> { // Send TGram message: "channelId|text"
				String[] parts = payload.split("\\|", 2);
				String chId = parts.length == 2 ? parts[0] : "global";
				String msgText = parts.length == 2 ? parts[1] : payload;
				data.addTgramMessage(chId, player.getName().getString(), msgText);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
					LaptopSyncMessage.sendToPlayer(p);
				}
			}
			case 9 -> { // Open/create DM: "targetName"
				data.openOrCreateDm(player.getName().getString(), payload);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
					LaptopSyncMessage.sendToPlayer(p);
				}
			}
			case 10 -> { // Create Group: "groupName|member1,member2"
				String[] parts = payload.split("\\|", 2);
				String gName = parts[0];
				String members = parts.length == 2 ? parts[1] : "";
				data.createGroup(player.getName().getString(), gName, members);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
					LaptopSyncMessage.sendToPlayer(p);
				}
			}
			case 11 -> { // Add member to group: "channelId|memberName"
				String[] parts = payload.split("\\|", 2);
				if (parts.length == 2) {
					data.addMemberToGroup(parts[0], parts[1]);
					for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
						LaptopSyncMessage.sendToPlayer(p);
					}
				}
			}
			case 12 -> { // Save personal notes
				String text = payload == null ? "" : payload;
				if (text.length() > 300)
					text = text.substring(0, 300);
				vars.NotesText = text;
				vars.markSyncDirty();
				player.displayClientMessage(Component.translatable("gui.minerp.notes.saved"), true);
			}
			case 13 -> { // Roulette: "bet:color"
				String[] parts = payload.split(":", 2);
				if (parts.length == 2) {
					long bet = AtmHelper.parsePositiveAmount(parts[0]);
					int color = 0;
					try {
						color = Integer.parseInt(parts[1]);
					} catch (NumberFormatException ignored) {
					}
					CasinoManager.spinRoulette(player, bet, color);
					LaptopSyncMessage.sendToPlayer(player);
				}
			}
			case 14 -> { // BJ Create: "bet"
				CasinoManager.createTable(player, AtmHelper.parsePositiveAmount(payload));
				for (ServerPlayer p : player.server.getPlayerList().getPlayers())
					LaptopSyncMessage.sendToPlayer(p);
			}
			case 15 -> { // BJ Join
				CasinoManager.joinTable(player);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers())
					LaptopSyncMessage.sendToPlayer(p);
			}
			case 16 -> { // BJ Hit
				CasinoManager.hit(player);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers())
					LaptopSyncMessage.sendToPlayer(p);
			}
			case 17 -> { // BJ Stand
				CasinoManager.stand(player);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers())
					LaptopSyncMessage.sendToPlayer(p);
			}
			case 18 -> { // BJ Cancel
				CasinoManager.cancelTable(player);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers())
					LaptopSyncMessage.sendToPlayer(p);
			}
			case 19 -> { // Multiplayer Roulette Bet: "bet:color"
				String[] parts = payload.split(":", 2);
				if (parts.length == 2) {
					long bet = AtmHelper.parsePositiveAmount(parts[0]);
					int color = 0;
					try {
						color = Integer.parseInt(parts[1]);
					} catch (NumberFormatException ignored) {
					}
					CasinoManager.placeMultiplayerBet(player, bet, color);
					for (ServerPlayer p : player.server.getPlayerList().getPlayers())
						LaptopSyncMessage.sendToPlayer(p);
				}
			}
			case 20 -> { // Multiplayer Roulette Spin Table
				CasinoManager.spinMultiplayerTable(player);
				for (ServerPlayer p : player.server.getPlayerList().getPlayers())
					LaptopSyncMessage.sendToPlayer(p);
			}
			case 2 -> LaptopSyncMessage.sendToPlayer(player); // Refresh
			case 3 -> { // LayZon order: "itemIndex:speedTier:clusterKey"
				String[] parts = payload.split(":", 3);
				if (parts.length < 2)
					return;
				int itemIdx;
				int speedTier;
				try {
					itemIdx = Integer.parseInt(parts[0]);
					speedTier = Integer.parseInt(parts[1]);
				} catch (NumberFormatException e) {
					return;
				}
				String clusterKey = parts.length >= 3 ? parts[2] : "";
				placeLayZonOrder(player, itemIdx, speedTier, clusterKey);
				LaptopSyncMessage.sendToPlayer(player);
			}
			case 4 -> { // Bank transfer: "targetName:amount"
				if (vars.VpnEnabled) {
					player.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
					return;
				}
				String[] parts = payload.split(":", 2);
				if (parts.length != 2)
					return;
				String targetName = parts[0].trim();
				long amount = AtmHelper.parsePositiveAmount(parts[1]);
				if (targetName.isEmpty() || amount <= 0L)
					return;
				if (vars.LRub < amount) {
					player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
					return;
				}
				ServerPlayer target = null;
				for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
					if (p.getName().getString().equalsIgnoreCase(targetName)) {
						target = p;
						break;
					}
				}
				if (target == null) {
					player.displayClientMessage(Component.translatable("gui.minerp.laptop.player_not_found"), true);
					return;
				}
				vars.LRub -= amount;
				vars.markSyncDirty();
				MinerpModVariables.PlayerVariables targetVars = target.getData(MinerpModVariables.PLAYER_VARIABLES);
				targetVars.LRub += amount;
				targetVars.markSyncDirty();
				player.displayClientMessage(Component.translatable("gui.minerp.laptop.transfer_sent", amount, target.getName().getString()), true);
				target.displayClientMessage(Component.translatable("gui.minerp.laptop.transfer_received", amount, player.getName().getString()), true);
				LaptopSyncMessage.sendToPlayer(player);
			}
			case 5 -> {
				if (vars.VpnEnabled) {
					player.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
					return;
				}
				AtmHelper.depositAmount(player, AtmHelper.parsePositiveAmount(payload));
				LaptopSyncMessage.sendToPlayer(player);
			}
			case 6 -> {
				if (vars.VpnEnabled) {
					player.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
					return;
				}
				AtmHelper.withdrawAmount(player, AtmHelper.parsePositiveAmount(payload));
				LaptopSyncMessage.sendToPlayer(player);
			}
			case 7 -> {
				if (vars.VpnEnabled) {
					player.displayClientMessage(Component.translatable("gui.minerp.laptop.vpn_blocked"), true);
					return;
				}
				AtmHelper.depositAll(player);
				LaptopSyncMessage.sendToPlayer(player);
			}
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(LaptopActionMessage.TYPE, LaptopActionMessage.STREAM_CODEC, LaptopActionMessage::handleData);
	}
}
