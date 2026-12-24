package dev.skysurveyor.tools;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebCasesTest {
	@Test
	void theSameCasesEveryTimeWithEveryAnswerInThem() {
		JsonObject made = WebCases.make();
		assertEquals(made, WebCases.make());
		JsonArray cases = made.getAsJsonArray("cases");
		assertTrue(cases.size() > 500);
		StringBuilder answers = new StringBuilder();
		for (JsonElement c : cases) {
			JsonObject rows = c.getAsJsonObject().getAsJsonObject("table").getAsJsonObject("rows");
			assertEquals(12, rows.size());
			rows.asMap().values().forEach(row -> answers.append(row.getAsJsonObject().get("answers").getAsString()));
		}
		for (String answer : new String[] {"M", "Y", "S"}) assertTrue(answers.indexOf(answer) >= 0, answer);
	}
}
