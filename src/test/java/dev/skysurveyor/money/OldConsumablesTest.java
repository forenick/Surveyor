package dev.skysurveyor.money;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.JsonLinesFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OldConsumablesTest {
	private static final Gson GSON = new Gson();

	@TestFactory
	Stream<DynamicTest> everyOldUseIsRead() {
		return OldSaves.withFile(ConsumableUse.FILE).stream().map(dir -> DynamicTest.dynamicTest(dir.getFileName().toString(), () -> {
			List<String> lines = OldSaves.read(dir.resolve(ConsumableUse.FILE)).lines().filter(line -> !line.isBlank()).toList();
			JsonLinesFile<ConsumableUse> file = new JsonLinesFile<>(dir.resolve(ConsumableUse.FILE), ConsumableUse.class, ConsumableUse::complete,
					Runnable::run);
			List<ConsumableUse> uses = file.load().join();
			assertEquals(true, file.allRead());
			assertEquals(lines.size(), uses.size());
			for (int i = 0; i < lines.size(); i++) {
				OldSaves.assertKept(JsonParser.parseString(lines.get(i)), GSON.toJsonTree(uses.get(i)), "line " + (i + 1), Map.of());
				assertNotNull(Consumable.byId(uses.get(i).id()), uses.get(i).id());
			}
		}));
	}
}
