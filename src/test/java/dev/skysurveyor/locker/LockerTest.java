package dev.skysurveyor.locker;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.locker.Locker.Filter;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.wear.Wearable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockerTest {
	private static final Settings NEW = Settings.DEFAULTS;
	private static final Settings UNLOCKED = NEW.withWear(NEW.wear().withUnlocked(true));

	private final Locker locker = new Locker();

	private static LockerItem item(Place place, String id) {
		return place.items().stream().filter(i -> i.id().equals(id)).findFirst().orElseThrow();
	}

	@Test
	void everythingHasAPlace() {
		Set<Object> all = new HashSet<>();
		for (Place place : Place.values()) {
			List<LockerItem> items = place.items();
			assertEquals(items.stream().sorted(Comparator.comparing(LockerItem::rarity)).toList(), items, place + " goes from easy to hard");
			assertTrue(items.stream().allMatch(i -> i.place() == place));
			items.forEach(i -> all.add(i.what()));
		}
		assertEquals(Plate.values().length + Title.values().length - 2 + Wearable.values().length, all.size());
	}

	@Test
	void lockedCanBeTriedOnButNotEquipped() {
		LockerItem crown = item(Place.HAT, "gemcrown");
		locker.pick(crown, NEW);
		assertSame(crown, locker.picked(NEW));
		assertSame(Wearable.GEM_CROWN, locker.outfit(NEW).hat());
		assertEquals(NEW, locker.equip(NEW));
		assertTrue(locker.isTrying(), "it stays on the preview");
		assertEquals("gemcrown", locker.equip(UNLOCKED).wear().hat());
		assertFalse(locker.isTrying());
	}

	@Test
	void equipTwiceTakesItOff() {
		for (Place place : Place.values()) {
			LockerItem first = place.items().getFirst();
			locker.pick(first, UNLOCKED);
			Settings on = locker.equip(UNLOCKED);
			assertSame(first, place.worn(on));
			assertSame(first, locker.shown(place, on));
			assertNull(place.worn(locker.equip(on)), place.text);
		}
	}

	@Test
	void whatIsOnComesOffAlsoWhenItIsLocked() {
		locker.pick(item(Place.PET, "gemhog"), UNLOCKED);
		Settings on = locker.equip(UNLOCKED);
		Settings locked = on.withWear(on.wear().withUnlocked(false));
		assertNull(Place.PET.worn(locker.equip(locked)));
	}

	@Test
	void triedOnStaysWhileYouLookAround() {
		locker.pick(item(Place.HAT, "propeller"), NEW);
		locker.open(Place.PLATE);
		locker.pick(item(Place.PLATE, "crown"), NEW);
		assertSame(Wearable.PROPELLER_CAP, locker.outfit(NEW).hat());
		assertSame(Plate.CROWN, locker.look(NEW).plate());
		locker.backToYours();
		assertNull(locker.outfit(NEW).hat());
		assertSame(Plate.NONE, locker.look(NEW).plate());
	}

	@Test
	void pickingWhatYouWearIsNotTrying() {
		locker.pick(item(Place.HAT, "propeller"), NEW);
		Settings on = locker.equip(NEW);
		locker.pick(item(Place.HAT, "ushanka"), on);
		locker.pick(item(Place.HAT, "propeller"), on);
		assertFalse(locker.isTrying());
	}

	@Test
	void filterAndSearch() {
		int hats = Place.HAT.items().size();
		assertEquals(hats, locker.items(NEW).size());
		locker.filter(Filter.OWNED);
		assertEquals(List.of("propeller"), locker.items(NEW).stream().map(LockerItem::id).toList());
		assertEquals(hats, locker.items(UNLOCKED).size());
		locker.filter(Filter.LOCKED);
		assertEquals(hats - 1, locker.items(NEW).size());
		locker.filter(Filter.ALL);
		locker.find(" CROWN");
		assertEquals(List.of("crown", "gemcrown", "icecrown", "candelabra"), locker.items(NEW).stream().map(LockerItem::id).toList());
		locker.open(Place.BACK);
		assertFalse(locker.isSearching(), "a place shows all of its things again");
	}
}
