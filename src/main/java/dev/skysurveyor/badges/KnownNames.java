package dev.skysurveyor.badges;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class KnownNames {
	private final Map<UUID, String> byUuid = new ConcurrentHashMap<>();
	private final Map<String, UUID> byName = new ConcurrentHashMap<>();
	private final AtomicInteger version = new AtomicInteger();

	public void learn(UUID uuid, String name) {
		if (uuid == null || name == null || name.equals(byUuid.get(uuid)) || !BadgeList.NAME.matcher(name).matches()) return;
		String old = byUuid.put(uuid, name);
		if (old != null && !old.equalsIgnoreCase(name)) byName.remove(old.toLowerCase(Locale.ROOT), uuid);
		byName.put(name.toLowerCase(Locale.ROOT), uuid);
		version.incrementAndGet();
	}

	public int version() {
		return version.get();
	}

	// who has this name now. listed is who had it according to a list, that name can be old
	public UUID owner(String name, UUID listed) {
		UUID seen = byName.get(name.toLowerCase(Locale.ROOT));
		if (seen != null || listed == null) return seen;
		String current = byUuid.get(listed);
		return current == null || current.equalsIgnoreCase(name) ? listed : null;
	}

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
		// renamed since then, the old name can be someone else's by now
		return current == null || current.equalsIgnoreCase(name) ? listed : null;
	}
}
