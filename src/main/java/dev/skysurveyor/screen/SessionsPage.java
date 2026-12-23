package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.label;

final class SessionsPage implements Page {
	private static final int ICON_GAP = 2;
	private static final int DAY_GAP = 3;
	private static final List<ListTable.Column> COLUMNS = List.of(new ListTable.Column("session", "Session", false, 13, 0),
			new ListTable.Column("mined", "Mined (Fine)", false, 13, 0), new ListTable.Column("length", "Length", true, 10, 2),
			new ListTable.Column("shafts", "Shafts", true, 9, 3), new ListTable.Column("coins", "Coins", true, 10, 0),
			new ListTable.Column("coinRate", "Coins / h", true, 11, 1));

	private record Row(SessionSummary session, Worth worth, List<MinedGems> mined, String day, boolean newDay) {
	}

	private final PageHost host;
	private final JournalData data;
	private final ItemIcons icons = new ItemIcons();
	private final Font font = Minecraft.getInstance().font;
	private Long shown;

	SessionsPage(PageHost host, JournalData data) {
		this.host = host;
		this.data = data;
	}

	private Double average() {
		JournalData.Stats all = data.stats(StatsRange.ALL_TIME);
		return all.stats() == null ? null : data.money(all).perHour();
	}

	private SessionSummary session() {
		List<SessionSummary> sessions = data.sessions();
		return sessions.stream().filter(s -> Objects.equals(s.id(), shown)).findFirst().orElse(sessions.getFirst());
	}

	@Override
	public Answer answer() {
		if (data.sessions().isEmpty()) return null;
		SessionSummary session = session();
		Worth worth = Surveyor.MONEY.sessionMoney().of(session);
		Double average = average();
		String when = day(session.start()) + ", " + clock(session.start());
		boolean last = session == data.sessions().getFirst();
		String title = last ? Objects.equals(data.active(), session.id()) ? "This session" : "Last session" : when;
		String rate = worth.perHour() == null ? "" : rateColour(worth.perHour(), average) + Coins.format(worth.perHour()) + " coins / h";
		String length = "§7" + Format.duration(session.lengthMillis()) + ", " + session.shafts() + (session.shafts() == 1 ? " shaft" : " shafts");
		String against = average == null ? "" : "§7average " + Coins.format(average);
		return new Answer("§f" + title, last ? "§7" + when : "", coinText(worth.coins()), rate, length)
				.strip(rate.isEmpty() ? against : rate + "  " + against, "§7" + (last ? title + ", " + when : when)).better(better(worth.perHour(), average));
	}

	private static String rateColour(Double rate, Double average) {
		return better(rate, average) ? "§a" : "§f";
	}

	private static boolean better(Double rate, Double average) {
		return rate != null && average != null && rate > average;
	}

	@Override
	public void bar(ViewBar bar) {
		if (!host.wide() || data.sessions().isEmpty()) return;
		int count = data.sessions().size();
		Double average = average();
		bar.left(label("§f" + count + (count == 1 ? " §7session" : " §7sessions") + (average == null ? "" : ", average §f" + Coins.format(average) + " / h")));
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		if (data.sessions().isEmpty()) return empty();
		List<Row> rows = rows();
		int[] content = new int[COLUMNS.size()];
		String[][] texts = new String[rows.size()][];
		Double average = average();
		int dayWidth = rows.stream().mapToInt(r -> font.width(r.day())).max().orElse(0) + 6;
		for (int r = 0; r < rows.size(); r++) {
			texts[r] = texts(rows.get(r), average);
			content[0] = Math.max(content[0], dayWidth + ListTable.PART_GAP + font.width(clock(rows.get(r).session().start())));
			content[1] = Math.max(content[1], minedWidth(rows.get(r).mined(), look));
			for (int c = 2; c < content.length; c++) content[c] = Math.max(content[c], font.width(texts[r][c]) + (c == content.length - 1 ? UpArrow.WIDTH + ListTable.PART_GAP : 0));
		}
		ListTable.Fit fit = ListTable.fit(font, look, COLUMNS, content, width - KeptScroll.GUTTER);
		ListTable table = new ListTable(look, fit);
		FlowLayout list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		list.padding(Insets.right(KeptScroll.GUTTER));
		for (int r = 0; r < rows.size(); r++) list.child(row(table, fit, look, rows.get(r), texts[r], dayWidth));
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		out.child(table.titles());
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), list);
		scroll.tag("sessions");
		out.child(scroll);
		return out;
	}

	private List<Row> rows() {
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		List<Row> rows = new ArrayList<>();
		String last = null;
		for (SessionSummary session : data.sessions()) {
			String day = day(session.start());
			rows.add(new Row(session, money.of(session), MinedGems.of(session.entries()), day, !day.equals(last)));
			last = day;
		}
		return rows;
	}

	private static String[] texts(Row row, Double average) {
		Double rate = row.worth().perHour();
		return new String[] {"", "", "§7" + Format.duration(row.session().lengthMillis()), "§7" + row.session().shafts(), coinText(row.worth().coins()),
				rate == null ? "§7-" : rateColour(rate, average) + Coins.format(rate)};
	}

	private FlowLayout row(ListTable table, ListTable.Fit fit, Metrics look, Row row, String[] texts, int dayWidth) {
		long id = row.session().id();
		ListRow out = new ListRow(look.row(), () -> shown != null && shown == id, () -> {
			shown = id;
			host.answerChanged();
		});
		if (row.newDay() && row.session() != data.sessions().getFirst()) out.margins(Insets.top(DAY_GAP));
		for (int c = 0; c < COLUMNS.size(); c++) {
			ListTable.Column column = COLUMNS.get(c);
			if (!fit.columns().contains(column)) continue;
			out.child(switch (column.key()) {
				case "session" -> {
					FlowLayout day = UIContainers.horizontalFlow(Sizing.fixed(dayWidth), Sizing.content());
					day.child(label(row.newDay() ? "§f" + row.day() : ""));
					yield table.cell(column, day, label("§f" + clock(row.session().start())));
				}
				case "mined" -> table.cell(column, mined(row.mined(), look));
				case "coinRate" -> better(row.worth().perHour(), average()) ? table.cell(column, new UpArrow(), label(texts[c])) : table.text(column, texts[c]);
				default -> table.text(column, texts[c]);
			});
		}
		out.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			host.openSession(row.session());
			return true;
		});
		return out;
	}

	private String amount(MinedGems gems, Metrics look) {
		return colour(gems) + Format.number(Math.round(gems.fine())) + (look.wide() ? " " + gems.gem() : "");
	}

	private String colour(MinedGems gems) {
		return icons.ownLook(GemYield.fineName(gems.gem())) ? "§f" : JournalText.minedColor(gems.gem());
	}

	private int minedWidth(List<MinedGems> mined, Metrics look) {
		int width = 0;
		for (MinedGems gems : mined) width += ItemSprite.SIZE + 2 * ICON_GAP + 4 + font.width(amount(gems, look));
		return width;
	}

	private UIComponent mined(List<MinedGems> mined, Metrics look) {
		if (mined.isEmpty()) return label("§7-");
		FlowLayout out = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		out.verticalAlignment(VerticalAlignment.CENTER);
		out.gap(ICON_GAP);
		for (MinedGems gems : mined) {
			out.child(UIComponents.item(icons.stack(GemYield.fineName(gems.gem()))));
			UIComponent text = label(amount(gems, look));
			text.margins(Insets.right(4));
			out.child(text);
		}
		return out;
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		SessionSummary session = session();
		List<FlowLayout> parts = new ArrayList<>();
		List<MinedGems> mined = MinedGems.of(session.entries());
		if (!mined.isEmpty()) {
			FlowLayout part = Parts.part(Parts.section("Mined"));
			for (MinedGems gems : mined) part.child(minedLine(gems));
			parts.add(part);
		}
		LootSummary loot = LootSummary.of(session.entries().stream().flatMap(e -> e.loots().stream()).toList(), TextPatterns.defaults());
		if (loot.gems() != null || !loot.items().isEmpty()) {
			int lapis = session.looted(CorpseType.LAPIS.label());
			parts.add(Parts.part(Parts.section("Corpse loot", lapis == 0 ? null : Parts.lapis(lapis + " Lapis")), new LootSlots(icons, loot).build(width)));
		}
		Long spawn = session.averageSearchMillis();
		boolean fast = JournalText.fasterSpawn(spawn == null ? 0 : spawn, data.allTimeSpawn());
		parts.add(Parts.part(Parts.section("Session"),
				Parts.value(look, "Avg spawn", spawn == null ? "§7-" : (fast ? "§a" : "§f") + Format.duration(spawn)),
				Parts.value(look, "Powder", "§b" + Format.number(session.powder()))));
		return parts;
	}

	private FlowLayout minedLine(MinedGems gems) {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
		line.verticalAlignment(VerticalAlignment.CENTER);
		line.gap(5);
		line.child(UIComponents.item(icons.stack(GemYield.fineName(gems.gem()))));
		line.child(label(colour(gems) + Format.number(Math.round(gems.fine())) + " Fine " + gems.gem()));
		line.child(Parts.space());
		line.child(label("§7" + Format.duration(gems.insideMillis())));
		return line;
	}

	private static UIComponent empty() {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		box.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
		box.gap(5);
		box.child(label("§fNo shafts yet"));
		box.child(label("§7Each shaft shows up here when you leave it."));
		return box;
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Sessions", "Point at a session to see it on the right. Click it to open it."),
				new Help("Mined (Fine)", "Your gems, counted in Fine. A few gems on the way to a corpse don't count."),
				new Help("Coins / h", "Green is above your average. Breaks are left out."));
	}
}
