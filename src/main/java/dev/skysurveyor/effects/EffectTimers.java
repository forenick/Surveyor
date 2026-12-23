package dev.skysurveyor.effects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public final class EffectTimers {
	// the tab list lags behind eating, its old time would undo the fresh one
	static final long FOOTER_IGNORE_MILLIS = 5_000;
	static final long ENDING_MILLIS = 30_000;
	// the splash message comes after the potion left your hand
	static final long BUFF_ITEM_MILLIS = 10_000;
	// the tab only shows minutes, so a new time has to be this much over the old one
	static final long RENEWED_MILLIS = 2 * 60_000;
	static final long SAME_USE_MILLIS = 2_000;
	static final long SAVE_CHANGE_MILLIS = 2_000;
	// swapped to another slot before the server took the item off the stack
	static final long SWAP_MILLIS = 2_000;
	// a hang or a sleeping PC must not eat the timers
	static final long MAX_STEP_MILLIS = 10_000;

	private final EffectText text;
	private final Map<Consumable, Long> left = new EnumMap<>(Consumable.class);
	private final Map<Consumable, Long> startedAt = new EnumMap<>(Consumable.class);
	private final Map<Consumable, Seen> seen = new EnumMap<>(Consumable.class);
	private Held held;
	private final Map<Integer, Swapped> swapped = new HashMap<>();
	private Integer footerCount;
	private Integer widgetCount;
	private EffectText.Widget lastWidget;
	private Map<Consumable, Long> leftAtWidget = Map.of();
	private boolean tabMissing;
	private Long lastTick;
	private int version;
	private final List<Consumable> ranOut = new ArrayList<>();
	private final List<Used> used = new ArrayList<>();

	public record Used(Consumable consumable, long at, boolean splash) {
	}

	private record Held(int slot, Consumable consumable, int count, EffectTime duration, boolean splash) {
	}

	private record Swapped(Held item, long at) {
	}

	private record Seen(EffectTime duration, long at) {
	}

	public EffectTimers(EffectText text) {
		this.text = text;
	}

	public int version() {
		return version;
	}

	public Long left(Consumable consumable) {
		return left.get(consumable);
	}

	public boolean isEmpty() {
		return left.isEmpty();
	}

	public Map<Consumable, Long> all() {
		return new EnumMap<>(left);
	}

	public void tick(long now, boolean running) {
		if (running && lastTick != null && !left.isEmpty()) {
			long step = Math.clamp(now - lastTick, 0, MAX_STEP_MILLIS);
			left.replaceAll((c, ms) -> ms - step);
			List<Consumable> done = new ArrayList<>();
			left.forEach((c, ms) -> {
				if (ms <= 0) done.add(c);
			});
			if (!done.isEmpty()) {
				done.forEach(left::remove);
				ranOut.addAll(done);
				version++;
			}
		}
		lastTick = now;
	}

	public void onHeld(long now, int slot, String legacyName, int count, Supplier<List<String>> lore, boolean used) {
		Consumable consumable = text.item(legacyName);
		if (held != null && held.consumable() != null && held.slot() == slot && used && held.duration() != null) {
			if (gone(held, legacyName, count)) start(held.consumable(), held.duration().millis(), now, held.splash());
		}
		swapped.remove(slot);
		if (held != null && held.consumable() != null && held.duration() != null) {
			if (held.slot() != slot && used) swapped.put(held.slot(), new Swapped(held, now));
			seen.put(held.consumable(), new Seen(held.duration(), now));
		}
		if (held != null && held.slot() == slot && held.consumable() == consumable && held.count() == count && consumable != null) return;
		EffectTime duration = consumable == null ? null : text.duration(lore.get());
		if (duration != null) seen.put(consumable, new Seen(duration, now));
		held = new Held(slot, consumable, count, duration, legacyName != null && legacyName.contains("Splash"));
	}

	public Set<Integer> swappedSlots() {
		return Set.copyOf(swapped.keySet());
	}

	public void onSwappedSlot(long now, int slot, String legacyName, int count, boolean noMenu) {
		Swapped was = swapped.get(slot);
		if (was == null) return;
		Held item = was.item();
		if (!noMenu || now - was.at() > SWAP_MILLIS) {
			swapped.remove(slot);
			return;
		}
		if (!gone(item, legacyName, count)) return;
		swapped.remove(slot);
		start(item.consumable(), item.duration().millis(), now, item.splash());
	}

	// a new player has an empty inventory for a moment, that isn't eating
	public void onNewPlayer() {
		lastWidget = null;
		swapped.clear();
		held = null;
	}

	private boolean gone(Held was, String legacyName, int count) {
		return text.item(legacyName) == was.consumable() && count == was.count() - 1 || legacyName == null && was.count() == 1;
	}

	public void onChat(long now, String legacy) {
		Consumable consumable = text.buff(legacy);
		if (consumable == null) return;
		Long started = startedAt.get(consumable);
		if (started != null && now - started < FOOTER_IGNORE_MILLIS) return;
		Seen s = seen.get(consumable);
		if (s != null && now - s.at() <= BUFF_ITEM_MILLIS) start(consumable, s.duration().millis(), now, true);
	}

	public void onFooter(long now, EffectText.Footer footer) {
		if (footer == null) return;
		correctAll(footer.shown(), now);
		Integer count = footer.count();
		// the widget sees the same effect end, so only one of the two may count it
		if (count != null && footerCount != null && count < footerCount && widgetCount == null) ended(footerCount - count, footer.shown().keySet());
		if (count != null) footerCount = count;
	}

	public void onTab(long now, boolean skyblock, boolean tabHasWidgets, EffectText.Widget widget) {
		if (widget != null) {
			eatenUnseen(now, widget);
			correctAll(widget.shown(), now);
			if (widgetCount != null && widget.count() < widgetCount) ended(widgetCount - widget.count(), widget.shown().keySet());
		}
		widgetCount = widget == null ? null : widget.count();
		lastWidget = widget;
		leftAtWidget = Map.copyOf(left);
		tabMissing = skyblock && tabHasWidgets && (widget == null || leftOut(now, widget));
	}

	// some clicks are missed, then a full time that is new in the tab right after holding the item says it was eaten
	private void eatenUnseen(long now, EffectText.Widget widget) {
		if (lastWidget == null) return;
		widget.shown().forEach((consumable, time) -> {
			// others can splash you too, and your own splash has its chat line
			if (consumable == Consumable.COLD_RESISTANCE || !justHeld(consumable, now)) return;
			Long started = startedAt.get(consumable);
			if (started != null && now - started < RENEWED_MILLIS) return;
			long full = seen.get(consumable).duration().millis();
			if (time.millis() + time.step() < full || !isNew(consumable, time, widget.count())) return;
			start(consumable, full, now, false);
		});
	}

	private boolean justHeld(Consumable consumable, long now) {
		Seen item = seen.get(consumable);
		return item != null && (now - item.at() <= BUFF_ITEM_MILLIS || held != null && held.consumable() == consumable);
	}

	// after a warp the lines can come in later than the count, only a higher count means a new effect
	private boolean isNew(Consumable consumable, EffectTime time, int count) {
		// the tab can leave out an effect that runs, then its line is new and its time isn't
		if (leftAtWidget.getOrDefault(consumable, 0L) >= time.millis()) return false;
		EffectTime before = lastWidget.shown().get(consumable);
		return before == null ? count > lastWidget.count() : time.millis() - before.millis() >= RENEWED_MILLIS;
	}

	public boolean tabMissing() {
		return tabMissing;
	}

	private boolean leftOut(long now, EffectText.Widget widget) {
		for (Map.Entry<Consumable, Long> e : left.entrySet()) {
			if (e.getValue() > 2 * ENDING_MILLIS && !fresh(e.getKey(), now) && !widget.shown().containsKey(e.getKey())) return true;
		}
		return false;
	}

	private void correctAll(Map<Consumable, EffectTime> shown, long now) {
		shown.forEach((consumable, time) -> {
			if (!fresh(consumable, now)) correct(consumable, time);
		});
	}

	private boolean fresh(Consumable consumable, long now) {
		Long started = startedAt.get(consumable);
		return started != null && now - started < FOOTER_IGNORE_MILLIS;
	}

	public void onScreen(Map<Consumable, EffectTime> shown) {
		if (shown == null) return;
		// this runs all the time while the menu is open, so correct() clamps or the timer would never count down
		shown.forEach(this::correct);
	}

	private void correct(Consumable consumable, EffectTime time) {
		Long ms = left.get(consumable);
		long low = time.millis();
		long high = time.millis() + time.step() - 1;
		long fixed = ms == null ? low + time.step() / 2 : Math.clamp(ms, low, high);
		if (ms == null || fixed != ms) set(consumable, fixed);
	}

	private void ended(int howMany, Set<Consumable> stillShown) {
		List<Consumable> ending = new ArrayList<>();
		left.forEach((c, ms) -> {
			if (ms < ENDING_MILLIS && !stillShown.contains(c)) ending.add(c);
		});
		ending.sort(Comparator.comparing(left::get));
		for (int i = 0; i < Math.min(howMany, ending.size()); i++) {
			left.remove(ending.get(i));
			ranOut.add(ending.get(i));
		}
		if (!ending.isEmpty()) version++;
	}

	private void start(Consumable consumable, long millis, long now, boolean splash) {
		Long before = startedAt.put(consumable, now);
		set(consumable, millis);
		if (before == null || now - before >= SAME_USE_MILLIS) used.add(new Used(consumable, now, splash));
	}

	private void set(Consumable consumable, long millis) {
		if (millis <= 0) {
			if (left.remove(consumable) != null) version++;
			return;
		}
		Long was = left.put(consumable, millis);
		if (was == null || Math.abs(was - millis) > SAVE_CHANGE_MILLIS) version++;
	}

	public List<Consumable> takeRanOut() {
		if (ranOut.isEmpty()) return List.of();
		List<Consumable> out = List.copyOf(ranOut);
		ranOut.clear();
		return out;
	}

	public List<Used> takeUsed() {
		if (used.isEmpty()) return List.of();
		List<Used> out = List.copyOf(used);
		used.clear();
		return out;
	}

	public Map<String, Long> saved() {
		Map<String, Long> out = new LinkedHashMap<>();
		left.forEach((c, ms) -> out.put(c.id(), ms));
		return out;
	}

	public void restore(Map<String, Long> saved) {
		saved.forEach((id, ms) -> {
			Consumable c = Consumable.byId(id);
			if (c != null && ms != null && ms > 0 && !left.containsKey(c)) left.put(c, ms);
		});
	}
}
