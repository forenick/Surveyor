package dev.skysurveyor.settings;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.Setting.Choice;
import dev.skysurveyor.settings.SettingsList.Category;
import dev.skysurveyor.settings.SettingsList.Section;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsListTest {
	private static Category money() {
		return SettingsList.CATEGORIES.stream().filter(c -> c.id().equals(SettingsList.MONEY)).findFirst().orElseThrow();
	}

	private static Setting named(String name) {
		return SettingsList.CATEGORIES.stream().flatMap(c -> c.settings().stream()).filter(s -> s.name().equals(name)).findFirst()
				.orElseThrow();
	}

	@Test
	void defaultsAreDefault() {
		for (Category c : SettingsList.CATEGORIES) {
			assertTrue(c.isDefault(Settings.DEFAULTS), c.name());
			for (Setting s : c.settings()) assertTrue(s.isDefault(Settings.DEFAULTS), s.name());
		}
	}

	@Test
	void everyCategoryHasAnIcon() {
		for (Category c : SettingsList.CATEGORIES) {
			assertNotNull(SettingsListTest.class.getResource("/assets/minecraft/textures/item/" + c.icon() + ".png"), c.name());
		}
	}

	@Test
	void namesAndIdsAreUnique() {
		Set<String> names = new HashSet<>();
		for (Category c : SettingsList.CATEGORIES) {
			for (Setting s : c.settings()) assertTrue(names.add(s.name()), s.name());
		}
		assertEquals(SettingsList.CATEGORIES.size(), SettingsList.CATEGORIES.stream().map(Category::id).distinct().count());
	}

	@Test
	void choicesSetWhatTheyShow() {
		for (Category c : SettingsList.CATEGORIES) {
			for (Setting s : c.settings()) {
				if (!(s instanceof Choice<?> choice)) continue;
				roundTrip(choice);
			}
		}
	}

	private static <T> void roundTrip(Choice<T> choice) {
		for (Setting.Option<T> option : choice.options()) {
			Settings set = choice.set().apply(Settings.DEFAULTS, option.value());
			assertEquals(option.value(), choice.get().apply(set), choice.name());
			assertEquals(choice.isDefault(option), choice.isDefault(set), choice.name());
		}
	}

	@Test
	void trackingRowsSetTheTimes() {
		Setting.Number breakAfter = (Setting.Number) named("Break after");
		Setting.Number newSession = (Setting.Number) named("New session after");
		Setting.Number after = ((Setting.Toggle) named("Pause at Base Camp spawn")).beside();
		assertEquals("2 min", breakAfter.defaultText());
		assertEquals("15 min", newSession.defaultText());
		assertEquals("10s", after.defaultText());
		assertNull(breakAfter.parse("0.4"), "under 30 s");
		assertNull(breakAfter.parse("10.5"));
		Settings set = breakAfter.set().apply(Settings.DEFAULTS, breakAfter.parse("0,5"));
		set = newSession.set().apply(set, newSession.parse("45"));
		set = after.set().apply(set, after.parse("3"));
		assertEquals(new dev.skysurveyor.journal.TrackingTimes(3_000, 30_000, 45 * 60_000), set.journal().tracking());
		assertEquals(0.5, breakAfter.get().applyAsDouble(set));
		Settings odd = breakAfter.set().apply(Settings.DEFAULTS, 1.33);
		assertEquals(80_000, odd.journal().tracking().breakMillis());
		assertEquals(1.33, breakAfter.get().applyAsDouble(odd), "shown short");
		assertFalse(breakAfter.isDefault(odd));
		assertTrue(breakAfter.isDefault(breakAfter.reset(odd)));
	}

	@Test
	void everyMoneyFieldHasASetting() {
		MoneySettings changed = new MoneySettings(MoneySettings.SellPrice.SELL_OFFER, MoneySettings.GemTier.FINE, 2.0,
				MoneySettings.OldShafts.TODAY, MoneySettings.Crystals.ZERO, true, MoneySettings.MetalTier.REFINED,
				MoneySettings.OwnMetal.CRAFT);
		Settings all = Settings.DEFAULTS.withMoney(changed);
		assertFalse(money().isDefault(all));
		Settings reset = money().reset(all);
		assertEquals(Settings.DEFAULTS, reset.withMoney(costsFollowKeys(reset.money())));
	}

	@Test
	void resetCategoryLeavesOthers() {
		Settings changed = Settings.DEFAULTS.withJournal(JournalSettings.DEFAULTS.withByDay(false)).withMoney(MoneySettings.DEFAULTS.withGemTier(MoneySettings.GemTier.FINE));
		Settings reset = money().reset(changed);
		assertEquals(MoneySettings.DEFAULTS, costsFollowKeys(reset.money()));
		assertFalse(reset.journal().byDay());
	}

	private static MoneySettings costsFollowKeys(MoneySettings money) {
		assertEquals(money.ownMetal(), money.campfiresUsed());
		assertEquals(money.ownMetal(), money.consumablesUsed());
		return money.withCampfires(null).withConsumables(null);
	}

	@Test
	void taxParses() {
		Setting.Number tax = (Setting.Number) named("Bazaar tax");
		assertEquals(1.25, tax.parse(" 1,25 "));
		assertEquals(0.0, tax.parse("0"));
		assertEquals(100.0, tax.parse("100"));
		assertNull(tax.parse("100.5"));
		assertNull(tax.parse("-1"));
		assertNull(tax.parse(""));
		assertNull(tax.parse("abc"));
		assertNull(tax.parse("NaN"));
		assertNull(tax.parse("Infinity"));
		assertNull(tax.parse("5f"));
		assertNull(tax.parse("2d"));
		assertNull(tax.parse("1e1"));
		assertNull(tax.parse("0x1p1"));
		assertNull(tax.parse("1.2.3"));
		assertEquals(2.0, tax.parse("2."));
		assertEquals(0.5, tax.parse(".5"));
		assertEquals("1.125%", tax.defaultText());
		assertEquals("2", Setting.Number.format(2.0));
	}

	@Test
	void searchFindsNamesDescriptionsAndChoices() {
		assertEquals(List.of("Bazaar tax"), names(money().matching("TAX")));
		assertEquals(List.of("Gemstone Crystals"), names(money().matching("perfect")));
		assertEquals(List.of("Ironman", "Gem tier", "Gemstone Crystals", "Min gain"), names(money().matching("gem")));
		assertTrue(money().matching("nothing like this").sections().isEmpty());
		assertEquals(money().settings().size(), money().matching("  ").settings().size());
	}

	@Test
	void searchFindsCategoryAndSectionNames() {
		assertEquals(money().settings().size(), money().matching("Coins").settings().size());
		assertEquals(List.of("Sell to", "Sell offers within", "Bazaar tax", "Per item"), names(money().matching("selling")));
	}

	private static List<String> names(Category category) {
		return category.settings().stream().map(Setting::name).toList();
	}

	@Test
	void defaultTexts() {
		assertEquals("NPC", named("Sell to").defaultText());
		assertEquals("Best", named("Gem tier").defaultText());
		assertEquals("1 day", named("Sell offers within").defaultText());
		assertEquals("Off", named("Group by day").defaultText());
	}

	@Test
	void labelsComeFromTheOptions() {
		assertEquals("Tungsten or Umber", SettingsList.label(MoneySettings.MetalTier.RAW));
		assertEquals("Enchanted", SettingsList.label(MoneySettings.MetalTier.ENCHANTED));
	}

	private static Category category(String id) {
		return SettingsList.CATEGORIES.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
	}

	@Test
	void categoryIdsAndOrder() {
		assertEquals(List.of("money", "shaft", "mining", "journal", "badges", "looks", "dev"), SettingsList.CATEGORIES.stream().map(Category::id).toList());
		assertEquals(List.of("Coins", "In a shaft", "Mining", "Journal", "Badges", "Looks", "Bug reports"),
				SettingsList.CATEGORIES.stream().map(Category::name).toList());
		assertEquals(List.of("dev"), SettingsList.CATEGORIES.stream().filter(Category::apart).map(Category::id).toList());
		assertEquals("Make a report", category(SettingsList.DEV).settings().getFirst().name());
	}

	@Test
	void everyPreviewNamesASetting() {
		Set<String> all = new HashSet<>();
		for (Category c : SettingsList.CATEGORIES) c.settings().forEach(s -> all.add(s.name()));
		for (String name : List.of("Shaft summary", "Toast style", "Toast position", "Toast time", "Entry title", "Title time",
				"Mine or skip", "Fossil waypoints", "Corpse waypoints", "Pity stuck alert", "Effect ran out alert", "Deployable alert")) {
			assertTrue(all.contains(name), name);
			assertNotNull(SettingsList.preview(named(name)), name);
		}
		assertNull(SettingsList.preview(named("Gem tier")));
	}

	@Test
	void everyInfoNamesASetting() {
		Set<String> all = new HashSet<>();
		for (Category c : SettingsList.CATEGORIES) c.settings().forEach(s -> all.add(s.name()));
		for (String name : List.of("Ironman", "Gemstone Crystals", "Metal tier", "Keys", "Campfires", "Consumables", "Mine or skip", "Fossil waypoints",
				"Leap landing", 				"Toast time", "Ability ready alert", "Hold your boost", "Pity stuck alert", "Effect ran out alert",
				"Deployable alert", "Pause at Base Camp spawn", "Mining numbers from", "Yellow up to", "Badge place", "Make a report",
				"Game logs folder", "Auto-log", "Keep game logs", "Developer log", "Log screens", "Debug overlay")) {
			assertTrue(all.contains(name), name);
			assertNotNull(SettingsList.info(named(name)), name);
		}
		assertNull(SettingsList.info(named("Gem tier")));
	}

	@Test
	void linesDontFollowThePick() {
		Settings chat = Settings.DEFAULTS.withSummary(SummarySettings.DEFAULTS.withShow(SummarySettings.Show.OFF));
		assertEquals(named("Shaft summary").line(Settings.DEFAULTS), named("Shaft summary").line(chat));
		Settings noTitle = Settings.DEFAULTS.withEntryTitle(Settings.DEFAULTS.entryTitle().withShow(false));
		assertEquals(named("Entry title").line(Settings.DEFAULTS), named("Entry title").line(noTitle));
		for (Category c : SettingsList.CATEGORIES) {
			for (Setting s : c.settings()) assertFalse(s.line(Settings.DEFAULTS).isBlank(), s.name());
		}
	}

	private static List<String> shown(String category, Settings settings) {
		return category(category).shown(settings).stream().map(Setting::name).toList();
	}

	@Test
	void childrenFoldWhileTheirParentIsOff() {
		assertEquals(List.of("Entry title", "Title time", "Mine or skip", "Fossil waypoints", "Corpse waypoints", "Leap landing", "Shaft summary",
				"Toast style", "Toast position", "Toast time"), shown(SettingsList.SHAFT, Settings.DEFAULTS));
		Settings noTitle = Settings.DEFAULTS.withEntryTitle(Settings.DEFAULTS.entryTitle().withShow(false));
		assertEquals(List.of("Entry title", "Fossil waypoints", "Corpse waypoints", "Leap landing", "Shaft summary", "Toast style", "Toast position",
				"Toast time"),
				shown(SettingsList.SHAFT, noTitle));
		Settings leap = Settings.DEFAULTS.withWaypoints(Settings.DEFAULTS.waypoints().withLeap(true));
		assertEquals(List.of("Corpse waypoints", "Leap landing", "Leap arc", "Shaft summary"), shown(SettingsList.SHAFT, leap).subList(4, 8));
		for (SummarySettings.Show show : List.of(SummarySettings.Show.CHAT, SummarySettings.Show.OFF)) {
			Settings noToast = Settings.DEFAULTS.withSummary(SummarySettings.DEFAULTS.withShow(show));
			assertEquals(List.of("Entry title", "Title time", "Mine or skip", "Fossil waypoints", "Corpse waypoints", "Leap landing", "Shaft summary"),
					shown(SettingsList.SHAFT, noToast), show.name());
		}
		Settings off = Settings.DEFAULTS.withDev(Settings.DEFAULTS.dev().withAutoRecord(DevSettings.AutoRecord.OFF));
		assertFalse(shown(SettingsList.DEV, off).contains("Keep game logs"));
		assertTrue(shown(SettingsList.DEV, Settings.DEFAULTS).contains("Keep game logs"));
		assertNotNull(named("Developer log").unused(off));
		assertNull(named("Developer log").unused(Settings.DEFAULTS));
		assertNotNull(named("Log screens").unused(Settings.DEFAULTS), "off by default");
		assertNull(named("Log screens").unused(Settings.DEFAULTS.withDev(Settings.DEFAULTS.dev().withFullLog(true))));
		assertNull(named("Keep game logs").unused(off));
		List<String> coins = shown(SettingsList.MONEY, Settings.DEFAULTS);
		assertFalse(coins.contains("Sell offers within"), "only with Sell offer on");
		assertTrue(coins.contains("Min gain"));
		assertEquals(money().settings().size() - 1, coins.size());
		Settings offer = Settings.DEFAULTS.withMoney(MoneySettings.DEFAULTS.withSellTo(true, true));
		assertEquals(money().settings().size(), money().shown(offer).size());
		assertEquals(money().settings().size() - 1, money().shown(offer.withMoney(offer.money().withIronman(true))).size());
		assertFalse(shown(SettingsList.MONEY, Settings.DEFAULTS.withMoney(MoneySettings.DEFAULTS.withSellPlan(false))).contains("Min gain"));
	}

	@Test
	void childrenSitUnderAParent() {
		for (Category c : SettingsList.CATEGORIES) {
			for (Section section : c.sections()) {
				List<Setting> list = section.settings();
				for (int i = 0; i < list.size(); i++) {
					if (list.get(i).isChild()) assertTrue(i > 0, list.get(i).name());
				}
				if (!list.isEmpty()) assertFalse(list.getFirst().isChild(), section.name());
			}
		}
	}

	@Test
	void searchFindsFoldedSettings() {
		Settings off = Settings.DEFAULTS.withSummary(SummarySettings.DEFAULTS.withShow(SummarySettings.Show.OFF));
		assertFalse(category(SettingsList.SHAFT).shown(off).contains(named("Toast style")));
		assertEquals(List.of("Shaft summary", "Toast style", "Toast position", "Toast time"), names(category(SettingsList.SHAFT).matching("toast")));
		assertEquals(List.of("Keep game logs"), names(category(SettingsList.DEV).matching("keep game")));
	}
}
