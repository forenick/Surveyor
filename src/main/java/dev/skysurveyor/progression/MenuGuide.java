package dev.skysurveyor.progression;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

public final class MenuGuide {
	static final long WAIT_MILLIS = 60_000;
	static final long CLOSED_MILLIS = 250;
	// not up by then = the player hasn't unlocked it, so it must not hold up the first scan
	static final long NO_SHOW_MILLIS = 5000;
	// the scroll arrow is gone for a moment while the menu scrolls, so wait before giving up on the rest
	static final long DEAD_END_MILLIS = 2000;

	public enum Step {
		NONE,
		BACK
	}

	public record Page(int page, boolean done) {
	}

	public record View(String name, List<Page> pages, boolean done, boolean outline) {
	}

	private final TextPatterns patterns;
	private Menu menu;
	private long started;
	private boolean seen;
	private long goneSince = -1;
	private int of;
	private int current;
	private final Set<Integer> pages = new TreeSet<>();
	private final Set<Integer> loaded = new TreeSet<>();
	private long deadSince = -1;
	private final Set<Integer> consumables = new TreeSet<>();
	private final Set<Menu> whole = EnumSet.noneOf(Menu.class);
	private final Map<Menu, Long> waiting = new EnumMap<>(Menu.class);

	public MenuGuide(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public void start(Menu m, long now) {
		menu = m;
		started = now;
		seen = false;
		goneSince = -1;
		of = 0;
		pages.clear();
		loaded.clear();
		consumables.clear();
		deadSince = -1;
		waiting.put(m, now);
	}

	public boolean passed(Menu m, long now) {
		Long at = waiting.get(m);
		return whole.contains(m) || at != null && now - at >= NO_SHOW_MILLIS;
	}

	public Menu menu() {
		return menu;
	}

	public Step tick(String container, List<String> names, boolean screen, long now) {
		if (menu == null) return Step.NONE;
		if (container != null && ours(container, names)) {
			seen = true;
			goneSince = -1;
			waiting.remove(menu);
			if (whole(container, names, now)) whole.add(menu);
			return Step.NONE;
		}
		if (!seen) {
			if (now - started > WAIT_MILLIS) menu = null;
			return Step.NONE;
		}
		// another menu or screen: the player went on, don't pull them back to the journal
		if (screen) {
			menu = null;
			return Step.NONE;
		}
		if (goneSince < 0) goneSince = now;
		if (now - goneSince < CLOSED_MILLIS) return Step.NONE;
		menu = null;
		return Step.BACK;
	}

	private boolean whole(String container, List<String> names, long now) {
		if (!any("gear.close", names)) {
			deadSince = -1;
			return false;
		}
		boolean byItems = scrolls() || menu == Menu.LEVELS;
		if (byItems) loaded.addAll(pages);
		else loaded.add(current);
		if (loaded.size() >= of) return true;
		if (!byItems || names.stream().anyMatch(n -> outline(container, n))) {
			deadSince = -1;
			return false;
		}
		if (deadSince < 0) deadSince = now;
		return now - deadSince >= DEAD_END_MILLIS;
	}

	private boolean ours(String title, List<String> names) {
		Matcher m = patterns.match(menu.title, TextPatterns.clean(title).strip());
		if (m == null) return false;
		if (menu == Menu.LEVELS) {
			of = 2;
			if (!any("gear.close", names)) return true;
			String t = TextPatterns.clean(title).strip();
			if (patterns.matches("gear.xp_essence_screen", t)) pages.add(Gear.LEVELS_ESSENCE);
			if (patterns.matches("gear.xp_consumables_screen", t)) {
				int page = GearText.consumablesPage(patterns, names);
				if (page > 0) consumables.add(page);
				if (consumables.size() == 2) pages.add(Gear.LEVELS_CONSUMED);
			}
		} else if (scrolls()) {
			of = 2;
			if (!any("gear.close", names)) return true;
			if (any("gear.hotm_bottom", names)) pages.add(1);
			if (any("gear.hotm_top", names)) pages.add(2);
		} else if (menu.paged) {
			boolean one = m.group("page") == null;
			if (one && of > 1) return false;
			int page = one ? 1 : Integer.parseInt(m.group("page"));
			int all = one ? 1 : Integer.parseInt(m.group("of"));
			if (all != of) {
				pages.clear();
				loaded.clear();
			}
			of = all;
			current = page;
			pages.add(page);
		} else {
			of = 1;
			current = 1;
			pages.add(1);
		}
		return true;
	}

	public View view(String container) {
		if (menu == null || container == null || patterns.match(menu.title, TextPatterns.clean(container).strip()) == null) return null;
		List<Page> lines = new ArrayList<>();
		if (steps() && of > 1) {
			for (int i = 1; i <= of; i++) lines.add(new Page(i, pages.contains(i)));
		}
		boolean done = of > 0 && pages.size() >= of;
		return new View(menu.label, lines, done, steps() && !done);
	}

	public String pageName(int page) {
		if (menu == Menu.LEVELS) return page == Gear.LEVELS_ESSENCE ? "Essence Shop" : "Consumables";
		return "Page " + page;
	}

	public boolean outline(String container, String itemName) {
		if (menu != Menu.LEVELS) return nextPage(itemName);
		boolean essence = pages.contains(Gear.LEVELS_ESSENCE);
		if (essence && pages.contains(Gear.LEVELS_CONSUMED)) return false;
		String title = TextPatterns.clean(container).strip();
		if (patterns.matches("gear.levels_home", title)) return is("gear.levels_ways", itemName);
		if (patterns.matches("gear.levels_ways", title)) return is(essence ? "gear.levels_consumables" : "gear.levels_essence", itemName);
		if (patterns.matches("gear.xp_consumables_screen", title) && !pages.contains(Gear.LEVELS_CONSUMED)) {
			return is(consumables.contains(2) ? "gear.previous_page" : "gear.next_page", itemName);
		}
		return is("gear.go_back", itemName);
	}

	private boolean steps() {
		return menu.paged || scrolls() || menu == Menu.LEVELS;
	}

	public boolean nextPage(String itemName) {
		if (menu != null && scrolls()) return is(pages.contains(2) ? "gear.scroll_down" : "gear.scroll_up", itemName);
		return is("gear.next_page", itemName);
	}

	private boolean scrolls() {
		return menu == Menu.HOTM;
	}

	private boolean any(String pattern, List<String> names) {
		return names.stream().anyMatch(n -> is(pattern, n));
	}

	private boolean is(String pattern, String name) {
		return patterns.matches(pattern, TextPatterns.clean(name).strip());
	}
}
