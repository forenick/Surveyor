package dev.skysurveyor.locker;

import java.time.Month;

import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Rarity;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.wear.Wearable;

// what = the Plate, Title or Wearable it is. no milestone = free for everyone, or coming soon
public record LockerItem(Place place, Enum<?> what, String id, String text, Rarity rarity, String milestone, boolean gem) {
	static LockerItem of(Plate plate) {
		return new LockerItem(Place.PLATE, plate, plate.id, plate.text, plate.rarity, plate.milestone, false);
	}

	static LockerItem of(Title title) {
		return new LockerItem(Place.TITLE, title, title.id, title.text, Rarity.COMMON, "", false);
	}

	static LockerItem of(Place place, Wearable wearable) {
		return new LockerItem(place, wearable, wearable.id, wearable.text, wearable.rarity, wearable.milestone, wearable.gem);
	}

	public boolean isSoon() {
		return rarity == Rarity.SOON;
	}

	boolean isFree(Month now) {
		return milestone.isEmpty() && !isSoon() || what == Wearable.SHAFT_SANTA && now == Month.DECEMBER;
	}

	public String asks() {
		return isSoon() ? rarity.text : milestone.isEmpty() ? "Free for everyone" : milestone;
	}
}
