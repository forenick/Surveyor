package dev.skysurveyor.settings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTemplate;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.locker.LockerItem;
import dev.skysurveyor.locker.Place;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.SettingsList.Category;
import dev.skysurveyor.sound.AlertSound;
import dev.skysurveyor.sound.BuiltInSound;
import dev.skysurveyor.wear.Gem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

class WrittenConfigTest {
	private static final Path EXPECTED = Path.of("src/test/resources/written-config");

	record Step(String label, UnaryOperator<Settings> change) {
	}

	@Test
	void freshFileThenEveryChange(@TempDir Path tmp) throws Exception {
		Path file = tmp.resolve("config.json");
		ConfigFile config = new ConfigFile(tmp);
		config.reloadIfChanged();
		assertExpected("fresh.json", Files.readString(file));

		assertExpected("steps.txt", run(config, file));
		assertExpected("changed.json", Files.readString(file));

		ConfigFile again = new ConfigFile(tmp);
		again.reloadIfChanged();
		assertEquals(config.get(), again.get(), "the changed file reads back the same");
	}

	static String run(ConfigFile config, Path file) throws IOException {
		StringBuilder log = new StringBuilder();
		Map<String, String> before = flat(file);
		for (Step step : steps()) {
			apply(config, step.change());
			Map<String, String> after = flat(file);
			log.append(step.label()).append('\n');
			for (Map.Entry<String, String> e : after.entrySet()) {
				if (!e.getValue().equals(before.get(e.getKey()))) log.append("  ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
			}
			for (String key : before.keySet()) {
				if (!after.containsKey(key)) log.append("  -").append(key).append('\n');
			}
			before = after;
		}
		return log.toString();
	}

	private static void apply(ConfigFile config, UnaryOperator<Settings> change) {
		Settings before = config.get();
		Settings after = change.apply(before);
		for (ConfigSection<?> section : ConfigSection.ALL) save(config, section, before, after);
	}

	private static <T> void save(ConfigFile config, ConfigSection<T> section, Settings before, Settings after) {
		T old = section.of(before);
		T value = section.of(after);
		if (value.equals(old)) return;
		config.set(section, value);
		config.save(section, old, value);
	}

	private static Map<String, String> flat(Path file) throws IOException {
		Map<String, String> flat = new LinkedHashMap<>();
		JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		for (Map.Entry<String, JsonElement> section : json.entrySet()) {
			if (!section.getValue().isJsonObject()) {
				flat.put(section.getKey(), section.getValue().toString());
				continue;
			}
			section.getValue().getAsJsonObject().entrySet().forEach(e -> flat.put(section.getKey() + "." + e.getKey(), e.getValue().toString()));
		}
		return flat;
	}

	private static void assertExpected(String name, String actual) throws IOException {
		Path file = EXPECTED.resolve(name);
		Path fresh = EXPECTED.resolve(name + ".new");
		if (!Files.exists(file)) {
			Files.createDirectories(EXPECTED);
			Files.writeString(fresh, actual);
			fail("no " + file + " yet, wrote " + fresh.getFileName());
		}
		String expected = Files.readString(file);
		if (expected.equals(actual)) Files.deleteIfExists(fresh);
		else Files.writeString(fresh, actual);
		assertEquals(expected, actual, "config.json is written differently now, see " + fresh.getFileName());
	}

	private static List<Step> steps() {
		List<Step> steps = new ArrayList<>();
		for (Category category : SettingsList.CATEGORIES) {
			for (Setting setting : category.settings()) add(steps, category.name(), setting);
		}

		steps.add(new Step("show cosmetics", s -> s.withCosmetics(s.cosmetics().withOnline(true))));
		steps.add(new Step("spawn chart line", s -> s.withJournal(s.journal().withSpawnChart(JournalSettings.ChartType.LINE))));
		steps.add(new Step("coin chart line", s -> s.withJournal(s.journal().withCoinChart(JournalSettings.ChartType.LINE))));
		steps.add(new Step("stats range", s -> s.withJournal(s.journal().withStatsRange(StatsRange.LAST_7_DAYS))));

		steps.add(new Step("typed spawn", s -> s.withCalculator(s.calculator().withTyped("spawn", 92.0))));
		steps.add(new Step("typed setup", s -> s.withCalculator(s.calculator().withTyped("setup", 30.0))));
		steps.add(new Step("typed spawn cleared", s -> s.withCalculator(s.calculator().withTyped("spawn", null))));
		steps.add(new Step("spawn gem", s -> s.withCalculator(s.calculator().withSpawnGem("JADE"))));
		steps.add(new Step("calculator range", s -> s.withCalculator(s.calculator().withRange(StatsRange.ALL_TIME))));
		steps.add(new Step("average spawn", s -> s.withCalculator(s.calculator().withAverageSpawn(CalculatorSettings.AverageSpawn.MIDDLE))));
		steps.add(new Step("legacy cells", s -> s.withCalculator(s.calculator().withLegacyCells(true))));
		steps.add(new Step("whole ticks", s -> s.withCalculator(s.calculator().withFractionalTicks(false))));
		steps.add(new Step("fractional ticks again", s -> s.withCalculator(s.calculator().withFractionalTicks(true))));
		steps.add(new Step("folded", s -> s.withCalculator(s.calculator().withFolded("past", true))));
		steps.add(new Step("left out", s -> s.withCalculator(s.calculator().withLeftOut(new LeftOut(List.of(7L), List.of(70L))))));
		steps.add(new Step("left out, none known", s -> s.withCalculator(s.calculator().withKnown(List.of()))));
		steps.add(new Step("left out again", s -> s.withCalculator(s.calculator().withLeftOut(new LeftOut(List.of(8L), List.of())))));
		steps.add(new Step("calculator reset", s -> s.withCalculator(s.calculator().reset())));
		steps.add(new Step("typed setup again", s -> s.withCalculator(s.calculator().withTyped("setup", 45.0))));

		ItemRules rules = ItemRules.NONE.withSell(ItemRules.part(Part.MINED), ItemRules.Sell.SELL_OFFER).withCount("GLOSSY_GEMSTONE", false);
		steps.add(new Step("item rules", s -> s.withMoney(s.money().withItemRules(rules))));

		steps.add(new Step("own title", s -> s.withTitles(s.titles().with(AlertText.PITY, false, "&cOwn title"))));
		steps.add(new Step("own line", s -> s.withTitles(s.titles().with(AlertText.PITY, true, "&7Own line"))));
		steps.add(new Step("own goal title", s -> s.withTitles(s.titles().with(AlertText.GOAL, false, "&6Done"))));
		steps.add(new Step("title reset", s -> s.withTitles(s.titles().reset(AlertText.PITY))));

		for (AlertSound sound : AlertSound.values()) {
			steps.add(new Step("sound " + sound.id(), s -> s.withSounds(s.sounds().with(sound, BuiltInSound.BELL.id()))));
			steps.add(new Step("volume " + sound.id(), s -> s.withSounds(s.sounds().withVolume(sound, 35 + sound.ordinal()))));
		}

		steps.add(new Step("portal", s -> s.withPortal(s.portal().edit(e -> {
			e.line = false;
			e.lineColor = 0x80112233;
			e.lineWidth = 4;
			e.lineStyle = PortalSettings.LineStyle.DASHED;
			e.box = false;
			e.boxColor = 0x112233;
			e.boxFill = 0x40445566;
			e.boxWidth = 3;
			e.beam = true;
			e.beamColor = 0x60778899;
			e.beamHeight = 45;
			e.label = false;
			e.labelText = "&aGo {distance}";
			e.labelSize = PortalSettings.LabelSize.LARGE;
			e.labelBacking = 0x20000000;
			e.whose = PortalSettings.Whose.ANY;
		}))));

		steps.add(new Step("own rank", s -> s.withBadges(s.badges().withOwnRank("gold", "0000-1"))));
		steps.add(new Step("own rank gone", s -> s.withBadges(s.badges().withOwnRank(null, null))));
		steps.add(new Step("own rank again", s -> s.withBadges(s.badges().withOwnRank("ice", "0000-2"))));

		steps.add(new Step("shaft columns", s -> s.withJournalLayout(s.journalLayout().withShafts(List.of("shaft", "coins")))));
		steps.add(new Step("card stats", s -> s.withJournalLayout(s.journalLayout().withCard(List.of("coins", "rate")))));
		steps.add(new Step("session columns", s -> s.withJournalLayout(s.journalLayout().withSessions(List.of("date", "coins")))));
		steps.add(new Step("personal bests", s -> s.withPersonalBests(s.personalBests().withList(PersonalBests.DEFAULTS.subList(0, 2)))));

		EntryTemplate own = new EntryTemplate("&e{shaft_name}", List.of("&9{corpses:lapis} Lapis", "{event}"), "{corpses:lapis} >= 3 &a");
		steps.add(new Step("entry template", s -> s.withEntryTitle(s.entryTitle().withTemplate(own))));
		steps.add(new Step("mining total", s -> s.withSkills(s.skills().withMiningTotal(622_721_426L))));

		for (Place place : Place.values()) {
			place.items().stream().sorted(Comparator.comparing(LockerItem::id)).forEach(item -> steps.add(new Step(place.text + " " + item.text(), s -> place.wear(s, item))));
		}
		steps.add(new Step("gem", s -> s.withWear(s.wear().withGem(Gem.ONYX))));
		return steps;
	}

	private static void add(List<Step> steps, String where, Setting setting) {
		String label = where + " / " + setting.name();
		switch (setting) {
			case Setting.Toggle toggle -> {
				steps.add(new Step(label + " flipped", s -> toggle.set().apply(s, !toggle.get().test(s))));
				if (toggle.swatch() != null) steps.add(new Step(label + " colour", s -> toggle.swatch().set().apply(s, 0x123456)));
				if (toggle.beside() != null) add(steps, label, toggle.beside());
				if (toggle.pick() != null) add(steps, label, toggle.pick());
			}
			case Setting.Choice<?> choice -> options(steps, label, choice);
			case Setting.Number number -> {
				steps.add(new Step(label + " highest", s -> number.set().apply(s, number.max())));
				steps.add(new Step(label + " lowest", s -> number.set().apply(s, number.min())));
			}
			case Setting.Flags flags -> flags.flags().forEach(f -> steps.add(new Step(label + " " + f.label() + " flipped", s -> f.set().apply(s, !f.get().test(s)))));
			case Setting.Action _ -> {
			}
		}
	}

	private static <T> void options(List<Step> steps, String label, Setting.Choice<T> choice) {
		for (Setting.Option<T> option : choice.options()) {
			steps.add(new Step(label + " = " + option.label(), s -> choice.set().apply(s, option.value())));
		}
	}
}
