package minerp.data;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;

import minerp.network.MinerpModVariables;

import java.util.UUID;
import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

public final class CasinoManager {
	private static final Set<Integer> RED_NUMBERS = Set.of(
			1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36
	);

	private static final Map<UUID, String> LAST_ROULETTE = new HashMap<>();
	private static final Map<UUID, Integer> LAST_ROULETTE_ROLL = new HashMap<>();
	private static final Map<UUID, Integer> LAST_ROULETTE_SPIN_ID = new HashMap<>();
	private static int globalSpinCounter = 0;

	public record RouletteBet(UUID playerUuid, String playerName, long amount, int color) {
	}

	private static final List<RouletteBet> MP_ROULETTE_BETS = new ArrayList<>();

	public static class BlackjackTable {
		public UUID hostUuid;
		public String hostName = "";
		public UUID guestUuid;
		public String guestName = "";
		public long bet = 0L;
		public final List<Integer> hostCards = new ArrayList<>();
		public final List<Integer> guestCards = new ArrayList<>();
		/** 0=IDLE, 1=WAITING, 2=HOST_TURN, 3=GUEST_TURN, 4=FINISHED */
		public int state = 0;
		public String statusText = "";
	}

	private static final BlackjackTable TABLE = new BlackjackTable();

	private CasinoManager() {
	}

	public static void spinRoulette(ServerPlayer player, long bet, int colorChoice) {
		if (bet <= 0L || colorChoice < 0 || colorChoice > 2)
			return;
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.LRub < bet) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}
		vars.LRub -= bet;
		int roll = player.serverLevel().random.nextInt(37); // 0..36
		int rolledColor = roll == 0 ? 2 : (RED_NUMBERS.contains(roll) ? 0 : 1);
		String colorName = rolledColor == 2 ? "Green" : (rolledColor == 0 ? "Red" : "Black");

		long payout = 0L;
		if (rolledColor == colorChoice) {
			payout = rolledColor == 2 ? bet * 14L : bet * 2L;
			vars.LRub += payout;
		}
		vars.markSyncDirty();

		String res = "#" + roll + " (" + colorName + ") -> " + (payout > 0 ? "+" + payout + " LR" : "-" + bet + " LR");
		LAST_ROULETTE.put(player.getUUID(), res);
		LAST_ROULETTE_ROLL.put(player.getUUID(), roll);
		LAST_ROULETTE_SPIN_ID.put(player.getUUID(), ++globalSpinCounter);
	}

	public static void placeMultiplayerBet(ServerPlayer player, long bet, int colorChoice) {
		if (bet <= 0L || colorChoice < 0 || colorChoice > 2)
			return;
		MinerpModVariables.PlayerVariables vars = player.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.LRub < bet) {
			player.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}
		vars.LRub -= bet;
		vars.markSyncDirty();
		MP_ROULETTE_BETS.add(new RouletteBet(player.getUUID(), player.getName().getString(), bet, colorChoice));
	}

	public static void spinMultiplayerTable(ServerPlayer trigger) {
		if (MP_ROULETTE_BETS.isEmpty())
			return;
		int roll = trigger.serverLevel().random.nextInt(37); // 0..36
		int rolledColor = roll == 0 ? 2 : (RED_NUMBERS.contains(roll) ? 0 : 1);
		String colorName = rolledColor == 2 ? "Green" : (rolledColor == 0 ? "Red" : "Black");
		int spinId = ++globalSpinCounter;

		Map<UUID, Long> netPerPlayer = new HashMap<>();
		for (RouletteBet b : MP_ROULETTE_BETS) {
			long payout = 0L;
			if (rolledColor == b.color()) {
				payout = rolledColor == 2 ? b.amount() * 14L : b.amount() * 2L;
				refundPlayer(trigger.server, b.playerUuid(), payout);
			}
			netPerPlayer.merge(b.playerUuid(), payout > 0 ? payout : -b.amount(), Long::sum);
		}

		for (ServerPlayer sp : trigger.server.getPlayerList().getPlayers()) {
			UUID uid = sp.getUUID();
			LAST_ROULETTE_ROLL.put(uid, roll);
			LAST_ROULETTE_SPIN_ID.put(uid, spinId);
			if (netPerPlayer.containsKey(uid)) {
				long net = netPerPlayer.get(uid);
				LAST_ROULETTE.put(uid, "#" + roll + " (" + colorName + ") -> " + (net >= 0 ? "+" + net : net) + " LR");
			} else {
				LAST_ROULETTE.put(uid, "#" + roll + " (" + colorName + ")");
			}
		}
		MP_ROULETTE_BETS.clear();
	}

	public static void createTable(ServerPlayer host, long bet) {
		if (bet <= 0L)
			return;
		if (TABLE.state != 0 && TABLE.state != 4) {
			host.displayClientMessage(Component.translatable("gui.minerp.bj.busy"), true);
			return;
		}
		MinerpModVariables.PlayerVariables vars = host.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.LRub < bet) {
			host.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}
		vars.LRub -= bet;
		vars.markSyncDirty();

		TABLE.hostUuid = host.getUUID();
		TABLE.hostName = host.getName().getString();
		TABLE.guestUuid = null;
		TABLE.guestName = "";
		TABLE.bet = bet;
		TABLE.hostCards.clear();
		TABLE.guestCards.clear();
		TABLE.state = 1;
		TABLE.statusText = "Waiting for opponent (" + bet + " LR)";
	}

	public static void joinTable(ServerPlayer guest) {
		if (TABLE.state != 1 || TABLE.hostUuid == null)
			return;
		if (guest.getUUID().equals(TABLE.hostUuid))
			return;
		MinerpModVariables.PlayerVariables vars = guest.getData(MinerpModVariables.PLAYER_VARIABLES);
		if (vars.LRub < TABLE.bet) {
			guest.displayClientMessage(Component.translatable("gui.minerp.bankomats.not_enough_balance"), true);
			return;
		}
		vars.LRub -= TABLE.bet;
		vars.markSyncDirty();

		TABLE.guestUuid = guest.getUUID();
		TABLE.guestName = guest.getName().getString();
		TABLE.hostCards.clear();
		TABLE.guestCards.clear();
		var rng = guest.serverLevel().random;
		TABLE.hostCards.add(1 + rng.nextInt(13));
		TABLE.hostCards.add(1 + rng.nextInt(13));
		TABLE.guestCards.add(1 + rng.nextInt(13));
		TABLE.guestCards.add(1 + rng.nextInt(13));
		TABLE.state = 2;
		TABLE.statusText = TABLE.hostName + "'s turn";
	}

	public static void hit(ServerPlayer player) {
		if (TABLE.state == 2 && player.getUUID().equals(TABLE.hostUuid)) {
			TABLE.hostCards.add(1 + player.serverLevel().random.nextInt(13));
			if (score(TABLE.hostCards) > 21) {
				awardWinner(player.server, TABLE.guestUuid, TABLE.guestName + " wins (Host bust)!");
			}
		} else if (TABLE.state == 3 && player.getUUID().equals(TABLE.guestUuid)) {
			TABLE.guestCards.add(1 + player.serverLevel().random.nextInt(13));
			if (score(TABLE.guestCards) > 21) {
				awardWinner(player.server, TABLE.hostUuid, TABLE.hostName + " wins (Guest bust)!");
			}
		}
	}

	public static void stand(ServerPlayer player) {
		if (TABLE.state == 2 && player.getUUID().equals(TABLE.hostUuid)) {
			TABLE.state = 3;
			TABLE.statusText = TABLE.guestName + "'s turn";
		} else if (TABLE.state == 3 && player.getUUID().equals(TABLE.guestUuid)) {
			int hs = score(TABLE.hostCards);
			int gs = score(TABLE.guestCards);
			if (hs > gs) {
				awardWinner(player.server, TABLE.hostUuid, TABLE.hostName + " wins (" + hs + " vs " + gs + ")!");
			} else if (gs > hs) {
				awardWinner(player.server, TABLE.guestUuid, TABLE.guestName + " wins (" + gs + " vs " + hs + ")!");
			} else {
				refundPlayer(player.server, TABLE.hostUuid, TABLE.bet);
				refundPlayer(player.server, TABLE.guestUuid, TABLE.bet);
				TABLE.state = 4;
				TABLE.statusText = "Draw (" + hs + " vs " + gs + ") - refunded";
			}
		}
	}

	public static void cancelTable(ServerPlayer player) {
		if (TABLE.state == 1 && player.getUUID().equals(TABLE.hostUuid)) {
			refundPlayer(player.server, TABLE.hostUuid, TABLE.bet);
			TABLE.state = 0;
			TABLE.bet = 0L;
			TABLE.hostUuid = null;
			TABLE.hostName = "";
			TABLE.statusText = "";
		}
	}

	private static void awardWinner(MinecraftServer server, UUID winnerUuid, String msg) {
		refundPlayer(server, winnerUuid, TABLE.bet * 2L);
		TABLE.state = 4;
		TABLE.statusText = msg;
	}

	private static void refundPlayer(MinecraftServer server, UUID uuid, long amount) {
		if (uuid == null || amount <= 0L)
			return;
		ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
		if (sp != null) {
			MinerpModVariables.PlayerVariables vars = sp.getData(MinerpModVariables.PLAYER_VARIABLES);
			vars.LRub += amount;
			vars.markSyncDirty();
		}
	}

	public static int score(List<Integer> cards) {
		int total = 0;
		int aces = 0;
		for (int c : cards) {
			if (c == 1) {
				total += 11;
				aces++;
			} else if (c >= 10) {
				total += 10;
			} else {
				total += c;
			}
		}
		while (total > 21 && aces > 0) {
			total -= 10;
			aces--;
		}
		return total;
	}

	private static String formatHand(String name, List<Integer> cards) {
		if (name == null || name.isEmpty())
			return "-";
		if (cards.isEmpty())
			return name;
		StringBuilder sb = new StringBuilder(name).append(": ");
		for (int i = 0; i < cards.size(); i++) {
			if (i > 0)
				sb.append(' ');
			int c = cards.get(i);
			sb.append(switch (c) {
				case 1 -> "A";
				case 11 -> "J";
				case 12 -> "Q";
				case 13 -> "K";
				default -> String.valueOf(c);
			});
		}
		sb.append(" (").append(score(cards)).append(')');
		return sb.toString();
	}

	public static String getLastRoulette(UUID playerUuid) {
		return LAST_ROULETTE.getOrDefault(playerUuid, "");
	}

	public static int getLastRouletteRoll(UUID playerUuid) {
		return LAST_ROULETTE_ROLL.getOrDefault(playerUuid, 0);
	}

	public static int getLastRouletteSpinId(UUID playerUuid) {
		return LAST_ROULETTE_SPIN_ID.getOrDefault(playerUuid, 0);
	}

	public static String getMpRouletteBetsSummary() {
		if (MP_ROULETTE_BETS.isEmpty())
			return "";
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < MP_ROULETTE_BETS.size(); i++) {
			if (i > 0)
				sb.append(", ");
			RouletteBet b = MP_ROULETTE_BETS.get(i);
			String c = b.color() == 2 ? "G" : (b.color() == 0 ? "R" : "B");
			sb.append(b.playerName()).append(':').append(b.amount()).append('(').append(c).append(')');
		}
		return sb.toString();
	}

	public static int getBjState() {
		return TABLE.state;
	}

	public static long getBjBet() {
		return TABLE.bet;
	}

	public static String getBjHostInfo() {
		return formatHand(TABLE.hostName, TABLE.hostCards);
	}

	public static String getBjGuestInfo() {
		return formatHand(TABLE.guestName, TABLE.guestCards);
	}

	public static String getBjStatus() {
		return TABLE.statusText;
	}
}
