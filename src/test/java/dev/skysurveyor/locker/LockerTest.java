package dev.skysurveyor.locker;

import java.time.Month;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.locker.Locker.Filter;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.settings.WearSettings;
import dev.skysurveyor.wear.Wearable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockerTest {
	private static final Settings NEW = Settings.DEFAULTS;

	private final Locker locker = new Locker();

	@AfterEach
	void lock() {
		System.clearProperty(Locker.UNLOCKED);
	}

	private static void unlock() {
		System.setProperty(Locker.UNLOCKED, "true");
	}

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
	void theLockerIsHiddenAndWhatWasPickedStaysSaved() {
		assertFalse(WearSettings.ON);
		Settings saved = Place.PET.wear(NEW, item(Place.PET, "icewhelp"));
		assertEquals("icewhelp", saved.wear().pet());
	}

	@Test
	void lockedCanBeTriedOnButNotEquipped() {
		LockerItem crown = item(Place.HAT, "gemcrown");
		locker.pick(crown, NEW);
		assertSame(crown, locker.picked(NEW));
		assertSame(Wearable.GEM_CROWN, locker.outfit(NEW).hat());
		assertEquals(NEW, locker.equip(NEW));
		assertTrue(locker.isTrying(), "it stays on the preview");
		unlock();
		assertEquals("gemcrown", locker.equip(NEW).wear().hat());
		assertFalse(locker.isTrying());
	}

	@Test
	void equipTwiceTakesItOff() {
		unlock();
		for (Place place : Place.values()) {
			LockerItem first = place.items().getFirst();
			locker.pick(first, NEW);
			Settings on = locker.equip(NEW);
			assertSame(first, place.worn(on));
			assertSame(first, locker.shown(place, on));
			assertNull(place.worn(locker.equip(on)), place.text);
		}
	}

	@Test
	void whatIsOnComesOffAlsoWhenItIsLocked() {
		unlock();
		locker.pick(item(Place.PET, "icewhelp"), NEW);
		Settings on = locker.equip(NEW);
		lock();
		assertNull(Place.PET.worn(locker.equip(on)));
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
		unlock();
		locker.pick(item(Place.HAT, "propeller"), NEW);
		Settings on = locker.equip(NEW);
		locker.pick(item(Place.HAT, "ushanka"), on);
		locker.pick(item(Place.HAT, "propeller"), on);
		assertFalse(locker.isTrying());
	}

	@Test
	void comingSoonIsLastAndForNobody() {
		LockerItem diver = item(Place.HAT, "diver");
		assertTrue(diver.isSoon());
		assertTrue(Place.HAT.items().getLast().isSoon());
		unlock();
		locker.pick(diver, NEW);
		assertSame(Wearable.LAKE_DIVER, locker.outfit(NEW).hat(), "you can try it on");
		assertEquals(NEW, locker.equip(NEW));
		for (Filter filter : List.of(Filter.OWNED, Filter.LOCKED)) {
			locker.filter(filter);
			assertFalse(locker.items(NEW).contains(diver));
		}
	}

	@Test
	void shaftSantaIsFreeInDecember() {
		LockerItem santa = item(Place.HAT, "santalantern");
		assertTrue(Locker.isOwned(santa, Month.DECEMBER));
		assertFalse(Locker.isOwned(santa, Month.JANUARY));
		assertFalse(Locker.isOwned(item(Place.HAT, "propeller"), Month.DECEMBER));
	}

	@Test
	void filterAndSearch() {
		locker.open(Place.PLATE);
		int plates = Place.PLATE.items().size();
		assertEquals(plates, locker.items(NEW).size());
		locker.filter(Filter.OWNED);
		assertEquals(List.of("glacite"), locker.items(NEW).stream().map(LockerItem::id).toList());
		unlock();
		assertEquals(plates, locker.items(NEW).size());
		lock();
		locker.filter(Filter.LOCKED);
		assertEquals(plates - 1, locker.items(NEW).size());
		locker.filter(Filter.ALL);
		locker.find(" CROWN");
		assertEquals(List.of("icecrown", "candelabra", "gemcrown"), locker.items(NEW).stream().map(LockerItem::id).toList());
		locker.open(Place.BACK);
		assertFalse(locker.isSearching(), "a place shows all of its things again");
	}
}
