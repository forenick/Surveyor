package dev.skysurveyor.tools;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.progression.Upgrades;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebCasesTest {
	@Test
	void aPerkCountsWithoutTheOmelettesLevel() {
		String trees = "{\"HOTM 1\":{\"perks\":{\"Mining Speed\":{\"level\":41,\"max\":50,\"enabled\":true,\"next\":41},"
				+ "\"Professional\":{\"level\":140,\"max\":140,\"enabled\":true},\"Surveyor\":{\"level\":5,\"max\":20,\"enabled\":false,\"next\":6}}}}";
		Map<String, Integer> perks = WebSetsTool.perks(Upgrades.defaults(), JsonParser.parseString(trees).getAsJsonObject());
		assertEquals(40, perks.get("mining_speed"));
		assertEquals(140, perks.get("professional"));
		assertEquals(0, perks.get("surveyor"));
	}

	@Test
	void theSameCasesEveryTimeWithEveryAnswerInThem() {
		JsonObject made = WebCases.make();
		assertEquals(made, WebCases.make());
		JsonArray cases = made.getAsJsonArray("cases");
		assertTrue(cases.size() > 500);
		Set<String> answers = new HashSet<>();
		for (JsonElement c : cases) {
			JsonObject rows = c.getAsJsonObject().getAsJsonObject("answer").getAsJsonObject("rows");
			assertEquals(12, rows.size());
			for (JsonElement row : rows.asMap().values()) {
				row.getAsJsonObject().getAsJsonArray("answers").forEach(answer -> answers.add(answer.getAsString()));
			}
		}
		assertEquals(Set.of("MINE", "CLOSE", "SKIP"), answers);
	}
}
