package dev.skysurveyor.locker;

import java.time.LocalDate;
import java.time.Month;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.wear.Outfit;
import dev.skysurveyor.wear.Wearable;

// what the Locker page is showing. a click only tries something on, it's yours to wear once you equip it
public final class Locker {
	public enum Filter {
		ALL("All"), OWNED("Owned"), LOCKED("Locked");

		public final String text;

		Filter(String text) {
			this.text = text;
		}
	}

	private final Map<Place, LockerItem> tried = new EnumMap<>(Place.class);
	private Place place = Place.HAT;
	private Filter filter = Filter.ALL;
	private String find = "";

	public Place place() {
		return place;
	}

	public Filter filter() {
		return filter;
	}

	public String find() {
		return find;
	}

	// a search goes through every place
	public boolean isSearching() {
		return !find.isBlank();
	}

	public boolean isTrying() {
		return !tried.isEmpty();
	}

	public void open(Place next) {
		place = next;
		find = "";
	}

	public void filter(Filter next) {
		filter = next;
	}

	public void find(String text) {
		find = text;
	}

	// nothing says yet what a player has done, so only the free ones are open
	public static boolean isOwned(LockerItem item, Settings settings) {
		return isOwned(item, settings, LocalDate.now().getMonth());
	}

	static boolean isOwned(LockerItem item, Settings settings, Month now) {
		return !item.isSoon() && (item.isFree(now) || settings.wear().isUnlocked());
	}

	public List<LockerItem> items(Settings settings) {
		String typed = find.strip().toLowerCase(Locale.ROOT);
		List<LockerItem> from = isSearching()
				? Place.SHOWN.stream().flatMap(p -> p.items().stream()).filter(i -> i.text().toLowerCase(Locale.ROOT).contains(typed)).toList()
				: place.items();
		return switch (filter) {
			case ALL -> from;
			case OWNED -> from.stream().filter(item -> isOwned(item, settings)).toList();
			case LOCKED -> from.stream().filter(item -> !item.isSoon() && !isOwned(item, settings)).toList();
		};
	}

	// what the player in the preview has there: tried on, else worn, else null
	public LockerItem shown(Place at, Settings settings) {
		LockerItem item = tried.get(at);
		return item != null ? item : at.worn(settings);
	}

	public LockerItem picked(Settings settings) {
		return shown(place, settings);
	}

	public void pick(LockerItem item, Settings settings) {
		place = item.place();
		if (item == place.worn(settings)) tried.remove(place);
		else tried.put(place, item);
	}

	// puts on what's picked, or takes it off when it's on already
	public Settings equip(Settings settings) {
		LockerItem item = picked(settings);
		if (item == null || !isOwned(item, settings) && item != place.worn(settings)) return settings;
		tried.remove(place);
		return place.wear(settings, item == place.worn(settings) ? null : item);
	}

	public void backToYours() {
		tried.clear();
	}

	public Outfit outfit(Settings settings) {
		return Outfit.of(id(Place.HAT, settings), id(Place.BACK, settings), id(Place.PET, settings), id(Place.AROUND, settings), id(Place.GROUND, settings),
				settings.wear().gem());
	}

	private String id(Place at, Settings settings) {
		LockerItem item = shown(at, settings);
		return item == null ? Wearable.NONE : item.id();
	}

	public Look look(Settings settings) {
		if (!CosmeticSettings.NAMES) return Look.NONE;
		LockerItem title = shown(Place.TITLE, settings);
		LockerItem plate = shown(Place.PLATE, settings);
		return new Look(title == null ? Title.NONE : (Title) title.what(), plate == null ? Plate.NONE : (Plate) plate.what());
	}
}
