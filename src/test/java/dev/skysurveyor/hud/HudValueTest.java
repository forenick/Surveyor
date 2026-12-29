package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.hud.HudValue.Kind;
import dev.skysurveyor.hud.HudValue.Range;
import dev.skysurveyor.skills.SkillLevels;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudValueTest {
	@Test
	void everyValueHasAUsableIdAndExamples() {
		Set<String> ids = new HashSet<>();
		for (HudValue value : HudValue.values()) {
			assertTrue(ids.add(value.id()), "id twice: " + value.id());
			assertTrue(value.id().matches("[a-z_]+"), "not a tag id: " + value.id());
			if (!value.hasNumber()) continue;
			List<Range> ranges = new ArrayList<>(value.ranges());
			if (ranges.isEmpty()) ranges.add(null);
			for (Range range : ranges) {
				Object example = HudData.EXAMPLE.get(value, range);
				String where = value.id() + " " + range;
				assertTrue(example != null, "no example for " + where);
				Class<?> type = value.kind() == Kind.COINS || value.kind() == Kind.DECIMAL ? Double.class
						: value.kind() == Kind.LEVEL ? SkillLevels.Level.class : Long.class;
				assertEquals(type, example.getClass(), "example type of " + where);
			}
		}
	}
}
