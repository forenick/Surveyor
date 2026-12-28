package dev.skysurveyor.hud;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.money.MeterView;
import dev.skysurveyor.money.RngMeter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeterRowsTest {
	private static final Map<String, Double> XP = Map.of("Lapis", 500.0, "Umber", 2_500.0, "Tungsten", 2_500.0, "Vanguard", 25_000.0);
	private static final List<Corpse> SHAFT = List.of(new Corpse("Lapis", true), new Corpse("Lapis", false), new Corpse("Tungsten", false));
	private static final List<Corpse> VANGUARD = List.of(new Corpse("Vanguard", false));

	private static RngMeter locket(Double stored, Boolean selected) {
		return new RngMeter("Shattered Locket", 2_500_000, XP, 10, stored, selected);
	}

	private static List<String> rows(RngMeter meter, Double best, Double gain, List<Corpse> corpses) {
		return MeterRows.of(MeterView.of(meter, best, gain, corpses, 0)).stream()
				.map(row -> row.graph() != null ? "bar" : (row.text() + "|" + row.right()).replaceAll("§.", "")).toList();
	}

	private static List<String> with(String... rows) {
		return Arrays.asList(rows);
	}

	@Test
	void inTheTunnels() {
		assertEquals(with("Shattered Locket|", "1,518,100/2.5M|60.7%", "bar", "Lapis left|1,786", "or keys|358", "or Vanguards|36"),
				rows(locket(1_518_100.0, true), null, null, List.of()));
	}

	@Test
	void lastLineFollowsTheShaft() {
		assertEquals("In here|+3,300", rows(locket(1_518_100.0, true), null, null, SHAFT).getLast());
		assertEquals("In here|all looted", rows(locket(1_518_100.0, true), null, null, List.of(new Corpse("Vanguard", true))).getLast());
		assertEquals("Locket chance|2.0%", rows(locket(1_518_100.0, true), null, null, VANGUARD).getLast());
		assertEquals("Locket chance|0.9%", rows(locket(1_518_100.0, false), null, null, VANGUARD).getLast());
		assertEquals("Locket chance|100%", rows(locket(2_500_000.0, true), null, null, VANGUARD).getLast());
	}

	@Test
	void aBookIsNamedShort() {
		RngMeter book = new RngMeter("Enchanted Book (Ice Cold I)", 60_000, XP, 10, 60_000.0, true);
		assertEquals("Book chance|100%", rows(book, null, null, VANGUARD).getLast());
	}

	@Test
	void saysWhatToDo() {
		assertEquals("Take it off now|", rows(locket(1_518_100.0, true), 0.5084, null, List.of()).get(3));
		assertFalse(rows(locket(1_518_100.0, true), null, null, List.of()).contains("Take it off now|"));
		assertEquals(with("Shattered Locket|off", "2,500,000/2.5M|100.0%", "bar", "Pick it now|"), rows(locket(2_500_000.0, false), null, null, List.of()));
		assertEquals("2,499,900/2.5M|99.9%", rows(locket(2_499_900.0, true), null, null, List.of()).get(1), "not full yet");
	}

	@Test
	void gainTakesThePercentsPlace() {
		assertEquals("1,518,650/2.5M|+550", rows(locket(1_518_650.0, true), null, 550.0, SHAFT).get(1));
	}

	@Test
	void markAndOneWidth() {
		HudGraph.Bar bar = (HudGraph.Bar) MeterRows.of(MeterView.of(locket(1_250_000.0, true), 0.5084, null, SHAFT, 0)).get(2).graph();
		assertEquals(0.5, bar.fill());
		assertEquals(0.5084, bar.mark());
		assertEquals(120, bar.minWidth());
	}

	@Test
	void beforeTheMenuWasOpened() {
		assertEquals(with("Open your RNG meter|"), rows(locket(null, null), null, null, SHAFT));
		assertEquals(with("Pick a drop on your RNG meter|"), rows(RngMeter.NONE, null, null, SHAFT));
		assertTrue(MeterRows.of(null).isEmpty(), "the saved meter isn't read yet");
	}

	@Test
	void presetDrawsTheRows() {
		Box box = HudLayout.presets().getLast().box().get();
		assertTrue(box.visible(true, false) && box.visible(false, true));
		assertEquals(7, HudBoxText.rows(box, HudFixtures.empty(), true).size(), "the example while there's no meter");
		assertTrue(HudBoxText.rows(box, HudFixtures.empty(), false).isEmpty());
		HudData data = HudFixtures.empty().meter(MeterView.of(locket(1_518_100.0, true), null, null, List.of(), 0));
		assertEquals(6, HudBoxText.rows(box, data, false).size());
		assertEquals("60.7%", HudBoxText.text(HudValue.RNG_METER, null, null, 0, data, true));
	}
}
