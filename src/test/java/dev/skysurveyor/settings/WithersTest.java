package dev.skysurveyor.settings;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTemplate;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.sound.AlertSound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class WithersTest {
	private static final List<Record> RECORDS = List.of(MoneySettings.DEFAULTS, JournalSettings.DEFAULTS, SummarySettings.DEFAULTS,
			PersonalBestSettings.DEFAULTS, DevSettings.DEFAULTS, EntryTitleSettings.DEFAULTS, WaypointSettings.DEFAULTS,
			CalculatorSettings.DEFAULTS, BadgeSettings.DEFAULTS, MiningSettings.DEFAULTS, SoundSettings.DEFAULTS, TitleSettings.DEFAULTS,
			JournalLayout.DEFAULTS, LooksSettings.DEFAULTS, PortalSettings.DEFAULTS, SkillSettings.DEFAULTS, UpdateSettings.DEFAULTS, ScreenSettings.DEFAULTS,
			CosmeticSettings.DEFAULTS, WearSettings.DEFAULTS, PerformanceSettings.DEFAULTS, Settings.DEFAULTS);

	private static final Map<String, Set<String>> WIDER = Map.of(
			"CosmeticSettings.withTitle", Set.of("title", "unsent"),
			"CosmeticSettings.withPlate", Set.of("plate", "unsent"),
			"MoneySettings.withOwnMetal", Set.of("ownMetal", "campfires", "consumables"),
			"EntryTitleSettings.withTemplate", Set.of("title", "lines", "rules"));

	private static final Set<String> NEEDS_A_JOURNAL = Set.of("CalculatorSettings.withKnown");

	@Test
	void everyWitherChangesOnlyItsOwnComponent() throws Exception {
		Map<Class<?>, Object> changed = new HashMap<>();
		changed.put(TitleSettings.class, TitleSettings.DEFAULTS.with(AlertText.PITY, false, "&cOwn title"));
		changed.put(SoundSettings.class, SoundSettings.DEFAULTS.withVolume(AlertSound.READY, 35));
		for (Record record : RECORDS) {
			Class<?> type = record.getClass();
			Map<String, String> owners = new TreeMap<>();
			for (Method wither : withers(type)) {
				String name = type.getSimpleName() + "." + wither.getName();
				Set<String> touched = new TreeSet<>();
				for (Object value : samples(wither.getGenericParameterTypes()[0], changed)) {
					Record result = (Record) wither.invoke(record, value);
					Set<String> differing = differing(record, result);
					if (!differing.isEmpty()) changed.putIfAbsent(type, result);
					touched.addAll(differing);
				}
				assertFalse(touched.isEmpty(), name + " changes nothing");
				if (WIDER.containsKey(name)) {
					assertEquals(WIDER.get(name), touched, name);
					continue;
				}
				assertEquals(1, touched.size(), name + " changes " + touched);
				String other = owners.put(touched.iterator().next(), name);
				assertNull(other, name + " changes the same component as " + other);
			}
		}
	}

	private static List<Method> withers(Class<?> type) {
		return Arrays.stream(type.getMethods())
				.filter(m -> m.getName().startsWith("with") && m.getParameterCount() == 1 && m.getReturnType() == type)
				.filter(m -> !NEEDS_A_JOURNAL.contains(type.getSimpleName() + "." + m.getName()))
				.sorted(Comparator.comparing(Method::getName)).toList();
	}

	private static Set<String> differing(Record before, Record after) throws Exception {
		Set<String> names = new TreeSet<>();
		for (RecordComponent part : before.getClass().getRecordComponents()) {
			if (!Objects.equals(part.getAccessor().invoke(before), part.getAccessor().invoke(after))) names.add(part.getName());
		}
		return names;
	}

	private static List<?> samples(Type type, Map<Class<?>, Object> changed) {
		if (type == boolean.class || type == Boolean.class) return List.of(true, false);
		if (type == int.class) return List.of(5, 10, 45, 70);
		if (type == double.class) return List.of(2.5, 7.5);
		if (type == Long.class) return List.of(5L);
		if (type == String.class) return List.of("JADE");
		if (type == ItemRules.class) return List.of(ItemRules.NONE.withCount("GLOSSY_GEMSTONE", false));
		if (type == LeftOut.class) return List.of(new LeftOut(List.of(7L), List.of(70L)));
		if (type == EntryTemplate.class) return List.of(new EntryTemplate("&e{shaft_name}", List.of("{event}"), ""));
		if (type instanceof Class<?> c && c.isEnum()) return List.of(c.getEnumConstants());
		if (type instanceof Class<?> c && c.isRecord()) return List.of(changed.get(c));
		if (type.getTypeName().equals("java.util.List<java.lang.String>")) return List.of(List.of("shaft", "coins"));
		if (type.getTypeName().endsWith("PersonalBests$Def>")) return List.of(PersonalBests.DEFAULTS.subList(0, 1));
		throw new AssertionError("no sample for " + type.getTypeName());
	}
}
