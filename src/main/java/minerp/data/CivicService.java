package minerp.data;

import static minerp.data.CitizenRegistry.*;
import static net.minecraft.commands.Commands.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import minerp.init.*;
import minerp.network.*;
import minerp.world.inventory.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber
public final class CivicService {
	private static final Map<ServerPlayer, BlockPos> terminals = new WeakHashMap<>();
	private static final Map<ServerPlayer, Long> lastIssue = new WeakHashMap<>();
	private static final Map<ServerPlayer, Long> lastShow = new WeakHashMap<>();
	private static final Map<CitizenRegistry, Long> clocks = new WeakHashMap<>();

	@SubscribeEvent
	public static void tick(ServerTickEvent.Post event) {
		var server = event.getServer();
		if (!minerp.MinerpMod.MILITARY && server.getTickCount()%5==0) AppLibrary.tick(server);
		if (server.getTickCount() % 20 != 0) return;
		var db = get(server);
		if (server.getPlayerCount() == 0) { clocks.remove(db); return; }
		long now = System.nanoTime() / 1000000;
		Long previous = clocks.put(db, now);
		if(!minerp.MinerpMod.MILITARY) Homes.tick(db);
		ServerRacks.tick(db,server.overworld().getGameTime());
		if(!minerp.MinerpMod.MILITARY) {
			ShopData.tick(db,server);
			MineJobs.tick(db,server);
		}
		if (previous != null) db.advance(now - previous);
	}

	private static void tell(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal(text));
	}

	@SubscribeEvent
	public static void login(PlayerEvent.PlayerLoggedInEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		if (!(event.getEntity() instanceof ServerPlayer player)) return;
		var db = get(player.server);
		var person = db.citizens.getCompound(player.getStringUUID());
		if (person.isEmpty()) return;
		person.putString("nick", player.getGameProfile().getName());
		db.setDirty();
		if (!debts(person).isEmpty()) tell(player, "Есть неоплаченные штрафы. Откройте LayBank → Штрафы.");
	}

	public static void present(ServerPlayer sender, ServerPlayer viewer, ItemStack stack) {
		if(minerp.MinerpMod.MILITARY) return;
		if (sender != viewer && (sender.distanceToSqr(viewer) > 25 || !sender.hasLineOfSight(viewer))) return;
		var person = get(sender.server).verify(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag());
		if (person == null) {
			tell(sender, "Документ недействителен");
			if (sender != viewer) tell(viewer, "Предъявлен недействительный документ");
			return;
		}
		if (sender != viewer) {
			long now = sender.server.overworld().getGameTime();
			if (now - lastShow.getOrDefault(sender, -100L) < 60) return;
			lastShow.put(sender, now);
			tell(sender, "Документ предъявлен " + viewer.getGameProfile().getName());
		}
		var data = identity(person);
		data.putString("holder", sender.getGameProfile().getName());
		CivicPacket.show(viewer, "book", data);
	}

	public static void terminal(ServerPlayer p, BlockPos pos) {
		if(minerp.MinerpMod.MILITARY) return;
		terminals.put(p, pos.immutable());
		CivicPacket.show(p, "terminal", identity(get(p.server).citizens.getCompound(p.getStringUUID())));
	}

	private static void issue(ServerPlayer p, CitizenRegistry db, String[] a, CompoundTag me) {
		BlockPos pos = terminals.get(p);
		if (pos == null || !p.canInteractWithBlock(pos, 1) || !p.level().getBlockState(pos).is(MinerpModBlocks.GOV_TERMINAL.get())) return;
		boolean first = me.isEmpty();
		if (first && (a.length != 3 || !valid(a[1], a[2]))) { tell(p, "Проверьте имя и дату рождения"); return; }
		if (!first && (a.length != 2 || !me.getString("number").equals(a[1]))) return;
		long now = p.server.overworld().getGameTime();
		if (now - lastIssue.getOrDefault(p, -200L) < 200) { tell(p, "Повторите через 10 секунд"); return; }
		if (p.getInventory().getFreeSlot() < 0) { tell(p, "Освободите место в инвентаре"); return; }
		var person = db.issue(p.getUUID(), p.getGameProfile().getName(), first ? a[1] : "", first ? a[2] : "");
		var tag = new CompoundTag();
		tag.putUUID("owner", p.getUUID());
		tag.putUUID("token", person.getUUID("token"));
		var book = new ItemStack(MinerpModItems.PASSPORT.get());
		book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		book.set(DataComponents.CUSTOM_NAME, Component.literal("Паспорт " + person.getString("number")));
		p.getInventory().add(book);
		lastIssue.put(p, now);
		terminals.remove(p);
		CivicPacket.show(p, "book", identity(person));
	}

	private static ListTag debts(CompoundTag person) {
		var result = new ListTag();
		for (Tag entry : list(person, "history")) {
			var line = (CompoundTag) entry;
			if (line.getInt("amount") > 0 && !line.getBoolean("paid")) result.add(line.copy());
		}
		return result;
	}

	private static void page(ServerPlayer p, String view, CompoundTag data, ListTag rows, String index) {
		int start = Math.clamp((long) Integer.parseInt(index) * 5, 0, Math.max(0, (rows.size()-1)/5*5));
		var items = new ListTag();
		for (int i = start; i < Math.min(start + 5, rows.size()); i++) items.add(rows.get(i).copy());
		data.put("rows", items);
		data.putInt("offset", start / 5);
		data.putBoolean("more", start + 5 < rows.size());
		CivicPacket.show(p, view, data);
	}

	public static void handle(ServerPlayer p, String text) {
		if(minerp.MinerpMod.MILITARY) return;
		if (!p.isAlive() || p.isSpectator() || text.chars().anyMatch(Character::isISOControl)) return;
		try { request(p, text.split("\\|", -1)); }
		catch (NumberFormatException ignored) {}
	}

	private static void request(ServerPlayer p, String[] a) {
		var db = get(p.server);
		var me = db.citizens.getCompound(p.getStringUUID());
		var menu = p.containerMenu;
		boolean laptop = menu instanceof NotebukScreenMenu && menu.stillValid(p);
		if (a[0].equals("issue")) { issue(p, db, a, me); return; }
		if (a[0].equals("phone") && menu instanceof TelefonMenu && menu.stillValid(p)) {
			CivicPacket.show(p, "phone", identity(me));
			return;
		}
		if (!AppAccess.require(p)) return;
		if (a[0].equals("bank") && a.length == 3 && (laptop || menu instanceof LayBankMenu && menu.stillValid(p))) {
			int index = Integer.parseInt(a[1]);
			var vars = p.getData(MinerpModVariables.PLAYER_VARIABLES);
			if (!a[2].isEmpty()) {
				if (vars.VpnEnabled) { tell(p, "Отключите VPN для оплаты"); return; }
				double next = pay(me, a[2], vars.LRub);
				if (next != vars.LRub && Double.isFinite(next)) {
					vars.LRub = next;
					vars.markSyncDirty();
					db.setDirty();
					LaptopSyncMessage.sendToPlayer(p);
					tell(p, "Штраф оплачен");
				} else tell(p, "Проверьте баланс и статус штрафа");
			}
			var data = new CompoundTag();
			data.putLong("balance", (long) vars.LRub);
			page(p, "bank", data, debts(me), Integer.toString(index));
			return;
		}
		if (!laptop) return;
		String role = db.roles.getString(p.getStringUUID());
		boolean fsb = role.equals("fsb");
		if (!fsb && !role.equals("police")) { tell(p, "Требуется служебный доступ"); return; }
		var data = new CompoundTag();
		data.putBoolean("fsb", fsb);
		if (a[0].equals("audit") && fsb && a.length == 2) {
			page(p, "audit", data, list(db.root, "audit"), a[1]);
			return;
		}
		if (a[0].equals("search") && a.length == 3) {
			var rows = new ListTag();
			data.putString("query", a[2]);
			for (String key : new TreeSet<>(db.citizens.getAllKeys())) {
				var person = db.citizens.getCompound(key);
				if ((person.getString("name")+" "+person.getString("nick")+" "+person.getString("number"))
						.toLowerCase(Locale.ROOT).contains(a[2].toLowerCase(Locale.ROOT))) rows.add(identity(person));
			}
			page(p, "search", data, rows, a[1]);
			return;
		}
		if (a.length < 3 || !db.citizens.contains(a[1])) return;
		var person = db.citizens.getCompound(a[1]);
		int index = Integer.parseInt(a[2]);
		if (!a[0].equals("view")) {
			if (a.length != 7 || a[1].equals(p.getStringUUID()) || a[6].isBlank() || a[6].length() > 80
					|| !a[3].equals(Long.toString(person.getLong("revision")))) return;
			int n = Integer.parseInt(a[4]);
			int minutes = Integer.parseInt(a[5]);
			var line = new CompoundTag();
			String label;
			switch (a[0]) {
				case "fine" -> {
					if (n < 100 || n > 500) return;
					line.putInt("amount", n);
					line.putString("id", UUID.randomUUID().toString());
					label = "Штраф " + n + " Lr";
				}
				case "note" -> label = "Заметка";
				case "offense" -> label = "Нарушение";
				case "wanted" -> {
					if (!fsb || n < 0 || n > 3 || n > 0 && (minutes < 1 || minutes > 10080)) return;
					person.putInt("level", n);
					person.putLong("until", n == 0 ? 0 : db.now() + minutes * 60000L);
					person.putString("reason", a[6]);
					label = n == 0 ? "Розыск снят" : "Розыск " + n + " · " + minutes + " мин";
				}
				default -> { return; }
			}
			String author = p.getGameProfile().getName();
			line.putString("title", label + " · " + author);
			line.putString("reason", a[6]);
			line.putString("time", java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yy HH:mm")));
			list(person, "history").add(0, line);
			var log = line.copy();
			log.putString("reason", person.getString("name") + " · " + a[6]);
			log.putUUID("staff", p.getUUID());
			log.putUUID("citizen", person.getUUID("owner"));
			list(db.root, "audit").add(0, log);
			person.putLong("revision", person.getLong("revision") + 1);
			db.setDirty();
			var target = p.server.getPlayerList().getPlayer(person.getUUID("owner"));
			if (target != null && (a[0].equals("fine") || a[0].equals("wanted"))) tell(target, label + " · " + a[6]);
		}
		data.merge(identity(person));
		data.putLong("revision", person.getLong("revision"));
		if (person.getLong("until") > db.now()) {
			data.putString("wanted", "Розыск " + person.getInt("level") + " · " + ((person.getLong("until")-db.now()+59999)/60000) + " мин · " + person.getString("reason"));
		}
		page(p, "view", data, list(person, "history"), Integer.toString(index));
	}
	@SubscribeEvent
	public static void commands(RegisterCommandsEvent event) {
		if(minerp.MinerpMod.MILITARY) return;
		var root = literal("minerp_civic").requires(s -> s.hasPermission(2));
		for (String action : List.of("police", "fsb", "none", "edit")) {
			var target = argument("player", EntityArgument.player());
			if (action.equals("edit")) {
				target.then(argument("name_birth", StringArgumentType.greedyString()).executes(ctx -> {
					var p = EntityArgument.getPlayer(ctx, "player");
					var db = get(p.server);
					var person = db.citizens.getCompound(p.getStringUUID());
					String[] fields = StringArgumentType.getString(ctx, "name_birth").split(" ");
					if (person.isEmpty() || fields.length != 3 || !valid(fields[0]+" "+fields[1], fields[2])) {
						ctx.getSource().sendFailure(Component.literal("Нужен паспорт и данные в формате Имя Фамилия ДД.ММ.ГГГГ"));
						return 0;
					}
					person.putString("name", fields[0]+" "+fields[1]);
					person.putString("birth", fields[2]);
					db.setDirty();
					ctx.getSource().sendSuccess(() -> Component.literal("Данные обновлены"), true);
					return 1;
				}));
			} else target.executes(ctx -> {
				var p = EntityArgument.getPlayer(ctx, "player");
				var db = get(p.server);
				if(!action.equals("none") && !Professions.allowed(db,p.getStringUUID(),action)) {
					ctx.getSource().sendFailure(Component.literal("У игрока уже две профессии"));
					return 0;
				}
				db.roles.putString(p.getStringUUID(), action);
				db.setDirty();
				ctx.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().getName()+" · "+action), true);
				return 1;
			});
			root.then(literal(action).then(target));
		}
		event.getDispatcher().register(root);
	}
}
