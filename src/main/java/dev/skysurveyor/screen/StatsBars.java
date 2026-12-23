package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;

import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.money.ChartTips;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.settings.JournalSettings.ChartType;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.JournalText.day;

// the two charts of Stats, a bar per session
record StatsBars(List<BarChart.Bar> bars, BarChart.Look look) {
	private static final int LOSS = 0xCCFF5555;

	// the average's line and what it's called
	record Style(ChartType type, int bar, int line, int average, String legend) {
	}

	static StatsBars spawn(List<SessionSummary> oldestFirst, Long average, Style style) {
		List<BarChart.Bar> bars = new ArrayList<>();
		for (SessionSummary session : oldestFirst) {
			if (session.averageSearchMillis() == null) continue;
			bars.add(new BarChart.Bar(session, session.averageSearchMillis() / 1000.0, style.bar(), List.of(when(session),
					Component.literal("§7Avg spawn " + JournalText.spawn(session.averageSearchMillis()) + " §7over " + session.timedSpawns() + " shafts"))));
		}
		return new StatsBars(bars, new BarChart.Look(style.type(), style.line(), ChartAxis.SPAWN_STEPS, seconds -> ChartAxis.seconds(Math.round(seconds)),
				average == null ? null : average / 1000.0, style.average(), "§fWhite line§7: " + style.legend(), ChartTips.spawn(oldestFirst), "§8No timed spawns yet"));
	}

	static StatsBars coins(List<SessionSummary> oldestFirst, JournalData.Money money, Style style) {
		List<BarChart.Bar> bars = new ArrayList<>();
		List<ChartTips.SessionCoins> sessionCoins = new ArrayList<>();
		for (int i = 0; i < oldestFirst.size(); i++) {
			SessionSummary session = oldestFirst.get(i);
			Worth worth = money.sessionWorths().get(i);
			Double rate = worth.perHour();
			sessionCoins.add(new ChartTips.SessionCoins(worth.coins(), rate, worth.rateCoins()));
			if (rate != null) bars.add(new BarChart.Bar(session, rate, Math.round(rate) < 0 ? LOSS : style.bar(), coinTip(session, worth)));
		}
		String empty = money.money().total() == null ? "§8No prices yet" : "§8Needs a session of " + JournalStats.MIN_RATE_MILLIS / 60_000 + "+ minutes";
		return new StatsBars(bars, new BarChart.Look(style.type(), style.line(), ChartAxis.COIN_STEPS, Coins::whole, money.perHour(), style.average(),
				"§fWhite line§7: " + style.legend(), ChartTips.coins(sessionCoins, money.moneyMillis()), empty));
	}

	private static Component when(SessionSummary session) {
		return Component.literal("§f" + day(session.start()) + " " + clock(session.start()));
	}

	private static List<Component> coinTip(SessionSummary session, Worth worth) {
		List<Component> tip = new ArrayList<>();
		tip.add(when(session));
		tip.add(Component.literal("§7Coins / h " + CoinBreakdown.coins(worth.perHour())));
		tip.add(Component.literal("§7Coins " + coinText(worth.coins()) + " §7in " + Format.duration(worth.moneyMillis())));
		String rare = CoinBreakdown.rare(worth.rare());
		if (rare != null) tip.add(Component.literal(rare));
		if (session.breakMillis() > 0) tip.add(Component.literal("§8Breaks left out: " + Format.duration(session.breakMillis())));
		tip.add(Component.literal("§7Shafts §f" + session.shafts()));
		return tip;
	}

	// the title over a chart says what its line is, and the numbers behind the average
	List<String> averageTip() {
		List<String> tip = new ArrayList<>(List.of(look.legend()));
		tip.addAll(look.averageTip());
		return tip;
	}
}
