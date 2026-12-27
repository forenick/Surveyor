package dev.skysurveyor.locker;

import java.time.Month;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.locker.Locker.Filter;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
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
	void titlesAndNameplatesStayOutOfSight() {
		assertEquals(List.of(Place.HAT, Place.BACK, Place.PET, Place.AROUND, Place.GROUND), Place.SHOWN);
		Settings saved = Place.PLATE.wear(Place.TITLE.wear(NEW, item(Place.TITLE, "surveyor")), item(Place.PLATE, "crown"));
		assertSame(Look.NONE, locker.look(saved), "one picked before isn't on the preview");
		for (String name : List.of("Show cosmetics", "Delete my data")) {
			assertTrue(SettingsList.CATEGORIES.stream().flatMap(c -> c.settings().stream()).noneMatch(s -> s.name().equals(name)), name);
		}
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
		locker.pick(item(Place.PET, "icewhelp"), UNLOCKED);
		Settings on = locker.equip(UNLOCKED);
		Settings locked = on.withWear(on.wear().withUnlocked(false));
		assertNull(Place.PET.worn(locker.equip(locked)));
	}

	@Test
	void triedOnStaysWhileYouLookAround() {
		locker.pick(item(Place.HAT, "propeller"), NEW);
		locker.open(Place.PET);
		locker.pick(item(Place.PET, "icewhelp"), NEW);
		assertSame(Wearable.PROPELLER_CAP, locker.outfit(NEW).hat());
		assertSame(Wearable.ICE_WHELP, locker.outfit(NEW).pet());
		locker.backToYours();
		assertNull(locker.outfit(NEW).hat());
		assertNull(locker.outfit(NEW).pet());
	}

	@Test
	void pickingWhatYouWearIsNotTrying() {
		locker.pick(item(Place.HAT, "propeller"), UNLOCKED);
		Settings on = locker.equip(UNLOCKED);
		locker.pick(item(Place.HAT, "ushanka"), on);
		locker.pick(item(Place.HAT, "propeller"), on);
		assertFalse(locker.isTrying());
	}

	@Test
	void comingSoonIsLastAndForNobody() {
		LockerItem diver = item(Place.HAT, "diver");
		assertTrue(diver.isSoon());
		assertTrue(Place.HAT.items().getLast().isSoon());
		locker.pick(diver, UNLOCKED);
		assertSame(Wearable.LAKE_DIVER, locker.outfit(UNLOCKED).hat(), "you can try it on");
		assertEquals(UNLOCKED, locker.equip(UNLOCKED));
		for (Filter filter : List.of(Filter.OWNED, Filter.LOCKED)) {
			locker.filter(filter);
			assertFalse(locker.items(NEW).contains(diver));
			assertFalse(locker.items(UNLOCKED).contains(diver));
		}
	}

	@Test
	void shaftSantaIsFreeInDecember() {
		LockerItem santa = item(Place.HAT, "santalantern");
		assertTrue(Locker.isOwned(santa, NEW, Month.DECEMBER));
		assertFalse(Locker.isOwned(santa, NEW, Month.JANUARY));
		assertFalse(Locker.isOwned(item(Place.HAT, "propeller"), NEW, Month.DECEMBER));
	}

	@Test
	void filterAndSearch() {
		locker.open(Place.PLATE);
		int plates = Place.PLATE.items().size();
		assertEquals(plates, locker.items(NEW).size());
		locker.filter(Filter.OWNED);
		assertEquals(List.of("glacite"), locker.items(NEW).stream().map(LockerItem::id).toList());
		assertEquals(plates, locker.items(UNLOCKED).size());
		locker.filter(Filter.LOCKED);
		assertEquals(plates - 1, locker.items(NEW).size());
		locker.filter(Filter.ALL);
		locker.find(" CROWN");
		assertEquals(List.of("icecrown", "candelabra", "gemcrown"), locker.items(NEW).stream().map(LockerItem::id).toList());
		locker.open(Place.BACK);
		assertFalse(locker.isSearching(), "a place shows all of its things again");
	}
}
