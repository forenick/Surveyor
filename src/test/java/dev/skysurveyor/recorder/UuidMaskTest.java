package dev.skysurveyor.recorder;

import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// real line shapes from nicks logs, uuids made up
class UuidMaskTest {
	private static final String PROFILE = "11111111-2222-4333-8444-555555555555";
	private static final String DRILL = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee";

	@Test
	void sameUuidSameMask() {
		UuidMask mask = new UuidMask();
		assertEquals("Profile ID: uuid1", mask.apply("Profile ID: " + PROFILE));
		assertEquals("uuid2 uuid1", mask.apply(DRILL + " " + PROFILE.toUpperCase()));
		assertEquals("uuid1", mask.apply(PROFILE.replace("-", "")), "w/o dashes");
		mask.reset();
		assertEquals("uuid1", mask.apply(DRILL));
	}

	@Test
	void colourCodeRightBeforeIt() {
		UuidMask mask = new UuidMask();
		for (String code : List.of("§a", "§r", "§F", "§#12abEF", "§x§1§2§a§b§e§f")) {
			assertEquals("§eProfile ID: " + code + "uuid1", mask.apply("§eProfile ID: " + code + PROFILE), code);
			assertEquals(code + "uuid1§r", mask.apply(code + PROFILE.replace("-", "") + "§r"), code);
		}
		assertEquals("Profile ID: uuid1", mask.apply("Profile ID: " + PROFILE));
	}

	@Test
	void customDataAndGearSeen() {
		UuidMask mask = new UuidMask();
		JsonObject held = json("{\"type\":\"held_item\",\"item\":{\"custom_data\":\"{id:\\\"DIVAN_DRILL\\\",timestamp:1767487686571L,uuid:\\\"" + DRILL
				+ "\\\"}\",\"lore\":[\"" + PROFILE + "\"]}}");
		mask.apply(held);
		assertEquals("{id:\"DIVAN_DRILL\",timestamp:1767487686571L,uuid:\"uuid1\"}", held.getAsJsonObject("item").get("custom_data").getAsString());
		assertEquals("uuid2", held.getAsJsonObject("item").getAsJsonArray("lore").get(0).getAsString());
		JsonObject gear = json("{\"t\":1,\"type\":\"gear_seen\",\"key\":\"shaft.drill\",\"value\":{\"data\":{\"id\":\"DIVAN_DRILL\",\"uuid\":\"" + DRILL + "\"}}}");
		mask.apply(gear);
		assertEquals("{\"t\":1,\"type\":\"gear_seen\",\"key\":\"shaft.drill\",\"value\":{\"data\":{\"id\":\"DIVAN_DRILL\",\"uuid\":\"uuid1\"}}}",
				gear.toString());
	}

	@Test
	void otherHexStays() {
		UuidMask mask = new UuidMask();
		String skin = "textures/texture/" + "ab12".repeat(16);
		assertEquals(skin, mask.apply(skin));
	}

	private static JsonObject json(String line) {
		return JsonParser.parseString(line).getAsJsonObject();
	}
}
