package dev.skysurveyor.badges;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class KnownNamesTest {
	private static final UUID PRINSES = UUID.fromString("a50427ae-48e9-4dfa-b44e-f2814d58eda0");
	private final BadgeList list = BadgeList.parse("""
			{"players": [{"uuid": "a50427ae-48e9-4dfa-b44e-f2814d58eda0", "name": "Prinses", "roles": ["developer"]}]}""");

	@Test
	void listNameWorksUntilAnEntityShowsAnother() {
		KnownNames known = new KnownNames();
		BadgeList.Holder prinses = list.byUuid(PRINSES);
		assertSame(prinses, known.holder(list, "prinses"));
		known.learn(PRINSES, "Prinses");
		assertSame(prinses, known.holder(list, "Prinses"));
		known.learn(PRINSES, "Koningin");
		assertSame(prinses, known.holder(list, "koningin"));
		assertNull(known.holder(list, "Prinses"));
		known.learn(PRINSES, "Prinses");
		assertSame(prinses, known.holder(list, "Prinses"));
		assertNull(known.holder(list, "Koningin"));
	}

	@Test
	void junkIsIgnored() {
		KnownNames known = new KnownNames();
		known.learn(PRINSES, "bad name!");
		known.learn(null, "Prinses");
		known.learn(PRINSES, null);
		assertSame(list.byUuid(PRINSES), known.holder(list, "Prinses"));
		assertNull(known.holder(list, null));
		assertNull(known.holder(list, "TunnelRat42"));
		assertNull(known.holder(BadgeList.EMPTY, "Prinses"));
	}

	@Test
	void aNameBelongsToWhoHasItNow() {
		KnownNames known = new KnownNames();
		UUID listed = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		assertEquals(listed, known.owner("Miner", listed));
		known.learn(listed, "Renamed");
		assertNull(known.owner("Miner", listed));
		known.learn(other, "Miner");
		assertEquals(other, known.owner("miner", listed));
	}
}
