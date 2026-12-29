package dev.skysurveyor.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MiningPlacesTest {
	private final MiningPlaces places = MiningPlaces.defaults();

	@Test
	void theTunnelsAreTheirOwnPlaceOnTheDwarvenIsland() {
		assertEquals("Glacite Tunnels", places.place("Dwarven Mines", "Glacite Tunnels"));
		assertEquals("Glacite Tunnels", places.place("Dwarven Mines", "Dwarven Base Camp"));
		assertEquals("Glacite Tunnels", places.place("Dwarven Mines", "Great Glacite Lake"));
		assertEquals("Glacite Tunnels", places.place("Dwarven Mines", "Fossil Research Center"));
		assertEquals("Glacite Tunnels", places.place("Mineshaft", "Glacite Mineshafts"));
		assertEquals("Dwarven Mines", places.place("Dwarven Mines", "Rampart's Quarry"));
		assertEquals("Dwarven Mines", places.place("Dwarven Mines", "Dwarven Mines"));
		assertEquals("Dwarven Mines", places.place("Dwarven Mines", "Royal Mines"));
		assertEquals("Dwarven Mines", places.place("Dwarven Mines", "The Lift"));
	}

	@Test
	void aZoneNotReadYetStillHasAPlace() {
		assertEquals("Dwarven Mines", places.place("Dwarven Mines", null));
		assertEquals("Glacite Tunnels", places.place("Mineshaft", null));
		assertEquals("Golemforge", places.place("Golemforge", null));
	}

	@Test
	void elsewhereIsEveryIslandWithoutShafts() {
		assertEquals("Crystal Hollows", places.elsewhere("Crystal Hollows", "Jungle"));
		assertEquals("Golemforge", places.elsewhere("Golemforge", null));
		assertEquals("Deep Caverns", places.elsewhere("Deep Caverns", "Lapis Quarry"));
		assertNull(places.elsewhere("Dwarven Mines", "Royal Mines"), "the shaft journal counts the whole island");
		assertNull(places.elsewhere("Dwarven Mines", null));
		assertNull(places.elsewhere("Mineshaft", "Glacite Mineshafts"));
		assertNull(places.elsewhere("Hub", "Coal Mine"));
		assertNull(places.elsewhere(null, null));
	}

	@Test
	void otherIslands() {
		assertEquals("Golemforge", places.place("Golemforge", "Copper Mine"));
		assertEquals("Crystal Hollows", places.place("Crystal Hollows", "Jungle"));
		assertEquals("Crystal Hollows", places.place("Crystal Hollows", "Khazad-dûm"));
		assertEquals("Deep Caverns", places.place("Deep Caverns", "Lapis Quarry"));
		assertEquals("Deep Caverns", places.place("Deep Caverns", "Deep Caverns"));
		assertNull(places.place("Hub", "Coal Mine"));
		assertNull(places.place("Private Island", "Your Island"));
		assertNull(places.place(null, "Glacite Tunnels"), "tab list not loaded");
	}
}
