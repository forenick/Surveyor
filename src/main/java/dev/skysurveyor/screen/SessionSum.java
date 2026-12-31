package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.SessionTotals;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.ScreenParts.label;

// one session, or several added up
record SessionSum(List<SessionSummary> sessions, Worth worth, SessionTotals totals, List<MinedGems> mined) {
	private static final int LINE = 18;
	private static final int LINE_GAP = 5;

	static SessionSum of(List<SessionSummary> sessions, Worth worth) {
		return new SessionSum(sessions, worth, SessionTotals.of(sessions), MinedGems.of(StatsRange.flat(sessions, SessionSummary::entries)));
	}

	Answer answer(String title, String side, String when, Double average) {
		Double rate = worth.perHour();
		boolean better = better(rate, average);
		String line = rate == null ? "" : rateColour(rate, average) + Coins.format(rate) + " coins / h";
		String against = average == null ? "" : "§7average " + Coins.format(average);
		String length = "§7" + Format.duration(worth.moneyMillis()) + ", " + totals.shafts() + (totals.shafts() == 1 ? " shaft" : " shafts");
		return new Answer(title, side, coinText(worth.coins()), line, length).better(better)
				.strip(line.isEmpty() ? against : line + "  " + against, "§7" + when);
	}

	// what was made and its rate, against the average or the rest
	static Answer rated(String title, String side, String under, Worth worth, String word, Double other) {
		Double rate = worth.perHour();
		String line = rate == null ? "" : rateColour(rate, other) + Coins.format(rate);
		String against = other == null ? "" : "§7" + word + " " + Coins.format(other);
		return new Answer(title, side, coinText(worth.coins()), line.isEmpty() ? "" : line + " coins / h", against).better(better(rate, other))
				.strip(line.isEmpty() ? against : line + " / h  " + against, "§7" + under);
	}

	static boolean better(Double rate, Double average) {
		return rate != null && average != null && rate > average;
	}

	static String rateColour(Double rate, Double average) {
		return better(rate, average) ? "§a" : "§f";
	}

	FlowLayout withMeter(Metrics look) {
		return Parts.value(look, CoinBreakdown.WITH_METER, CoinBreakdown.coins(worth.withMeterPerHour()) + " §7/ h");
	}

	double coleweight() {
		return sessions.stream().mapToDouble(Surveyor.COLEWEIGHT::session).sum();
	}

	LootSummary loot() {
		List<CorpseLoot> loots = new ArrayList<>();
		for (SessionSummary session : sessions) for (JournalEntry shaft : session.entries()) loots.addAll(shaft.loots());
		return LootSummary.of(loots, TextPatterns.defaults());
	}

	List<FlowLayout> details(Metrics look, int width, ItemIcons icons, Long usualSpawn) {
		List<FlowLayout> parts = new ArrayList<>();
		if (!mined.isEmpty()) parts.add(minedPart(mined, icons, width));
		LootSummary loot = loot();
		LabelComponent lapis = totals.lapis() == 0 ? null : Parts.lapis(totals.lapis() + " " + CorpseType.LAPIS.label());
		if (LootSlots.any(loot)) parts.add(LootSlots.part(icons, loot, width, lapis));
		FlowLayout numbers = Parts.part(Parts.section(sessions.size() == 1 ? "Session" : "Together"),
				Parts.value(look, "Avg spawn", spawn(usualSpawn)),
				Parts.value(look, "Shafts / h", JournalText.shaftRate(totals.shaftsPerHour())),
				Parts.value(look, "Coins / shaft", coinText(worth.perShaft())),
				Parts.value(look, "Powder", "§b" + Format.number(totals.powder())));
		String coleweight = PlayersText.session(coleweight(), totals.rateMillis());
		if (coleweight != null) numbers.child(Parts.value(look, "Coleweight", coleweight));
		parts.add(numbers);
		return parts;
	}

	String spawn(Long usual) {
		Long spawn = totals.spawn();
		if (spawn == null) return "§7-";
		return (JournalText.fasterSpawn(spawn, usual) ? "§a" : "§f") + Format.duration(spawn);
	}

	static FlowLayout minedPart(List<MinedGems> mined, ItemIcons icons, int width) {
		FlowLayout part = Parts.part(Parts.section("Mined"));
		for (MinedGems gems : mined) part.child(minedLine(gems, icons, width));
		return part;
	}

	static FlowLayout minedLine(MinedGems gems, ItemIcons icons, int width) {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(LINE));
		line.verticalAlignment(VerticalAlignment.CENTER);
		line.gap(LINE_GAP);
		String amount = gems.amount(icons);
		String time = Format.duration(gems.insideMillis());
		Font font = Minecraft.getInstance().font;
		int needs = ItemSprite.SIZE + 3 * LINE_GAP + font.width(amount + " Fine " + gems.gem()) + font.width(time);
		line.child(UIComponents.item(icons.stack(GemYield.fineName(gems.gem()))));
		line.child(label(amount + (needs > width ? " " : " Fine ") + gems.gem()));
		line.child(Parts.space());
		line.child(label("§7" + time));
		return line;
	}
}
