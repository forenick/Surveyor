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
import dev.skysurveyor.settings.PortalSettings.HideAfter;
import dev.skysurveyor.settings.PortalSettings.Whose;

// portals from their name stands. client thread
public final class PortalStands {
	// forget portals not seen for this long. display choice
	static final long KEEP_MILLIS = 10 * 60_000;

	public record Stand(int id, String legacyName, double x, double y, double z) {
	}

	// block = the name stand's block, since = first seen
	public record Portal(String owner, int x, int y, int z, long since, String key) {
		public double distance(double fromX, double fromY, double fromZ) {
			return PortalBox.distance(x, y, z, fromX, fromY, fromZ);
		}
	}

	private final TextPatterns patterns;
	private List<Portal> portals = List.of();
	// key per stand id, a stand that bobs keeps its portal. cleared on world change
	private final Map<Integer, String> keyById = new HashMap<>();
	private final Map<String, Long> firstSeen = new HashMap<>();
	private final Map<String, Long> lastSeen = new HashMap<>();
	// seen before a shaft entry
	private final Set<String> entered = new HashSet<>();

	public PortalStands(TextPatterns patterns) {
		this.patterns = patterns;
	}

	// null = not a portal name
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
			String key = keyById.computeIfAbsent(stand.id(), id -> owner.toLowerCase(Locale.ROOT) + " " + x + " " + y + " " + z);
			long since = firstSeen.computeIfAbsent(key, k -> now);
			lastSeen.put(key, now);
			found.add(new Portal(owner, x, y, z, since, key));
		}
		portals = List.copyOf(found);
		lastSeen.entrySet().removeIf(e -> now - e.getValue() > KEEP_MILLIS);
		firstSeen.keySet().retainAll(lastSeen.keySet());
		entered.retainAll(lastSeen.keySet());
	}

	// every portal seen so far counts as entered
	public void onShaftEntered() {
		entered.addAll(firstSeen.keySet());
	}

	// stand ids start over on a new server
	public void onWorldChange() {
		keyById.clear();
		portals = List.of();
	}

	public List<Portal> all() {
		return portals;
	}

	// own = ur name, null = unknown (then only Any shows)
	public List<Portal> shown(long now, String own, Whose whose, HideAfter hideAfter) {
		List<Portal> out = new ArrayList<>();
		for (Portal portal : portals) {
			if (whose == Whose.YOURS && (own == null || !portal.owner().equalsIgnoreCase(own))) continue;
			if (hidden(portal, now, hideAfter)) continue;
			out.add(portal);
		}
		return out;
	}

	boolean hidden(Portal portal, long now, HideAfter hideAfter) {
		return switch (hideAfter) {
			case ENTERING -> entered.contains(portal.key());
			case S30, S60 -> now - portal.since() >= hideAfter.millis;
			case NEVER -> false;
		};
	}
}
