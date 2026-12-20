package minerp.data;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class CitizenRegistry extends SavedData {
	final ShopData sessions = new ShopData();
	final CompoundTag root;
	final CompoundTag citizens;
	final CompoundTag roles;

	CitizenRegistry(CompoundTag root) {
		this.root = root;
		citizens = root.getCompound("citizens");
		roles = root.getCompound("roles");
		root.put("citizens", citizens);
		root.put("roles", roles);
	}

	static CitizenRegistry get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(
				() -> new CitizenRegistry(new CompoundTag()), (tag, lookup) -> new CitizenRegistry(tag)), "minerp_citizens");
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
		return tag.merge(root);
	}

	public static boolean valid(String name, String birth) {
		if (!name.matches("[\\p{L}][\\p{L}'-]{1,15} [\\p{L}][\\p{L}'-]{1,19}")) return false;
		try {
			var date = LocalDate.parse(birth, DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT));
			return date.getYear() >= 1900 && !date.isAfter(LocalDate.now());
		} catch (java.time.DateTimeException e) {
			return false;
		}
	}

	static ListTag list(CompoundTag tag, String key) {
		if (!tag.contains(key)) tag.put(key, new ListTag());
		return tag.getList(key, Tag.TAG_COMPOUND);
	}

	CompoundTag issue(UUID id, String nick, String name, String birth) {
		var person = citizens.getCompound(id.toString());
		if (person.isEmpty()) {
			person.putUUID("owner", id);
			person.putString("name", name);
			person.putString("birth", birth);
			citizens.put(id.toString(), person);
		}
		person.putString("nick", nick);
		long serial = root.getLong("serial") + 1;
		root.putLong("serial", serial);
		person.putString("number", "MR-" + (100000 + serial));
		person.putUUID("token", UUID.randomUUID());
		setDirty();
		return person;
	}

	CompoundTag verify(CompoundTag book) {
		if (!book.hasUUID("owner") || !book.hasUUID("token")) return null;
		var person = citizens.getCompound(book.getUUID("owner").toString());
		return person.hasUUID("token") && person.getUUID("token").equals(book.getUUID("token")) ? person : null;
	}

	long now() { return root.getLong("activeMs"); }

	void advance(long ms) {
		root.putLong("activeMs", now() + ms);
		setDirty();
	}

	static CompoundTag identity(CompoundTag person) {
		var result = new CompoundTag();
		for (String key : new String[]{"owner", "name", "birth", "number", "nick"})
			if (person.contains(key)) result.put(key, person.get(key).copy());
		return result;
	}

	static double pay(CompoundTag person, String id, double balance) {
		for (Tag entry : list(person, "history")) {
			var line = (CompoundTag) entry;
			int cost = line.getInt("amount");
			if (cost >= 100 && cost <= 500 && line.getString("id").equals(id) && !line.getBoolean("paid")
					&& Double.isFinite(balance) && balance >= cost && balance - cost < balance) {
				line.putBoolean("paid", true);
				return balance - cost;
			}
		}
		return balance;
	}
}
