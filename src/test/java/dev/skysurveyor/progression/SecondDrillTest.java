package dev.skysurveyor.progression;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.money.ItemPrice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class SecondDrillTest {
	private static final long NOW = 1_800_000_000_000L;
	private static final Upgrades ALL = Upgrades.defaults();
	private static final Upgrades.Upgrade LUSTROUS = ALL.get("lustrous_drill");
	private static final Valued.Have DIVINE = new Valued.Have(-1, 3, false, null);

	@Test
	void aMythicMainDrillGetsAMythicSecondOne() {
		Gear gear = OwnedTest.playerGear(NOW);
		gear.mark("drill_recomb", -1, NOW);
		ProgressionList.Row row = ProgressionListTest.build(gear, id -> new ItemPrice(null, null, 1_000_000.0)).row("lustrous_drill");
		assertEquals(60.0, row.valued().step().get("tunnel:mining_speed"));
		assertEquals(-1.7, row.valued().step().get("tunnel:fortune_per_cold"));
		assertEquals(List.of("DIVAN_DRILL", "GLEAMING_CRYSTAL"), row.parts().stream().map(ProgressionList.PricePart::id).toList());
		assertEquals(2_000_000, row.valued().price(), 1e-6);
	}

	@Test
	void theRecombobulatorIsInThePrice() {
		assertEquals(110.0, SecondDrill.price(ALL, LUSTROUS, DIVINE, 100.0, Map.of("RECOMBOBULATOR_3000", 10.0)));
		assertNull(SecondDrill.price(ALL, LUSTROUS, DIVINE, 100.0, Map.of()));
		assertEquals(100.0, SecondDrill.price(ALL, LUSTROUS, Valued.Have.NONE, 100.0, Map.of()));
	}

	@Test
	void aSecondDrillYouHaveStaysAsItIs() {
		Valued.Have mythic = new Valued.Have(0, 2, true, null);
		assertSame(mythic, SecondDrill.have(ALL, LUSTROUS, mythic, id -> new Valued.Have(0)));
		assertEquals(3, SecondDrill.have(ALL, LUSTROUS, Valued.Have.NONE, id -> new Valued.Have(0)).rarity());
	}
}
