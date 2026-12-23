package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.SummaryText;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.mining.MiningText;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.tip;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

// one shaft of an open session
record ShaftPanel(JournalEntry shaft, JournalData data, ItemIcons icons, Metrics look) {
	static String usual(JournalEntry shaft, double usual) {
		return "§7Usual for " + ShaftNames.defaults().name(shaft.shaftType()) + ": §f" + Format.percent(usual);
	}

	Page.Panel panel(Runnable back, Runnable change) {
		boolean out = Surveyor.MONEY.excluded().has(shaft);
		ButtonComponent money = Parts.button(out ? "Count again" : "Leave out", () -> {
			Surveyor.MONEY.toggleExcluded(shaft);
			change.run();
		});
		money.active(Surveyor.MONEY.canExclude(shaft));
		tip(money, List.of(out ? "§7Back in Coins, Coins / h, Stats, HUD and personal bests" : "§7Leaves this shaft out of Coins, Coins / h, Stats, HUD and personal bests",
				"§7Also: right-click its row"));
		String name = shaft.shaftId() == null ? "§fUnknown shaft" : ShaftNames.defaults().coloredName(shaft.shaftId());
		return Page.Panel.of(name, shaft.shaftId() == null ? "" : "§7" + shaft.shaftId(), this::parts, List.of(Parts.button("< Session", back), money));
	}

	private List<FlowLayout> parts(int width) {
		List<FlowLayout> parts = new ArrayList<>();
		ShaftValue value = Surveyor.MONEY.valuer().value(shaft);
		Double sold = Surveyor.MONEY.sessionMoney().sold(shaft);
		Double coins = MoneyStats.plus(value == null || value.lines().isEmpty() ? null : value.net(), sold);
		FlowLayout head = Parts.part();
		if (coins != null) {
			BigText big = new BigText(coinText(coins), width);
			big.margins(Insets.bottom(6));
			head.child(big);
		}
		head.child(Parts.pair("§f" + Format.duration(shaft.durationMillis()) + " inside", "§7" + clock(shaft.enteredAt())));
		if (Surveyor.MONEY.excluded().has(shaft)) head.child(wrapped("§7Not in the money totals"));
		parts.add(head);
		FlowLayout mined = mined(width);
		if (!mined.children().isEmpty()) parts.add(mined);
		Map<String, CorpseCount> corpses = CorpseCounts.of(shaft);
		if (!corpses.isEmpty()) parts.add(CorpseText.part(look, corpses));
		LootSummary loot = LootSummary.of(shaft.loots(), TextPatterns.defaults());
		if (loot.gems() != null || !loot.items().isEmpty()) parts.add(Parts.part(Parts.section("Corpse loot"), new LootSlots(icons, loot).build(width)));
		if (value != null || sold != null) parts.add(coins(value, sold));
		parts.add(times());
		return parts;
	}

	private FlowLayout mined(int width) {
		FlowLayout part = Parts.part();
		MiningText.Lines mining = MiningText.of(shaft.mining());
		boolean gems = shaft.gems() != null && shaft.gems().fineEquivalent() > 0;
		if (!gems && shaft.metal() == null && mining == null) return part;
		part.child(Parts.section("Mined"));
		if (gems) part.child(SessionSum.minedLine(new MinedGems(shaft.gems().gem(), shaft.gems().fineEquivalent(), shaft.durationMillis()), icons, width));
		if (shaft.metal() != null) {
			FlowLayout line = Parts.pair(shaft.metal().styledText(Surveyor.MONEY.settings().metalTierUsed().tier(), ItemNames.current()), "");
			line.child(0, UIComponents.item(icons.stack(ShaftList.icon(shaft))).margins(Insets.right(5)));
			part.child(line);
		}
		if (mining == null) return part;
		List<String> tip = new ArrayList<>(mining.tooltip());
		Double usual = data.usualEfficiency(shaft.shaftType());
		boolean slow = EfficiencyStats.slow(Efficiency.shown(shaft.mining()), usual);
		if (slow) tip.add(1, usual(shaft, usual));
		FlowLayout row = Parts.value(look, "Efficiency", (slow ? "§c" : "§f") + mining.value());
		tip(row, tip);
		part.child(row);
		if (mining.withSetup() != null) part.child(Parts.value(look, "With setup", "§7" + mining.withSetup()));
		return part;
	}

	private FlowLayout times() {
		FlowLayout part = Parts.part(Parts.section("Shaft"),
				Parts.value(look, "Spawned in", shaft.searchMillis() == null ? "§7not timed" : JournalText.spawnCell(shaft.searchMillis())),
				Parts.value(look, "Exit", "§f" + SummaryText.exitName(shaft.exitReason())));
		if (!shaft.mayhemBuffs().isEmpty()) part.child(Parts.value(look, "Mayhem", "§e" + String.join(", ", shaft.mayhemBuffs())));
		FlowLayout powder = Parts.value(look, "Powder", "§b" + Format.number(JournalStats.powder(shaft)));
		if (shaft.corpsePowder() > 0 && shaft.exitPowder() > 0) {
			tip(powder, List.of("§7Corpses §b" + Format.number(shaft.corpsePowder()), "§7Exit §b" + Format.number(shaft.exitPowder())));
		}
		part.child(powder);
		Long xp = Surveyor.SKILLS.shaft(shaft.enteredAt());
		if (xp != null) part.child(Parts.value(look, "Mining XP", "§3+" + Format.number(xp)));
		return part;
	}

	private FlowLayout coins(ShaftValue value, Double sold) {
		MoneySettings settings = Surveyor.MONEY.settings();
		FlowLayout title = Parts.section("Coins from");
		tip(title, priced(settings));
		FlowLayout part = Parts.part(title);
		if (value != null) {
			for (Part source : Part.values()) {
				List<Line> lines = value.lines().stream().filter(line -> line.part() == source).sorted(Comparator.comparing((Line line) -> !line.counted())
						.thenComparing(line -> line.coins() == null).thenComparing(line -> line.coins() == null ? 0 : -Math.abs(line.coins()))).toList();
				if (!lines.isEmpty()) part.child(source(value, source, lines, settings));
			}
		}
		if (sold != null) part.child(Parts.value(look, CoinBreakdown.SALES, coinText(sold)));
		if (part.children().size() == 1) part.child(wrapped("§7Nothing worth coins"));
		shaft.savedKeys().forEach((key, count) -> part.child(wrapped("§7" + count + " " + key + (count == 1 ? "" : "s") + " saved by Resourceful")));
		int unpriced = value == null ? 0 : value.unpriced().size();
		if (unpriced > 0) part.child(wrapped(CoinBreakdown.unpriced(unpriced, settings.isIronman())));
		return part;
	}

	private FlowLayout source(ShaftValue value, Part source, List<Line> lines, MoneySettings settings) {
		boolean ironman = settings.isIronman();
		boolean used = PriceRules.free(settings, source);
		List<String> tip = new ArrayList<>(List.of("§f" + source.displayName()));
		for (Line line : lines) {
			String worth = used ? "§8used" : !line.counted() ? "§8not counted" : line.coins() == null ? CoinBreakdown.noPrice(ironman) : CoinBreakdown.coins(line.coins());
			tip.add(ItemNames.current().styled(line.item(), CoinBreakdown.count(source, line.item(), line.count())) + "  " + worth);
		}
		String total;
		if (used) total = "§7" + Math.round(lines.stream().mapToDouble(Line::count).sum()) + " used";
		else if (lines.stream().noneMatch(Line::counted)) total = "§7not counted";
		else if (lines.stream().anyMatch(line -> line.counted() && line.coins() != null)) total = CoinBreakdown.coins(value.total(source));
		else total = CoinBreakdown.noPrice(ironman);
		FlowLayout row = Parts.value(look, source.displayName(), total);
		tip(row, tip);
		return row;
	}

	private List<String> priced(MoneySettings settings) {
		List<String> tip = new ArrayList<>(List.of("§fHow coins are counted"));
		if (settings.isIronman()) {
			tip.addAll(List.of("§7Ironman: NPC sell prices", "§7Gems as Fine, metal as Tungsten or Umber", "§7Keys and campfires cost nothing"));
		} else {
			tip.addAll(List.of("§7Gems as " + CoinBreakdown.gemTierName(settings), "§7Metal as " + SettingsList.label(settings.metalTier()),
					"§7Sold by " + CoinBreakdown.sellName(settings) + ", " + Setting.Number.format(settings.bazaarTax()) + "% Bazaar tax",
					"§7Keys " + cost(settings.ownMetal()), "§7Campfires " + cost(settings.campfiresUsed())));
		}
		long end = shaft.endedAt();
		tip.add(Surveyor.MONEY.usesSavedPrices(shaft) ? "§7Prices from " + day(end) + " " + clock(end) : "§7Today's prices");
		return tip;
	}

	private static String cost(MoneySettings.OwnMetal cost) {
		return switch (cost) {
			case CRAFT -> "crafted from your metal";
			case DONT_COUNT -> "not counted";
			default -> "at insta-buy";
		};
	}
}
