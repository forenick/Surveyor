package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.AllTime;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.skills.XpRoad;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// the numbers under the answer of Stats
record StatsParts(Metrics look, JournalData data, JournalData.Stats range, boolean allTime, int tipHeight) {
	private static final int COUNT = 30;
	private static final int EACH = 52;
	private static final int NUMBER_GAP = 6;

	private AllTime stats() {
		return range.stats();
	}

	private FlowLayout value(FlowLayout part, String name, String value) {
		FlowLayout row = Parts.value(look, name, value);
		part.child(row);
		return row;
	}

	FlowLayout time() {
		FlowLayout part = Parts.part(Parts.section("Time"));
		List<JournalEntry> mined = StatsText.mined(range.entries());
		long spawning = StatsText.spawning(range.entries());
		long inMined = StatsText.inside(mined);
		List<String> split = new ArrayList<>(StatsText.time(spawning, inMined));
		split.addAll(StatsText.breaks(range.sessions().stream().mapToLong(SessionSummary::breakMillis).sum(), data.breakAfter()));
		// a wide screen's answer already says it
		if (!look.wide()) tip(value(part, "Time shafting", "§f" + Format.duration(data.money(range).moneyMillis())), split);
		tip(value(part, "Spawning", "§f" + Format.duration(spawning)), split);
		tip(value(part, "In mined shafts", "§f" + Format.duration(inMined)), split);
		Long average = stats().averageSearchMillis();
		Long usual = range.allTimeSpawn();
		Long recent = range.recentSpawn();
		if (allTime) {
			value(part, "Average spawn", duration(average));
			if (recent != null && average != null && data.notArchived().size() > JournalData.RECENT_SESSIONS) {
				value(part, "Last " + JournalData.RECENT_SESSIONS + " sessions", duration(recent) + change(recent, average));
			}
		} else {
			value(part, "Average spawn", duration(average) + (average == null || usual == null ? "" : change(average, usual)));
			value(part, "All-time average", duration(usual));
		}
		return part;
	}

	private static String duration(Long millis) {
		return millis == null ? "§7-" : "§f" + Format.duration(millis);
	}

	static String change(long now, long before) {
		long difference = now - before;
		if (Math.abs(difference) < 1000) return " §7same";
		return difference < 0 ? " §a" + Format.duration(-difference) + " faster" : " §c" + Format.duration(difference) + " slower";
	}

	FlowLayout corpses() {
		FlowLayout title = Parts.section("Corpses looted", "§7each");
		tip(title, StatsText.corpses(stats()));
		FlowLayout part = Parts.part(title);
		MoneyStats money = data.money(range).money();
		int widest = widest(money.corpses().values().stream().map(corpse -> CoinBreakdown.coins(corpse.each())).toList());
		for (String type : stats().corpsesSeen().keySet()) {
			int looted = stats().looted().getOrDefault(type, 0);
			MoneyStats.CorpseCoins corpse = money.corpses().get(type);
			JournalStats.Drops drops = stats().drops().get(type);
			FlowLayout row = row(label(CorpseType.color(type) + type), number("§f" + looted, COUNT), number(corpse == null ? "§7-" : CoinBreakdown.coins(corpse.each()), widest));
			if (corpse != null || drops != null) {
				ScreenParts.withTips(row, TooltipLines.of(CoinBreakdown.corpse(type, looted, corpse, drops, tipHeight, Surveyor.MONEY.settings().isIronman())));
			}
			part.child(row);
		}
		return part;
	}

	// null without meter progress
	FlowLayout withMeter() {
		Worth all = data.money(range).all();
		String rate = CoinBreakdown.withMeter(all);
		RngMeter meter = Surveyor.MONEY.meter();
		if (rate == null || meter == null) return null;
		double adds = JournalStats.perHour(all.rare().meter(), all.moneyMillis());
		FlowLayout part = Parts.part();
		FlowLayout row = value(part, CoinBreakdown.WITH_METER, rate);
		tip(row, StatsText.meter(meter, adds, all.rare().pickedDropped() > 0, meter.xpOf(adds, Surveyor.MONEY.rules()), Surveyor.METER.best()));
		return part;
	}

	List<FlowLayout> shafts() {
		FlowLayout mined = minedShafts();
		return mined == null ? List.of(time(), corpses()) : List.of(time(), mined, corpses());
	}

	// how well each shaft was mined, and what it made
	private FlowLayout minedShafts() {
		Map<String, EfficiencyStats.Type> efficiency = new LinkedHashMap<>();
		for (EfficiencyStats.Type type : EfficiencyStats.of(range.entries()).types()) efficiency.put(type.type(), type);
		MoneyStats money = data.money(range).mined();
		Map<String, MoneyStats.TypeCoins> coins = new LinkedHashMap<>();
		StatsText.bestFirst(money).forEach(type -> coins.put(type.getKey(), type.getValue()));
		for (String type : efficiency.keySet()) coins.putIfAbsent(type, null);
		if (coins.isEmpty()) return null;
		FlowLayout title = Parts.section("Mined shafts", "§7each");
		tip(title, StatsText.mined(stats().shafts()));
		FlowLayout part = Parts.part(title);
		ShaftNames names = ShaftNames.defaults();
		double made = coins.values().stream().mapToDouble(type -> type == null ? 0 : Math.max(0, type.coins())).sum();
		int widest = widest(coins.values().stream().map(type -> type == null ? "" : CoinBreakdown.coins(type.each())).toList());
		coins.forEach((type, each) -> {
			EfficiencyStats.Type mined = efficiency.get(type);
			FlowLayout percent = number(mined == null ? "§7-" : "§f" + Format.percent(mined.all().median()), COUNT);
			FlowLayout row = row(label(names.colorCode(type) + names.name(type)), percent, number(each == null ? "§7-" : CoinBreakdown.coins(each.each()), widest));
			if (each != null) ScreenParts.withTips(row, TooltipLines.of(CoinBreakdown.shaftType(names.name(type), each, made > 0 ? Math.max(0, each.coins()) / made : null, variant -> names.coloredName(type, variant))));
			if (mined != null) tip(each == null ? row : percent, StatsText.efficiency(mined, names));
			part.child(row);
		});
		return part;
	}

	FlowLayout mining() {
		FlowLayout part = Parts.part(Parts.section("Mining"));
		JournalData.Money money = data.money(range);
		tip(value(part, "Mined shafts", "§f" + StatsText.mined(range.entries()).size() + " §7of " + stats().shafts()), StatsText.mined(stats().shafts()));
		EfficiencyStats.Group efficiency = EfficiencyStats.of(range.entries()).all();
		if (efficiency != null) tip(value(part, "Efficiency", "§f" + Format.percent(efficiency.median())), StatsText.efficiency("Middle of your mined shafts in this range", efficiency));
		if (money.pristine().coins() > 0) tip(value(part, "Pristine", "§6" + Coins.format(money.pristine().coins())), StatsText.pristine(money.pristine()));
		JournalStats.Campfires campfires = range.campfires();
		if (campfires.placed() > 0) {
			Double cold = campfires.averageCold();
			value(part, "Campfires", "§f" + campfires.placed() + (cold == null ? "" : " §7avg at §b" + Math.round(cold) + "❄"));
		}
		value(part, "Powder", "§b" + Format.number(stats().powder()));
		SessionXp xp = SessionXp.of(range.sessions(), Surveyor.SKILLS::session, Surveyor.SKILLS.level());
		if (!xp.any()) return part;
		String gained = xp.xp() == 0 ? "§7-" : (xp.perHour() == null ? "" : "§7" + StatsText.brief(xp.perHour()) + " / h  ") + "§3" + StatsText.brief(xp.xp());
		tip(value(part, "Mining XP", gained), xp.tip());
		for (XpRoad.Step step : xp.steps()) {
			value(part, "Level " + step.level(), "§7in " + StatsText.brief(step.xp()) + (step.millis() == null ? "" : ", " + StatsText.hours(step.millis())));
		}
		return part;
	}

	private FlowLayout row(UIComponent name, FlowLayout... numbers) {
		FlowLayout row = Parts.value(look, name, "");
		for (FlowLayout number : numbers) row.child(number);
		return row;
	}

	private static int widest(List<String> values) {
		Font font = Minecraft.getInstance().font;
		return Math.max(EACH, values.stream().mapToInt(font::width).max().orElse(0) + NUMBER_GAP);
	}

	// as high as its row, so the mouse is over it between the letters too
	private static FlowLayout number(String text, int width) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fill(100));
		cell.alignment(HorizontalAlignment.RIGHT, VerticalAlignment.CENTER);
		cell.child(label(text));
		return cell;
	}
}
