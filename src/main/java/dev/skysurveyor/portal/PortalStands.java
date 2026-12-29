package dev.skysurveyor.portal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.settings.PortalSettings.Whose;

public final class PortalStands {
	static final long KEEP_MILLIS = 10 * 60_000;
	static final long SPAWN_MILLIS = 5_000;
	// portals really last a bit over 30 s, so the timer can be early but never late
	public static final long LIFE_MILLIS = 30_000;

	public record Stand(int id, String legacyName, double x, double y, double z) {
	}

	public record Portal(String owner, int x, int y, int z, long since, String key) {
		public double distance(double fromX, double fromY, double fromZ) {
			return PortalBox.distance(x, y, z, fromX, fromY, fromZ);
		}
	}

	private final TextPatterns patterns;
	private List<Portal> portals = List.of();
	private final Map<Integer, String> keyById = new HashMap<>();
	private final Map<String, Long> firstSeen = new HashMap<>();
	private final Map<String, Long> lastSeen = new HashMap<>();
	private final Set<String> entered = new HashSet<>();
	private final Map<String, Long> newStand = new HashMap<>();
	private long spawnAt = Long.MIN_VALUE / 2;
	private final Map<String, Long> spawned = new HashMap<>();
	private long wowAt = Long.MIN_VALUE / 2;

	public PortalStands(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public String owner(String legacyName) {
		Matcher matcher = patterns.match("portal.stand", TextPatterns.clean(legacyName));
		return matcher == null ? null : matcher.group("owner");
	}

	public void onScan(long now, List<Stand> stands) {
		List<Portal> found = new ArrayList<>();
		for (Stand stand : stands) {
			String owner = owner(stand.legacyName());
			if (owner == null) continue;
			int x = (int) Math.floor(stand.x());
			int y = (int) Math.floor(stand.y());
			int z = (int) Math.floor(stand.z());
			String key = keyById.get(stand.id());
			if (key == null) {
				key = owner.toLowerCase(Locale.ROOT) + " " + x + " " + y + " " + z;
				keyById.put(stand.id(), key);
				newStand.put(key, now);
				if (now - spawnAt <= SPAWN_MILLIS) reopen(key, now);
				if (now - wowAt <= SPAWN_MILLIS) spawned.put(key, wowAt);
			}
			long since = firstSeen.computeIfAbsent(key, k -> now);
			lastSeen.put(key, now);
			found.add(new Portal(owner, x, y, z, since, key));
		}
		portals = List.copyOf(found);
		lastSeen.entrySet().removeIf(e -> now - e.getValue() > KEEP_MILLIS);
		firstSeen.keySet().retainAll(lastSeen.keySet());
		entered.retainAll(lastSeen.keySet());
		spawned.keySet().retainAll(lastSeen.keySet());
		newStand.values().removeIf(at -> now - at > SPAWN_MILLIS);
	}

	public void onPortalSpawned(long now, boolean yours) {
		spawnAt = now;
		if (yours) wowAt = now;
		for (Map.Entry<String, Long> stand : newStand.entrySet()) {
			if (now - stand.getValue() > SPAWN_MILLIS) continue;
			reopen(stand.getKey(), stand.getValue());
			if (yours) spawned.put(stand.getKey(), Math.min(now, stand.getValue()));
		}
	}

	public Long left(Portal portal, String own, long now) {
		if (own == null || !portal.owner().equalsIgnoreCase(own)) return null;
		Long at = spawned.get(portal.key());
		return at == null ? null : Math.max(0, at + LIFE_MILLIS - now);
	}

	public Long ownLeft(String own, long now) {
		Long most = null;
		for (Portal portal : shown(own, Whose.YOURS)) {
			Long left = left(portal, own, now);
			if (left != null && (most == null || left > most)) most = left;
		}
		return most;
	}

	private void reopen(String key, long since) {
		if (entered.remove(key)) firstSeen.put(key, since);
	}

	public void onShaftEntered() {
		entered.addAll(firstSeen.keySet());
	}

	// stand ids start over on every server
	public void onWorldChange() {
		keyById.clear();
		portals = List.of();
	}

	public List<Portal> all() {
		return portals;
	}

	public List<Portal> shown(String own, Whose whose) {
		List<Portal> out = new ArrayList<>();
		for (Portal portal : portals) {
			if (whose == Whose.YOURS && (own == null || !portal.owner().equalsIgnoreCase(own))) continue;
			if (entered.contains(portal.key())) continue;
			out.add(portal);
		}
		return out;
	}
}
