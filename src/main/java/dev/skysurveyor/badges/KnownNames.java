package dev.skysurveyor.badges;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// holders' current names, seen on player entities. chat + tab follow a rename this way
public final class KnownNames {
	private final Map<UUID, String> byUuid = new ConcurrentHashMap<>();
	// lowercase
	private final Map<String, UUID> byName = new ConcurrentHashMap<>();

	// only call for holders, the map never grows past the list
	public void learn(UUID uuid, String name) {
		if (uuid == null || name == null || !name.matches("[A-Za-z0-9_]{1,16}")) return;
		String old = byUuid.put(uuid, name);
		if (old != null && !old.equalsIgnoreCase(name)) byName.remove(old.toLowerCase(Locale.ROOT), uuid);
		byName.put(name.toLowerCase(Locale.ROOT), uuid);
	}

	// null = no badge
	public BadgeList.Holder holder(BadgeList list, String name) {
		if (name == null) return null;
		UUID seen = byName.get(name.toLowerCase(Locale.ROOT));
		if (seen != null) {
			BadgeList.Holder holder = list.byUuid(seen);
			if (holder != null) return holder;
		}
		BadgeList.Holder listed = list.byName(name);
		if (listed == null) return null;
		String current = byUuid.get(listed.uuid());
		// renamed since the list was made, the old name may be someone elses now
		return current == null || current.equalsIgnoreCase(name) ? listed : null;
	}
}
