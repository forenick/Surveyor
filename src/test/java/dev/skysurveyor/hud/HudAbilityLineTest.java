package dev.skysurveyor.hud;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.ability.AbilityTimer.Phase;
import dev.skysurveyor.ability.AbilityTimer.View;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class HudAbilityLineTest {
	private static final String BOOST = "Mining Speed Boost";

	private static HudData data(View view) {
		return HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults()).ability(view);
	}

	private static Box box(Line line) {
		Box box = new Box();
		box.lines.add(line);
		return box;
	}

	@Test
	void easyLineNameIsTheLabel() {
		Line line = new Line(HudValue.PICKAXE_ABILITY);
		Box box = box(line);
		assertEquals("§7Mining Speed Boost: §f23s", HudBoxText.line(box, line, data(new View(BOOST, Phase.COOLDOWN, 22_100L)), false));
		assertEquals("§7Mining Speed Boost: §f§eactive 12s§f", HudBoxText.line(box, line, data(new View(BOOST, Phase.ACTIVE, 11_500L)), false));
		assertEquals("§7Mining Speed Boost: §f§aReady§f", HudBoxText.line(box, line, data(new View(BOOST, Phase.READY, null)), false));
		assertEquals("§7Mining Speed Boost: §f§6Hold for spawn§f", HudBoxText.line(box, line, data(new View(BOOST, Phase.HOLD, null)), false));
		assertEquals("§7Pickobulus: §f...", HudBoxText.line(box, line, data(new View("Pickobulus", Phase.COOLDOWN, null)), false));
		assertEquals("§7Mining Speed Boost: §f23s", HudBoxText.line(box, line, HudData.EXAMPLE, true), "editor example");
		assertNull(HudBoxText.line(box, line, data(null), false), "hidden while nothing is known");
	}

	@Test
	void ownColoursAndTypedLabel() {
		Line line = new Line(HudValue.PICKAXE_ABILITY);
		line.labelColor = "b";
		line.valueColor = "e";
		Box box = box(line);
		assertEquals("§bMining Speed Boost: §e23s", HudBoxText.line(box, line, data(new View(BOOST, Phase.COOLDOWN, 23_000L)), false));
		line.prefix = "MSB ";
		assertEquals("§bMSB §e23s", HudBoxText.line(box, line, data(new View(BOOST, Phase.COOLDOWN, 23_000L)), false), "a typed label takes the name's place");
	}

	@Test
	void oldTagRendersAsBefore() {
		Line line = new Line(HudValue.PICKAXE_ABILITY);
		line.advanced = true;
		line.text = "{pickaxe_ability}";
		Box box = box(line);
		HudData cooldown = data(new View(BOOST, Phase.COOLDOWN, 23_000L));
		assertEquals("§7Mining Speed Boost: 23s", HudFixtures.lines(box, cooldown, false).getFirst());
		line.text = "&e{ability_name} &v{ability_time}";
		assertEquals("§7§eMining Speed Boost §f23s", HudFixtures.lines(box, cooldown, false).getFirst());
		assertEquals("§7§eMining Speed Boost §f§aReady§f", HudFixtures.lines(box, data(new View(BOOST, Phase.READY, null)), false).getFirst());
	}

	@Test
	void startAgainFromTheLineSplitsIt() {
		Line line = new Line(HudValue.PICKAXE_ABILITY);
		assertEquals("{ability_name}: &v{ability_time}", HudBoxText.basicText(new Box(), line));
		line.prefix = "MSB ";
		assertEquals("MSB &v{ability_time}", HudBoxText.basicText(new Box(), line));
	}

	@Test
	void newTagsAreForTextOnly() {
		assertSame(HudValue.ABILITY_NAME, HudValue.byTag("ability_name"));
		assertSame(HudValue.ABILITY_TIME, HudValue.byTag("ability_time"));
		assertFalse(HudValue.ABILITY_NAME.inAddLine());
		assertFalse(HudValue.ABILITY_TIME.inAddLine());
		assertEquals("23s", HudData.EXAMPLE.getOrExample(HudValue.ABILITY_TIME, null, null));
	}
}
