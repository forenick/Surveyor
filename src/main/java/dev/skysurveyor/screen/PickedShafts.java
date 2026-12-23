package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.Picked;
import dev.skysurveyor.journal.ShaftLoops;
import dev.skysurveyor.journal.ShaftLoops.Loop;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.ScreenParts.label;

// the picked shafts of a session added up, against the rest of it
record PickedShafts(SessionSummary session, Picked<Long> picked) {
	private static final String REST = "The rest";
	private static final int VALUE_GAP = 6;

	List<JournalEntry> shafts() {
		return session.entries().stream().filter(shaft -> picked.contains(shaft.enteredAt())).toList();
	}

	// a shaft's time runs from the exit of the one before it to its own exit
	private Worth worth(boolean rest) {
		List<Loop> loops = rest ? ShaftLoops.rest(session, picked::contains)
				: ShaftLoops.of(session).stream().filter(loop -> picked.contains(loop.shaft().enteredAt())).toList();
		Worth worth = Worth.NONE;
		for (Worth part : Surveyor.MONEY.sessionMoney().between(session, loops)) worth = worth.plus(part);
		return worth;
	}

	Answer answer() {
		List<JournalEntry> shafts = shafts();
		Worth worth = worth(false);
		Double rate = worth.perHour();
		Double rest = worth(true).perHour();
		String title = shafts.size() + (shafts.size() == 1 ? " shaft" : " shafts");
		String when = clock(shafts.getFirst().enteredAt()) + " to " + clock(shafts.getLast().endedAt());
		String line = rate == null ? "" : SessionSum.rateColour(rate, rest) + Coins.format(rate);
		String against = rest == null ? "" : "§7the rest " + Coins.format(rest);
		return new Answer("§e" + title, "§7" + when, coinText(worth.coins()), line.isEmpty() ? "" : line + " coins / h", against)
				.better(SessionSum.better(rate, rest)).strip(line.isEmpty() ? against : line + " / h  " + against, "§7" + title + ", " + when);
	}

	List<FlowLayout> details(Metrics look, int width, ItemIcons icons) {
		List<FlowLayout> parts = new ArrayList<>();
		List<JournalEntry> in = shafts();
		List<JournalEntry> rest = session.entries().stream().filter(shaft -> !picked.contains(shaft.enteredAt())).toList();
		List<MinedGems> mined = MinedGems.of(in);
		if (!mined.isEmpty()) parts.add(SessionSum.minedPart(mined, icons, width));
		Worth a = worth(false);
		Worth b = worth(true);
		parts.add(versus(look, List.of(new String[] {"Shafts", "§f" + in.size(), "" + rest.size()},
				new String[] {"Time", "§f" + Format.duration(a.rateMillis()), Format.duration(b.rateMillis())},
				new String[] {"Coins / shaft", coinText(a.perShaft()), coinText(b.perShaft())},
				new String[] {"Avg spawn", JournalText.spawnCell(JournalStats.averageSearch(in)), JournalText.spawnCell(JournalStats.averageSearch(rest))},
				new String[] {"Powder", "§b" + powder(in), powder(rest)})));
		return parts;
	}

	private static String powder(List<JournalEntry> shafts) {
		return Format.number(shafts.stream().mapToLong(JournalStats::powder).sum());
	}

	private static FlowLayout versus(Metrics look, List<String[]> rows) {
		Font font = Minecraft.getInstance().font;
		int width = font.width(REST);
		for (String[] row : rows) width = Math.max(width, Math.max(font.width(row[1]), font.width(ScreenParts.strip(row[2]))));
		FlowLayout part = Parts.part(Parts.section("Picked", "§7" + REST));
		for (String[] row : rows) {
			FlowLayout line = Parts.value(look, row[0], "");
			line.child(value(row[1], width)).child(value("§7" + ScreenParts.strip(row[2]), width));
			part.child(line);
		}
		return part;
	}

	private static FlowLayout value(String text, int width) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(width + VALUE_GAP), Sizing.content());
		cell.horizontalAlignment(HorizontalAlignment.RIGHT);
		cell.child(label(text));
		return cell;
	}
}
