package dev.skysurveyor.deployable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.skysurveyor.deployable.DeployableText.Chat;
import dev.skysurveyor.deployable.DeployableText.Despawned;
import dev.skysurveyor.deployable.DeployableText.Removed;
import dev.skysurveyor.deployable.Deployables.Kind;

// the name stand has no owner. it counts as yours when it is new and close by, or right after you used one
// or after the chat line that your previous one was removed
public final class DeployableTimers {
	static final double NEAR = 8;
	static final long REMOVED_MILLIS = 3_000;
	private static final long FORGET_MILLIS = 30_000;
	static final long USE_MILLIS = 2_000;
	private static final int SERVERS = 8;

	public record Seen(int id, String name, double x, double y, double z) {
	}

	public enum End {
		COUNTDOWN, DESPAWNED, REPLACED, LEFT
	}

	public record Shown(Kind kind, long millis, boolean own) {
	}

	public sealed interface Change {
		Kind kind();
	}

	public record Started(Kind kind, int id, int seconds, boolean own, boolean picked) implements Change {
	}

	public record SetAgain(Kind kind, int id, int seconds, long counted, boolean own) implements Change {
	}

	public record Ended(Kind kind, int id, End why, boolean own) implements Change {
	}

	public record RanOut(Kind kind) implements Change {
	}

	private static final class Stand {
		final int id;
		final Kind kind;
		final long firstSeen;
		final boolean freshAtFirst;
		int seconds;
		long valueAt;
		long lastSeen;
		double x;
		double y;
		double z;
		boolean own;
		boolean inView;
		End ended;
		// the removed line comes before the new stand. ending the old one at once gave a false "none placed" title
		long replacedAt = -1;

		Stand(int id, Kind kind, int seconds, long now, boolean fresh) {
			this.id = id;
			this.kind = kind;
			this.seconds = seconds;
			this.firstSeen = now;
			this.valueAt = now;
			this.freshAtFirst = fresh;
		}

		long left(long now) {
			return seconds * 1000L - (now - valueAt);
		}
	}

	private final DeployableText text;
	private final Deployables deployables;
	private final Map<Integer, Stand> stands = new LinkedHashMap<>();
	private final Map<Kind, Long> removedAt = new HashMap<>();
	private final Map<Kind, Long> usedAt = new HashMap<>();
	private final Map<String, Set<Integer>> left = new LinkedHashMap<>();
	private final List<Change> changes = new ArrayList<>();
	private String server;
	private double px;
	private double py;
	private double pz;
	private boolean hasPlayer;
	private Integer shownId;

	public DeployableTimers(DeployableText text) {
		this.text = text;
		this.deployables = text.deployables();
	}

	public void onScan(long now, List<Seen> seen, double x, double y, double z) {
		px = x;
		py = y;
		pz = z;
		hasPlayer = true;
		Set<Integer> ids = new HashSet<>();
		for (Seen s : seen) {
			DeployableText.Stand read = text.stand(s.name());
			if (read == null) continue;
			ids.add(s.id());
			Stand stand = stands.get(s.id());
			if (stand != null && (stand.kind != read.kind() || stand.ended != null && read.seconds() > stand.seconds)) {
				stands.remove(s.id());
				stand = null;
			}
			if (stand == null) {
				stand = start(now, s, read);
			} else {
				see(now, stand, read.seconds());
			}
			stand.x = s.x();
			stand.y = s.y();
			stand.z = s.z();
			stand.lastSeen = now;
			stand.inView = true;
		}
		for (Stand stand : stands.values()) {
			if (!ids.contains(stand.id)) stand.inView = false;
		}
	}

	private Stand start(long now, Seen s, DeployableText.Stand read) {
		boolean fresh = deployables.fresh(read.seconds());
		Stand stand = new Stand(s.id(), read.kind(), read.seconds(), now, fresh);
		Long removed = removedAt.get(read.kind());
		Long used = usedAt.get(read.kind());
		boolean near = dist(s.x(), s.y(), s.z()) <= NEAR || used != null && now - used <= USE_MILLIS;
		Set<Integer> mine = server == null ? null : left.get(server);
		boolean picked = mine != null && mine.contains(s.id());
		stand.own = fresh && (near || removed != null && now - removed <= REMOVED_MILLIS) || picked;
		if (stand.own && removed != null && fresh) removedAt.remove(read.kind());
		if (stand.own && !picked) replaceOlder(stand);
		stands.put(s.id(), stand);
		changes.add(new Started(stand.kind, stand.id, stand.seconds, stand.own, picked));
		return stand;
	}

	private void see(long now, Stand stand, int seconds) {
		if (stand.ended != null) return;
		if (!stand.inView) {
			long counted = stand.left(now);
			stand.seconds = seconds;
			stand.valueAt = now;
			changes.add(new SetAgain(stand.kind, stand.id, seconds, counted, stand.own));
			return;
		}
		if (seconds != stand.seconds) {
			stand.seconds = seconds;
			stand.valueAt = now;
		}
	}

	private void replaceOlder(Stand fresh) {
		for (Stand stand : stands.values()) {
			if (stand != fresh && stand.own && stand.ended == null && stand.kind == fresh.kind && stand.firstSeen <= fresh.firstSeen) {
				end(stand, End.REPLACED);
			}
		}
	}

	public void onChat(long now, String legacy) {
		Chat chat = text.chat(legacy);
		switch (chat) {
			case null -> {
			}
			case Removed removed -> {
				Stand newest = null;
				for (Stand stand : stands.values()) {
					if (stand.kind != removed.kind() || stand.ended != null || !stand.freshAtFirst || now - stand.firstSeen > REMOVED_MILLIS) continue;
					if (newest == null || stand.firstSeen > newest.firstSeen) newest = stand;
				}
				if (newest == null) {
					removedAt.put(removed.kind(), now);
					for (Stand stand : stands.values()) {
						if (stand.own && stand.ended == null && stand.kind == removed.kind()) stand.replacedAt = now;
					}
				} else {
					newest.own = true;
					replaceOlder(newest);
				}
			}
			case Despawned despawned -> {
				Stand last = null;
				for (Stand stand : stands.values()) {
					if (!stand.own || stand.ended != null || stand.kind != despawned.kind()) continue;
					if (last == null || stand.left(now) < last.left(now)) last = stand;
				}
				if (last != null) end(last, End.DESPAWNED);
			}
		}
	}

	public void onUse(long now, Kind kind) {
		usedAt.put(kind, now);
	}

	public void onServer(String server) {
		if (server == null) return;
		boolean first = this.server == null;
		this.server = server;
		// stands can load before the scoreboard shows the server
		Set<Integer> mine = first ? left.get(server) : null;
		if (mine == null) return;
		for (Stand stand : stands.values()) {
			if (stand.ended == null && mine.contains(stand.id)) stand.own = true;
		}
	}

	public void onWorldChange(long now, boolean wasInShaft) {
		if (server != null && !wasInShaft) {
			Set<Integer> mine = new HashSet<>();
			for (Stand stand : stands.values()) {
				if (stand.own && stand.ended == null && stand.left(now) > 0) mine.add(stand.id);
			}
			left.remove(server);
			if (!mine.isEmpty()) left.put(server, mine);
			while (left.size() > SERVERS) left.remove(left.keySet().iterator().next());
		}
		for (Stand stand : stands.values()) {
			if (stand.ended == null && stand.left(now) > 0) end(stand, End.LEFT);
		}
		stands.clear();
		removedAt.clear();
		usedAt.clear();
		server = null;
		hasPlayer = false;
		shownId = null;
	}

	public List<Change> tick(long now, boolean inShaft) {
		for (Stand stand : stands.values()) {
			if (stand.ended == null && stand.replacedAt >= 0 && now - stand.replacedAt > REMOVED_MILLIS) end(stand, End.REPLACED);
			if (stand.ended == null && stand.left(now) <= 0) end(stand, End.COUNTDOWN);
		}
		Stand before = shownId == null ? null : stands.get(shownId);
		Stand shown = shownStand(now, inShaft);
		if (before != null && shown == null && (before.ended == End.COUNTDOWN || before.ended == End.DESPAWNED)) {
			changes.add(new RanOut(before.kind));
		}
		shownId = shown == null ? null : shown.id;
		for (Iterator<Stand> it = stands.values().iterator(); it.hasNext();) {
			Stand stand = it.next();
			if ((stand.ended != null || stand.left(now) <= 0) && !stand.inView && now - stand.lastSeen > FORGET_MILLIS) it.remove();
		}
		List<Change> out = List.copyOf(changes);
		changes.clear();
		return out;
	}

	public Shown shown(long now, boolean inShaft) {
		Stand best = shownStand(now, inShaft);
		return best == null ? null : new Shown(best.kind, best.left(now), best.own);
	}

	private Stand shownStand(long now, boolean inShaft) {
		Stand best = null;
		for (Stand stand : stands.values()) {
			if (!counts(stand, now, inShaft)) continue;
			if (best == null || stand.own && !best.own || stand.own == best.own && stand.left(now) > best.left(now)) best = stand;
		}
		return best;
	}

	private boolean counts(Stand stand, long now, boolean inShaft) {
		if (stand.ended != null || stand.left(now) <= 0) return false;
		if (!inShaft) return stand.own;
		return stand.kind.wholeShaft() || hasPlayer && dist(stand.x, stand.y, stand.z) <= deployables.range();
	}

	private void end(Stand stand, End why) {
		stand.ended = why;
		changes.add(new Ended(stand.kind, stand.id, why, stand.own));
	}

	private double dist(double x, double y, double z) {
		double dx = x - px;
		double dy = y - py;
		double dz = z - pz;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
