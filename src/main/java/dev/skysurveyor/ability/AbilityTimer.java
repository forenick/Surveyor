package dev.skysurveyor.ability;

import java.util.HashMap;
import java.util.Map;

import dev.skysurveyor.ability.AbilityText.Widget;
import dev.skysurveyor.mining.MiningMeter;

// all pickaxe abilities share one cooldown. its end is the middle of what the tab widget and chat leave open
// the length is learned per ability, it changes with Sky Mall and Mayhem
public final class AbilityTimer {
	static final long SECOND = 1_000; // the widget rounds down, N means N to N+1 s left
	static final long UPDATE_MILLIS = 3_000; // Hypixel redraws the widget every 3 s
	static final long STALE_MILLIS = UPDATE_MILLIS + 500;
	public static final long MINING_MILLIS = 5_000;
	static final long LATE_CHAT_MILLIS = 10_000;
	static final long ACTIVE_MAX_MILLIS = 60_000;
	// entering a shaft resets the cooldown, its message comes a bit before the scoreboard shows the shaft
	static final long ENTRY_HOLD_MILLIS = 4_000;
	static final long WARP_SETTLE_MILLIS = 250;
	static final long CHAT_LATE_MILLIS = 2_000;
	static final long LEARN_SETTLE_MILLIS = 1_000;

	public enum Phase {
		ACTIVE,
		COOLDOWN,
		READY,
		HOLD
	}

	public record View(String ability, Phase phase, Long millis) {
	}

	private final Map<String, Long> lengths = new HashMap<>();
	private final Map<String, Long> activeLengths = new HashMap<>();

	private String ability;
	private boolean running;
	private boolean seenCooldown;
	private long usedAt = -1;
	private String usedAbility;
	private boolean usedInShaft;
	private long readyAt = -1;
	private long readySince = -1;
	private boolean window;
	private long lo;
	private long hi;
	private boolean learnable;
	private long activeUntil = -1;
	private boolean activeOpen;
	private Widget lastWidget;
	private long lastHit = Long.MIN_VALUE / 2;
	private long miningSince = -1;
	private boolean alerted;
	private boolean warpedSinceUse;
	private long worldAt = Long.MIN_VALUE / 2;
	private long availableAt = Long.MIN_VALUE / 2;
	private boolean availableEarly;
	// a reset does not cancel the message of the cooldown it cut short, that one still comes at the old time
	private long cutReadyAt = -1;
	private boolean cutUnknown;
	private boolean chatDone;
	private String chatKey;
	private long chatLength;
	private long chatAt;

	public void onUse(long now, String used, boolean inShaft) {
		learnFromChat();
		chatDone = cutUnknown;
		cutUnknown = false;
		ability = used;
		usedAbility = used;
		usedAt = now;
		usedInShaft = inShaft;
		running = true;
		seenCooldown = true;
		window = false;
		learnable = true;
		alerted = false;
		warpedSinceUse = false;
		Long length = lengths.get(key(used, inShaft));
		readyAt = length == null ? -1 : now + length;
		Long active = activeLengths.get(used);
		activeUntil = active == null ? -1 : now + active;
		activeOpen = active == null && MiningMeter.BOOST.equals(used);
		onHit(now);
	}

	public void onExpired(long now, String expired) {
		if (!expired.equals(usedAbility) || usedAt < 0) return;
		long took = now - usedAt;
		if (took > 0 && took < ACTIVE_MAX_MILLIS) activeLengths.put(expired, took);
		activeUntil = -1;
		activeOpen = false;
	}

	public void onAvailable(long now, String available) {
		// the pattern fits any "X is now available!", only the ability we know counts
		if (ability == null || !ability.equals(available)) return;
		if (running && usedAt >= 0 && !warpedSinceUse && now - usedAt < LATE_CHAT_MILLIS) return;
		if (fromBeforeTheReset(now)) return;
		if (usedAt >= 0 && available.equals(usedAbility) && !window && !warpedSinceUse && !chatDone) {
			chatDone = true;
			chatKey = key(usedAbility, usedInShaft);
			chatLength = now - usedAt;
			chatAt = now;
		}
		availableAt = now;
		availableEarly = !running || readyAt < 0 || readyAt - now > SECOND;
		ability = available;
		endActive();
		endNow(now);
	}

	public void onWorldChange(long now) {
		worldAt = now;
		warpedSinceUse = true;
		if (chatKey != null) cutUnknown = true;
		chatKey = null;
		endActive();
	}

	public boolean onShaftEntered(long now) {
		if (!heldBack(now)) return false;
		boolean dropped = !alerted;
		alerted = true;
		availableAt = Long.MIN_VALUE / 2;
		return dropped;
	}

	public void onCooldown(long now, int seconds) {
		startIfIdle(now);
		narrow(now + (seconds - 1) * SECOND, now + seconds * SECOND);
	}

	public void onWidget(long now, Widget widget) {
		Widget before = lastWidget;
		lastWidget = widget;
		if (widget == null || widget.equals(before)) return;
		if (widget == Widget.NONE) {
			ability = null;
			return;
		}
		ability = widget.ability();
		if (before != null && before.seconds() == widget.seconds()) return;
		if (widget.ready()) {
			if (running && usedAt >= 0 && now - usedAt < STALE_MILLIS) return;
			endNow(now);
			return;
		}
		startIfIdle(now);
		long from = now + widget.seconds() * SECOND;
		boolean changedNow = before != null && before.ability() != null;
		narrow(changedNow ? from : from - UPDATE_MILLIS, from + SECOND);
	}

	public void onHit(long now) {
		if (now - lastHit > MINING_MILLIS) miningSince = now;
		lastHit = now;
	}

	public boolean mining(long now) {
		return now - lastHit <= MINING_MILLIS;
	}

	public void tick(long now) {
		if (chatKey != null && now - chatAt >= LEARN_SETTLE_MILLIS) learnFromChat();
		if (!running || readyAt < 0 || now < readyAt) return;
		running = false;
		readySince = readyAt;
		if (learnable && window && usedAt >= 0) lengths.put(key(usedAbility, usedInShaft), readyAt - usedAt);
	}

	public boolean alert(long now, boolean inMines) {
		if (alerted || !seenCooldown || running || ability == null || !inMines && !mining(now) || heldBack(now)) return false;
		alerted = true;
		return true;
	}

	public View view(long now) {
		if (usedAbility != null && usedAt >= 0 && now - usedAt < ACTIVE_MAX_MILLIS && (activeOpen || activeUntil > now)) {
			return new View(usedAbility, Phase.ACTIVE, activeOpen ? null : activeUntil - now);
		}
		if (ability == null) return null;
		if (running && (readyAt < 0 || now < readyAt)) return new View(ability, Phase.COOLDOWN, readyAt < 0 ? null : readyAt - now);
		if (!seenCooldown || !mining(now)) return new View(ability, Phase.READY, null);
		long since = Math.max(readySince < 0 ? now : Math.min(readySince, now), miningSince);
		return new View(ability, Phase.READY, now - since);
	}

	public View view(long now, boolean holding) {
		View view = view(now);
		if (holding && view != null && view.phase() == Phase.READY) return new View(view.ability(), Phase.HOLD, null);
		return view;
	}

	public boolean running() {
		return running;
	}

	public Long shaftLength(String ability) {
		return ability == null ? null : lengths.get(key(ability, true));
	}

	public long readyAt() {
		return running ? readyAt : -1;
	}

	private boolean heldBack(long now) {
		long since = now - availableAt;
		if (since < 0 || since >= ENTRY_HOLD_MILLIS) return false;
		long afterWarp = availableAt - worldAt;
		return availableEarly && since < WARP_SETTLE_MILLIS || afterWarp >= -WARP_SETTLE_MILLIS && afterWarp <= ENTRY_HOLD_MILLIS;
	}

	private void startIfIdle(long now) {
		if (running) return;
		if (readySince < 0 || now - readySince > STALE_MILLIS) alerted = false;
		running = true;
		seenCooldown = true;
		usedAt = -1;
		learnable = false;
		window = false;
		readyAt = -1;
	}

	private void endActive() {
		activeUntil = -1;
		activeOpen = false;
	}

	private void endNow(long now) {
		if (!running) return;
		if (readyAt < 0 || readyAt > now) {
			if (readyAt > now + CHAT_LATE_MILLIS) cutReadyAt = readyAt;
			else if (readyAt < 0 && warpedSinceUse) cutUnknown = true;
			readyAt = now;
			learnable = false;
		}
		tick(now);
	}

	private boolean fromBeforeTheReset(long now) {
		if (cutReadyAt < 0 || now < cutReadyAt - SECOND) return false;
		boolean late = now <= cutReadyAt + CHAT_LATE_MILLIS;
		cutReadyAt = -1;
		return late && running && usedAt >= 0 && (readyAt < 0 || readyAt - now > CHAT_LATE_MILLIS);
	}

	private void learnFromChat() {
		if (chatKey == null) return;
		Long known = lengths.get(chatKey);
		// the message is a bit late, so the widget's length stays unless this one is clearly different (Sky Mall)
		if (known == null || Math.abs(known - chatLength) > CHAT_LATE_MILLIS) lengths.put(chatKey, chatLength);
		chatKey = null;
	}

	private void narrow(long from, long to) {
		if (window && from < hi && to > lo) {
			lo = Math.max(lo, from);
			hi = Math.min(hi, to);
		} else {
			lo = from;
			hi = to;
			window = true;
		}
		readyAt = (lo + hi) / 2;
	}

	private static String key(String ability, boolean inShaft) {
		return inShaft ? ability + " in shaft" : ability;
	}
}
